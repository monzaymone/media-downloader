package com.mediaflow.downloader.domain

import com.yausername.youtubedl_android.mapper.VideoFormat
import com.yausername.youtubedl_android.mapper.VideoInfo
import java.util.Locale

object UrlAndFormatUtils {

    private val urlRegex = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val trailingPunctuation = charArrayOf('.', ',', ';', ':', ')', ']', '}', '!', '?')
    private val invalidFileNameChars = Regex("""[\\/:*?"<>|\u0000-\u001F]+""")
    private val whitespaceRegex = Regex("""\s+""")

    fun extractFirstUrl(sharedText: String?): String? {
        if (sharedText.isNullOrBlank()) return null
        val match = urlRegex.find(sharedText) ?: return null
        return match.value.trimEnd(*trailingPunctuation).takeIf { isValidHttpUrl(it) }
    }

    fun extractBatchUrls(multilineText: String): List<String> {
        if (multilineText.isBlank()) return emptyList()
        val results = LinkedHashSet<String>()
        multilineText.lineSequence().forEach { line ->
            urlRegex.findAll(line).forEach { match ->
                val cleaned = match.value.trimEnd(*trailingPunctuation)
                if (isValidHttpUrl(cleaned)) {
                    results.add(cleaned)
                }
            }
        }
        return results.toList()
    }

    fun isValidHttpUrl(candidate: String): Boolean {
        val trimmed = candidate.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return false
        }
        val withoutScheme = trimmed.substringAfter("://")
        val host = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        return host.isNotBlank() && host.contains('.') && !host.contains(' ')
    }

    fun sanitizeFileName(raw: String, maxLen: Int = 90): String {
        val cleaned = raw
            .replace(invalidFileNameChars, " ")
            .replace(whitespaceRegex, " ")
            .trim()
            .trim('.')
        val base = cleaned.ifEmpty { "mediaflow_output" }
        return if (base.length > maxLen) {
            base.take(maxLen).trimEnd(' ', '_', '-', '.')
                .ifEmpty { "mediaflow_output" }
        } else {
            base
        }
    }

    fun stripFileExtension(fileName: String): String {
        val dotIndex = fileName.lastIndexOf('.')
        return if (dotIndex > 0) fileName.substring(0, dotIndex) else fileName
    }

    fun formatDuration(seconds: Long): String {
        val safeSeconds = seconds.coerceAtLeast(0L)
        val hours = safeSeconds / 3600
        val minutes = (safeSeconds % 3600) / 60
        val secs = safeSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, secs)
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "Unknown size"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun mapVideoInfoToPreview(url: String, info: VideoInfo): MediaPreview {
        val formats: List<VideoFormat> = info.formats ?: emptyList()

        val bestAudioSize = formats
            .filter { f -> isAudioOnlyFormat(f) }
            .maxOfOrNull { effectiveSize(it) }
            ?.takeIf { it > 0L }

        val heights = mutableSetOf<Int>()
        val estimatedSizesByHeight = mutableMapOf<Int, Long>()

        val targetBuckets = listOf(1080, 720, 480, 360)
        for (bucket in targetBuckets) {
            val matching = formats.filter { f ->
                f.height in 1..bucket && hasVideoStream(f)
            }
            val bestCandidate = matching.maxWithOrNull(
                compareBy<VideoFormat> { it.height }
                    .thenBy { if (it.ext.equals("mp4", ignoreCase = true)) 1 else 0 }
                    .thenBy { effectiveSize(it) }
            )
            if (bestCandidate != null && bestCandidate.height > 0) {
                val videoSize = effectiveSize(bestCandidate)
                val totalEstimate = if (videoSize > 0L) {
                    if (isMuxedFormat(bestCandidate)) {
                        videoSize
                    } else {
                        videoSize + (bestAudioSize ?: 0L)
                    }
                } else {
                    0L
                }
                if (totalEstimate > 0L) {
                    estimatedSizesByHeight[bucket] = totalEstimate
                }
            }
        }

        formats.forEach { f ->
            if (f.height > 0 && hasVideoStream(f)) {
                heights.add(f.height)
            }
        }

        val title = info.title?.takeIf { it.isNotBlank() }
            ?: info.fulltitle?.takeIf { it.isNotBlank() }
            ?: "Untitled Media"
        val uploader = info.uploader?.takeIf { it.isNotBlank() } ?: "Unknown creator"
        val extractor = info.extractorKey?.takeIf { it.isNotBlank() }
            ?: info.extractor?.takeIf { it.isNotBlank() }
            ?: "Web"
        val thumbnail = info.thumbnail?.takeIf { it.isNotBlank() }
            ?: info.thumbnails?.lastOrNull { !it.url.isNullOrBlank() }?.url

        return MediaPreview(
            url = url,
            title = title,
            uploader = uploader,
            extractor = extractor,
            durationSeconds = info.duration.coerceAtLeast(0),
            thumbnailUrl = thumbnail,
            availableHeights = heights.sortedDescending(),
            estimatedSizesByHeight = estimatedSizesByHeight,
            bestAudioSizeBytes = bestAudioSize
        )
    }

    private fun hasVideoStream(format: VideoFormat): Boolean {
        val vcodec = format.vcodec
        return !vcodec.isNullOrBlank() && !vcodec.equals("none", ignoreCase = true)
    }

    private fun isAudioOnlyFormat(format: VideoFormat): Boolean {
        val vcodec = format.vcodec
        val acodec = format.acodec
        val noVideo = vcodec.isNullOrBlank() || vcodec.equals("none", ignoreCase = true)
        val hasAudio = !acodec.isNullOrBlank() && !acodec.equals("none", ignoreCase = true)
        return noVideo && hasAudio
    }

    private fun isMuxedFormat(format: VideoFormat): Boolean {
        val acodec = format.acodec
        return hasVideoStream(format) && !acodec.isNullOrBlank() && !acodec.equals("none", ignoreCase = true)
    }

    private fun effectiveSize(format: VideoFormat): Long {
        return when {
            format.fileSize > 0L -> format.fileSize
            format.fileSizeApproximate > 0L -> format.fileSizeApproximate
            else -> 0L
        }
    }
}
