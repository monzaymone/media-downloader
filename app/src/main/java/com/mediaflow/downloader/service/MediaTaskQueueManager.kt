package com.mediaflow.downloader.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.mediaflow.downloader.data.MediaEngineManager
import com.mediaflow.downloader.data.MediaStorageExporter
import com.mediaflow.downloader.data.TaskDao
import com.mediaflow.downloader.data.TaskEntity
import com.mediaflow.downloader.domain.AudioBitrate
import com.mediaflow.downloader.domain.OutputFormat
import com.mediaflow.downloader.domain.TaskSourceType
import com.mediaflow.downloader.domain.TaskStatus
import com.mediaflow.downloader.domain.UrlAndFormatUtils
import com.mediaflow.downloader.domain.VideoQuality
import com.mediaflow.downloader.domain.YtDlpOptionBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

data class QueueSnapshot(
    val activeCount: Int = 0,
    val queuedCount: Int = 0,
    val averageProgress: Int = 0,
    val latestTitle: String = ""
)

class MediaTaskQueueManager(
    private val appContext: Context,
    private val taskDao: TaskDao,
    private val engineManager: MediaEngineManager,
    private val storageExporter: MediaStorageExporter
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val concurrencySemaphore = Semaphore(permits = 2)
    private val dispatchMutex = Mutex()
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeProgressMap = ConcurrentHashMap<String, Float>()
    private val activeTitleMap = ConcurrentHashMap<String, String>()

    private val _queueSnapshot = MutableStateFlow(QueueSnapshot())
    val queueSnapshot: StateFlow<QueueSnapshot> = _queueSnapshot.asStateFlow()

    suspend fun enqueueUrlDownload(
        url: String,
        title: String,
        thumbnailUrl: String?,
        outputFormat: OutputFormat,
        videoQuality: VideoQuality,
        audioBitrate: AudioBitrate
    ): TaskEntity {
        val task = TaskEntity(
            id = UUID.randomUUID().toString(),
            sourceType = TaskSourceType.URL_DOWNLOAD,
            sourceRef = url.trim(),
            title = title.ifBlank { url.trim() },
            thumbnailUrl = thumbnailUrl,
            outputFormat = outputFormat,
            videoQuality = if (!outputFormat.isAudioOnly) videoQuality else null,
            audioBitrate = if (outputFormat.supportsBitrate) audioBitrate else null,
            qualitySummary = YtDlpOptionBuilder.formatQualitySummary(
                outputFormat = outputFormat,
                videoQuality = videoQuality,
                audioBitrate = audioBitrate
            ),
            status = TaskStatus.QUEUED,
            statusLine = "Waiting in queue"
        )
        taskDao.insertTask(task)
        triggerQueueProcessing()
        return task
    }

    suspend fun enqueueBatchUrls(
        urls: List<String>,
        outputFormat: OutputFormat,
        videoQuality: VideoQuality,
        audioBitrate: AudioBitrate
    ): Int {
        if (urls.isEmpty()) return 0
        val now = System.currentTimeMillis()
        val tasks = urls.mapIndexed { index, rawUrl ->
            val url = rawUrl.trim()
            val summary = YtDlpOptionBuilder.formatQualitySummary(
                outputFormat = outputFormat,
                videoQuality = videoQuality,
                audioBitrate = audioBitrate
            )
            TaskEntity(
                id = UUID.randomUUID().toString(),
                sourceType = TaskSourceType.URL_DOWNLOAD,
                sourceRef = url,
                title = url.substringAfter("://").take(64),
                thumbnailUrl = null,
                outputFormat = outputFormat,
                videoQuality = if (!outputFormat.isAudioOnly) videoQuality else null,
                audioBitrate = if (outputFormat.supportsBitrate) audioBitrate else null,
                qualitySummary = summary,
                status = TaskStatus.QUEUED,
                statusLine = "Batch queued (${index + 1}/${urls.size})",
                createdAt = now + index
            )
        }
        taskDao.insertTasks(tasks)
        triggerQueueProcessing()
        return tasks.size
    }

    suspend fun enqueueLocalConversion(
        sourceUriString: String,
        outputTitleStem: String,
        outputFormat: OutputFormat,
        audioBitrate: AudioBitrate
    ): TaskEntity {
        val cleanStem = UrlAndFormatUtils.sanitizeFileName(outputTitleStem)
        val task = TaskEntity(
            id = UUID.randomUUID().toString(),
            sourceType = TaskSourceType.LOCAL_CONVERSION,
            sourceRef = sourceUriString,
            title = cleanStem,
            thumbnailUrl = null,
            outputFormat = outputFormat,
            videoQuality = null,
            audioBitrate = if (outputFormat.supportsBitrate) audioBitrate else null,
            qualitySummary = YtDlpOptionBuilder.formatQualitySummary(
                outputFormat = outputFormat,
                videoQuality = null,
                audioBitrate = audioBitrate
            ),
            status = TaskStatus.QUEUED,
            statusLine = "Waiting to convert"
        )
        taskDao.insertTask(task)
        triggerQueueProcessing()
        return task
    }

    fun cancelTask(taskId: String) {
        scope.launch {
            engineManager.cancelProcess(taskId)
            activeJobs.remove(taskId)?.cancel()
            activeProgressMap.remove(taskId)
            activeTitleMap.remove(taskId)
            taskDao.markCanceled(taskId)
            refreshSnapshot()
        }
    }

    fun retryTask(taskId: String) {
        scope.launch {
            taskDao.resetForRetry(taskId)
            triggerQueueProcessing()
        }
    }

    fun deleteTask(taskId: String) {
        scope.launch {
            engineManager.cancelProcess(taskId)
            activeJobs.remove(taskId)?.cancel()
            activeProgressMap.remove(taskId)
            activeTitleMap.remove(taskId)
            taskDao.deleteTask(taskId)
            refreshSnapshot()
        }
    }

    fun clearFinishedTasks() {
        scope.launch {
            taskDao.clearFinishedTasks()
        }
    }

    fun resumePendingTasks() {
        scope.launch {
            taskDao.resetStaleRunningTasksToQueued()
            if (taskDao.countActiveTasks() > 0) {
                triggerQueueProcessing()
            }
        }
    }

    fun triggerQueueProcessing() {
        startForegroundServiceSafe()
        scope.launch {
            dispatchMutex.withLock {
                val queued = taskDao.getQueuedTasks()
                queued.forEach { task ->
                    if (!activeJobs.containsKey(task.id)) {
                        val job = scope.launch {
                            runTaskWithPermit(task)
                        }
                        activeJobs[task.id] = job
                    }
                }
            }
            refreshSnapshot()
        }
    }

    private suspend fun runTaskWithPermit(task: TaskEntity) {
        val scratchDir = File(appContext.cacheDir, "tasks/${task.id}")
        var lastDbUpdateMs = 0L
        var lastDbProgress = -1f

        try {
            concurrencySemaphore.withPermit {
                val current = taskDao.getTaskById(task.id) ?: return@withPermit
                if (current.status == TaskStatus.CANCELED) {
                    return@withPermit
                }

                activeProgressMap[task.id] = 0f
                activeTitleMap[task.id] = current.title
                taskDao.updateProgress(
                    taskId = task.id,
                    status = TaskStatus.RUNNING,
                    progress = 0f,
                    etaSeconds = 0L,
                    statusLine = "Starting..."
                )
                refreshSnapshot()

                val progressHandler: (Float, Long, String) -> Unit = { progress, eta, statusLine ->
                    val clamped = progress.coerceIn(0f, 100f)
                    activeProgressMap[task.id] = clamped
                    val now = System.currentTimeMillis()
                    if (now - lastDbUpdateMs >= 250L || abs(clamped - lastDbProgress) >= 1f || clamped >= 100f) {
                        lastDbUpdateMs = now
                        lastDbProgress = clamped
                        scope.launch {
                            taskDao.updateProgress(
                                taskId = task.id,
                                status = TaskStatus.RUNNING,
                                progress = clamped,
                                etaSeconds = eta,
                                statusLine = statusLine
                            )
                            refreshSnapshot()
                        }
                    }
                }

                val producedFile = when (current.sourceType) {
                    TaskSourceType.URL_DOWNLOAD -> {
                        engineManager.executeUrlDownload(
                            taskId = current.id,
                            url = current.sourceRef,
                            outputFormat = current.outputFormat,
                            videoQuality = current.videoQuality ?: VideoQuality.BEST,
                            audioBitrate = current.audioBitrate ?: AudioBitrate.B192,
                            scratchDir = scratchDir,
                            onProgress = progressHandler
                        )
                    }

                    TaskSourceType.LOCAL_CONVERSION -> {
                        engineManager.executeLocalConversion(
                            taskId = current.id,
                            sourceUriString = current.sourceRef,
                            desiredTitleStem = current.title,
                            outputFormat = current.outputFormat,
                            audioBitrate = current.audioBitrate ?: AudioBitrate.B192,
                            scratchDir = scratchDir,
                            onProgress = progressHandler
                        )
                    }
                }

                val finalTitleStem = when (current.sourceType) {
                    TaskSourceType.URL_DOWNLOAD -> {
                        if (current.title.contains("://") || current.title == current.sourceRef.substringAfter("://").take(64)) {
                            UrlAndFormatUtils.stripFileExtension(producedFile.name)
                        } else {
                            current.title
                        }
                    }

                    TaskSourceType.LOCAL_CONVERSION -> current.title
                }

                val exported = storageExporter.exportToDownloads(
                    sourceFile = producedFile,
                    desiredTitleStem = finalTitleStem,
                    outputFormat = current.outputFormat
                )

                taskDao.markCompleted(
                    taskId = current.id,
                    title = UrlAndFormatUtils.sanitizeFileName(finalTitleStem),
                    outputUri = exported.contentUriString,
                    outputDisplayPath = exported.displayPath,
                    fileSizeBytes = exported.sizeBytes
                )
            }
        } catch (_: CancellationException) {
            taskDao.markCanceled(task.id)
        } catch (e: Exception) {
            taskDao.markFailed(
                taskId = task.id,
                errorMessage = e.message ?: "Unexpected processing error."
            )
        } finally {
            activeJobs.remove(task.id)
            activeProgressMap.remove(task.id)
            activeTitleMap.remove(task.id)
            scratchDir.deleteRecursively()
            refreshSnapshot()
        }
    }

    private suspend fun refreshSnapshot() {
        val totalRemaining = taskDao.countActiveTasks()
        val runningCount = activeProgressMap.size
        val queuedCount = (totalRemaining - runningCount).coerceAtLeast(0)
        val avgProgress = if (activeProgressMap.isNotEmpty()) {
            activeProgressMap.values.average().toInt().coerceIn(0, 100)
        } else {
            0
        }
        val latestTitle = activeTitleMap.values.firstOrNull().orEmpty()
        _queueSnapshot.value = QueueSnapshot(
            activeCount = runningCount,
            queuedCount = queuedCount,
            averageProgress = avgProgress,
            latestTitle = latestTitle
        )
    }

    private fun startForegroundServiceSafe() {
        try {
            val intent = Intent(appContext, MediaProcessingService::class.java).apply {
                action = MediaProcessingService.ACTION_START_OR_UPDATE
            }
            ContextCompat.startForegroundService(appContext, intent)
        } catch (_: Exception) {
            // Queue processing still executes within app scope if OS defers foreground start
        }
    }
}
