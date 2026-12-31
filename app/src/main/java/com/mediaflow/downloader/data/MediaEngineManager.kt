package com.mediaflow.downloader.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.mediaflow.downloader.domain.AudioBitrate
import com.mediaflow.downloader.domain.FfmpegCommandBuilder
import com.mediaflow.downloader.domain.LocalFileDetails
import com.mediaflow.downloader.domain.MediaPreview
import com.mediaflow.downloader.domain.OutputFormat
import com.mediaflow.downloader.domain.UrlAndFormatUtils
import com.mediaflow.downloader.domain.VideoQuality
import com.mediaflow.downloader.domain.YtDlpOptionBuilder
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.CancellationException
import java.util.concurrent.ConcurrentHashMap

data class EngineState(
    val isInitializing: Boolean = false,
    val isYtDlpReady: Boolean = false,
    val isFfmpegReady: Boolean = false,
    val ytDlpVersion: String = "Initializing...",
    val lastError: String? = null
)

class MediaEngineManager(private val appContext: Context) {

    private val initMutex = Mutex()
    private val activeFfmpegProcesses = ConcurrentHashMap<String, Process>()
    private val canceledTaskIds = ConcurrentHashMap.newKeySet<String>()

    private val _engineState = MutableStateFlow(EngineState())
    val engineState: StateFlow<EngineState> = _engineState.asStateFlow()

    suspend fun ensureInitialized(): Result<Unit> = withContext(Dispatchers.IO) {
        initMutex.withLock {
            val current = _engineState.value
            if (current.isYtDlpReady && current.isFfmpegReady) {
                return@withLock Result.success(Unit)
            }

            _engineState.value = current.copy(isInitializing = true, lastError = null)
            return@withLock try {
                YoutubeDL.getInstance().init(appContext)
                FFmpeg.getInstance().init(appContext)
                val version = YoutubeDL.getInstance().versionName(appContext)
                    ?: YoutubeDL.getInstance().version(appContext)
                    ?: "Bundled"
                _engineState.value = EngineState(
                    isInitializing = false,
                    isYtDlpReady = true,
                    isFfmpegReady = true,
                    ytDlpVersion = version,
                    lastError = null
                )
                Result.success(Unit)
            } catch (e: Exception) {
                _engineState.value = EngineState(
                    isInitializing = false,
                    isYtDlpReady = false,
                    isFfmpegReady = false,
                    ytDlpVersion = "Unavailable",
                    lastError = e.message ?: "Failed to initialize media engine."
                )
                Result.failure(e)
            }
        }
    }

    suspend fun fetchUrlPreview(rawUrl: String): Result<MediaPreview> = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (!UrlAndFormatUtils.isValidHttpUrl(url)) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a valid http:// or https:// URL."))
        }
        ensureInitialized().onFailure { return@withContext Result.failure(it) }

        return@withContext try {
            val request = YoutubeDLRequest(url).apply {
                addOption("--no-playlist")
                addOption("--no-warnings")
            }
            val info = YoutubeDL.getInstance().getInfo(request)
            Result.success(UrlAndFormatUtils.mapVideoInfoToPreview(url, info))
        } catch (e: Exception) {
            Result.failure(IOException(e.message ?: "Unable to fetch media metadata for this link.", e))
        }
    }

    suspend fun updateYtDlp(): Result<String> = withContext(Dispatchers.IO) {
        ensureInitialized().onFailure { return@withContext Result.failure(it) }
        return@withContext try {
            val status = YoutubeDL.getInstance().updateYoutubeDL(
                appContext,
                YoutubeDL.UpdateChannel.STABLE
            )
            val version = YoutubeDL.getInstance().versionName(appContext)
                ?: YoutubeDL.getInstance().version(appContext)
                ?: "Updated"
            _engineState.value = _engineState.value.copy(
                ytDlpVersion = version,
                lastError = null
            )
            val message = when (status) {
                YoutubeDL.UpdateStatus.DONE -> "Updated yt-dlp to $version"
                YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "Already up to date ($version)"
                null -> "Update check complete ($version)"
            }
            Result.success(message)
        } catch (e: Exception) {
            Result.failure(IOException(e.message ?: "Failed to update yt-dlp.", e))
        }
    }

    suspend fun inspectLocalFile(uri: Uri): Result<LocalFileDetails> = withContext(Dispatchers.IO) {
        return@withContext try {
            val resolver = appContext.contentResolver
            var displayName = "selected_media"
            var sizeBytes = 0L

            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0) {
                        cursor.getString(nameIndex)?.takeIf { it.isNotBlank() }?.let {
                            displayName = it
                        }
                    }
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                        sizeBytes = cursor.getLong(sizeIndex)
                    }
                }
            }

            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            var durationMs = 0L
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(appContext, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
            } catch (_: Exception) {
                // Keep durationMs = 0L if container header isn't readable by MediaMetadataRetriever
            } finally {
                retriever.release()
            }

            Result.success(
                LocalFileDetails(
                    uriString = uri.toString(),
                    displayName = displayName,
                    mimeType = mimeType,
                    sizeBytes = sizeBytes,
                    durationMs = durationMs
                )
            )
        } catch (e: Exception) {
            Result.failure(IOException(e.message ?: "Could not read selected file metadata.", e))
        }
    }

    suspend fun executeUrlDownload(
        taskId: String,
        url: String,
        outputFormat: OutputFormat,
        videoQuality: VideoQuality,
        audioBitrate: AudioBitrate,
        scratchDir: File,
        onProgress: (Float, Long, String) -> Unit
    ): File = withContext(Dispatchers.IO) {
        canceledTaskIds.remove(taskId)
        ensureInitialized().getOrThrow()

        if (!scratchDir.exists() && !scratchDir.mkdirs()) {
            throw IOException("Failed to prepare temporary download directory.")
        }

        val request = YtDlpOptionBuilder.buildRequest(
            url = url,
            outputFormat = outputFormat,
            videoQuality = videoQuality,
            audioBitrate = audioBitrate,
            outputDirPath = scratchDir.absolutePath
        )

        onProgress(0f, 0L, "Connecting to source...")

        try {
            YoutubeDL.getInstance().execute(request, taskId) { progress, etaSeconds, line ->
                if (!canceledTaskIds.contains(taskId)) {
                    val clamped = progress.takeIf { it.isFinite() && it >= 0f }?.coerceIn(0f, 100f) ?: 0f
                    val cleanLine = line.trim().take(120).ifEmpty { "Downloading..." }
                    onProgress(clamped, etaSeconds.coerceAtLeast(0L), cleanLine)
                }
            }
        } catch (_: YoutubeDL.CanceledException) {
            throw CancellationException("Download canceled by user.")
        }

        if (canceledTaskIds.remove(taskId)) {
            throw CancellationException("Download canceled by user.")
        }

        val expectedExt = outputFormat.extension
        val outputFiles = scratchDir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }
            .orEmpty()

        val preferred = outputFiles
            .filter { it.extension.equals(expectedExt, ignoreCase = true) }
            .maxByOrNull { it.length() }
            ?: outputFiles.maxByOrNull { it.length() }

        preferred ?: throw IOException("Download finished, but no output media file was produced.")
    }

    suspend fun executeLocalConversion(
        taskId: String,
        sourceUriString: String,
        desiredTitleStem: String,
        outputFormat: OutputFormat,
        audioBitrate: AudioBitrate,
        scratchDir: File,
        onProgress: (Float, Long, String) -> Unit
    ): File = withContext(Dispatchers.IO) {
        canceledTaskIds.remove(taskId)
        ensureInitialized().getOrThrow()

        if (!scratchDir.exists() && !scratchDir.mkdirs()) {
            throw IOException("Failed to prepare temporary conversion directory.")
        }

        val uri = Uri.parse(sourceUriString)
        val inputDetails = inspectLocalFile(uri).getOrNull()
        val inputExt = inputDetails?.displayName?.substringAfterLast('.', "")
            ?.takeIf { it.isNotBlank() && it.length <= 8 } ?: "bin"
        val inputFile = File(scratchDir, "input.$inputExt")
        val safeStem = UrlAndFormatUtils.sanitizeFileName(desiredTitleStem)
        val outputFile = File(scratchDir, "$safeStem.${outputFormat.extension}")

        onProgress(0f, 0L, "Reading local file...")
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(inputFile).use { out ->
                input.copyTo(out, bufferSize = 64 * 1024)
            }
        } ?: throw IOException("Unable to open selected local file for reading.")

        if (canceledTaskIds.contains(taskId)) {
            canceledTaskIds.remove(taskId)
            throw CancellationException("Conversion canceled by user.")
        }

        var durationMs = inputDetails?.durationMs ?: 0L
        if (durationMs <= 0L) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(inputFile.absolutePath)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
            } catch (_: Exception) {
                durationMs = 0L
            } finally {
                retriever.release()
            }
        }

        val ffmpegBinary = File(appContext.applicationInfo.nativeLibraryDir, "libffmpeg.so")
        if (!ffmpegBinary.exists()) {
            throw IOException("Bundled FFmpeg binary is missing from native libraries.")
        }

        val packagesDir = File(appContext.noBackupFilesDir, "youtubedl-android/packages")
        val ldLibraryPath = listOf(
            File(packagesDir, "ffmpeg/usr/lib").absolutePath,
            File(packagesDir, "python/usr/lib").absolutePath,
            File(packagesDir, "aria2c/usr/lib").absolutePath
        ).joinToString(":")

        val command = FfmpegCommandBuilder.buildCommand(
            ffmpegPath = ffmpegBinary.absolutePath,
            inputPath = inputFile.absolutePath,
            outputPath = outputFile.absolutePath,
            outputFormat = outputFormat,
            audioBitrate = audioBitrate
        )

        onProgress(1f, 0L, "Converting to ${outputFormat.displayName}...")

        val processBuilder = ProcessBuilder(command).redirectErrorStream(false)
        processBuilder.environment()["LD_LIBRARY_PATH"] = ldLibraryPath
        processBuilder.environment()["TMPDIR"] = appContext.cacheDir.absolutePath

        val process = processBuilder.start()
        activeFfmpegProcesses[taskId] = process

        val stderrBuffer = StringBuilder()
        val stderrThread = Thread {
            try {
                BufferedReader(InputStreamReader(process.errorStream)).use { reader ->
                    var errLine: String?
                    while (reader.readLine().also { errLine = it } != null) {
                        if (stderrBuffer.length < 4096) {
                            stderrBuffer.appendLine(errLine)
                        }
                    }
                }
            } catch (_: Exception) {
                // Ignore stream close on cancel
            }
        }.apply { isDaemon = true; start() }

        try {
            val startedAtMs = System.currentTimeMillis()
            var lastPercent = 1f
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val currentLine = line ?: continue
                    val percent = FfmpegCommandBuilder.parseProgressPercent(currentLine, durationMs)
                    if (percent != null && percent >= lastPercent) {
                        lastPercent = percent
                        val elapsedSec = (System.currentTimeMillis() - startedAtMs) / 1000.0
                        val etaSec = if (percent in 2f..99f && elapsedSec > 0.5) {
                            ((elapsedSec / percent) * (100f - percent)).toLong().coerceAtLeast(0L)
                        } else {
                            0L
                        }
                        onProgress(
                            percent,
                            etaSec,
                            "Converting (${percent.toInt()}%)"
                        )
                    }
                }
            }

            val exitCode = process.waitFor()
            stderrThread.join(1000L)

            if (canceledTaskIds.remove(taskId)) {
                throw CancellationException("Conversion canceled by user.")
            }

            if (exitCode != 0 || !outputFile.exists() || outputFile.length() == 0L) {
                val tailError = stderrBuffer.toString()
                    .lineSequence()
                    .filter { it.isNotBlank() }
                    .toList()
                    .takeLast(3)
                    .joinToString(" | ")
                throw IOException(
                    if (tailError.isNotBlank()) "FFmpeg error ($exitCode): $tailError"
                    else "FFmpeg conversion failed with exit code $exitCode."
                )
            }

            onProgress(100f, 0L, "Finalizing output...")
            outputFile
        } finally {
            activeFfmpegProcesses.remove(taskId)
        }
    }

    fun cancelProcess(taskId: String) {
        canceledTaskIds.add(taskId)
        try {
            YoutubeDL.getInstance().destroyProcessById(taskId)
        } catch (_: Exception) {
            // No active yt-dlp process for this taskId
        }
        activeFfmpegProcesses.remove(taskId)?.let { process ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                process.destroyForcibly()
            } else {
                process.destroy()
            }
        }
    }
}
