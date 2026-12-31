package com.mediaflow.downloader.domain

enum class TaskSourceType {
    URL_DOWNLOAD,
    LOCAL_CONVERSION
}

enum class MediaMode(val label: String) {
    VIDEO("Video"),
    AUDIO("Audio")
}

enum class OutputFormat(
    val extension: String,
    val displayName: String,
    val mimeType: String,
    val isAudioOnly: Boolean,
    val supportsBitrate: Boolean
) {
    MP4("mp4", "MP4", "video/mp4", isAudioOnly = false, supportsBitrate = false),
    MP3("mp3", "MP3", "audio/mpeg", isAudioOnly = true, supportsBitrate = true),
    M4A("m4a", "M4A", "audio/mp4", isAudioOnly = true, supportsBitrate = true),
    WAV("wav", "WAV", "audio/wav", isAudioOnly = true, supportsBitrate = false)
}

enum class VideoQuality(
    val label: String,
    val shortLabel: String,
    val maxHeight: Int?
) {
    BEST("Best Available", "Best", null),
    Q1080P("1080p Full HD", "1080p", 1080),
    Q720P("720p HD", "720p", 720),
    Q480P("480p SD", "480p", 480),
    Q360P("360p Saver", "360p", 360)
}

enum class AudioBitrate(
    val label: String,
    val kbps: Int,
    val ffmpegArg: String,
    val ytdlpArg: String
) {
    B320("320 kbps", 320, "320k", "320K"),
    B192("192 kbps", 192, "192k", "192K"),
    B128("128 kbps", 128, "128k", "128K")
}

enum class TaskStatus {
    QUEUED,
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELED
}

enum class QueueFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed"),
    FAILED("Failed")
}

data class MediaPreview(
    val url: String,
    val title: String,
    val uploader: String,
    val extractor: String,
    val durationSeconds: Int,
    val thumbnailUrl: String?,
    val availableHeights: List<Int>,
    val estimatedSizesByHeight: Map<Int, Long>,
    val bestAudioSizeBytes: Long?
)

data class LocalFileDetails(
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long
)

data class ExportedMedia(
    val contentUriString: String,
    val displayPath: String,
    val sizeBytes: Long
)
