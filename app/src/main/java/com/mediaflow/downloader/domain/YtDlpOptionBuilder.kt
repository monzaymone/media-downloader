package com.mediaflow.downloader.domain

import com.yausername.youtubedl_android.YoutubeDLRequest

data class YtDlpOption(val flag: String, val value: String? = null)

object YtDlpOptionBuilder {

    const val DEFAULT_OUTPUT_TEMPLATE = "%(title).120B.%(ext)s"

    fun buildOptions(
        outputFormat: OutputFormat,
        videoQuality: VideoQuality,
        audioBitrate: AudioBitrate,
        outputPathTemplate: String,
        allowPlaylist: Boolean = false
    ): List<YtDlpOption> {
        val options = mutableListOf(
            YtDlpOption("--newline"),
            YtDlpOption("--no-mtime"),
            YtDlpOption("--restrict-filenames"),
            YtDlpOption("-o", outputPathTemplate)
        )

        if (!allowPlaylist) {
            options += YtDlpOption("--no-playlist")
        }

        if (!outputFormat.isAudioOnly) {
            val selector = buildVideoFormatSelector(videoQuality)
            options += YtDlpOption("-f", selector)
            options += YtDlpOption("--merge-output-format", outputFormat.extension)
        } else {
            options += YtDlpOption("-f", "bestaudio/best")
            options += YtDlpOption("-x")
            options += YtDlpOption("--audio-format", outputFormat.extension)
            if (outputFormat.supportsBitrate) {
                options += YtDlpOption("--audio-quality", audioBitrate.ytdlpArg)
                options += YtDlpOption("--embed-metadata")
                options += YtDlpOption("--embed-thumbnail")
            } else {
                options += YtDlpOption("--audio-quality", "0")
            }
        }

        return options
    }

    fun buildVideoFormatSelector(quality: VideoQuality): String {
        val maxHeight = quality.maxHeight
        return if (maxHeight != null) {
            "bestvideo[height<=$maxHeight][ext=mp4]+bestaudio[ext=m4a]/" +
                "bestvideo[height<=$maxHeight]+bestaudio/" +
                "best[height<=$maxHeight]/best"
        } else {
            "bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best"
        }
    }

    fun buildRequest(
        url: String,
        outputFormat: OutputFormat,
        videoQuality: VideoQuality,
        audioBitrate: AudioBitrate,
        outputDirPath: String,
        allowPlaylist: Boolean = false
    ): YoutubeDLRequest {
        val request = YoutubeDLRequest(url)
        val template = "${outputDirPath.trimEnd('/')}/$DEFAULT_OUTPUT_TEMPLATE"
        buildOptions(
            outputFormat = outputFormat,
            videoQuality = videoQuality,
            audioBitrate = audioBitrate,
            outputPathTemplate = template,
            allowPlaylist = allowPlaylist
        ).forEach { option ->
            if (option.value != null) {
                request.addOption(option.flag, option.value)
            } else {
                request.addOption(option.flag)
            }
        }
        return request
    }

    fun formatQualitySummary(
        outputFormat: OutputFormat,
        videoQuality: VideoQuality?,
        audioBitrate: AudioBitrate?
    ): String {
        return when {
            !outputFormat.isAudioOnly -> "${outputFormat.displayName} • ${(videoQuality ?: VideoQuality.BEST).shortLabel}"
            outputFormat.supportsBitrate -> "${outputFormat.displayName} • ${(audioBitrate ?: AudioBitrate.B192).label}"
            else -> "${outputFormat.displayName} • Lossless PCM"
        }
    }
}
