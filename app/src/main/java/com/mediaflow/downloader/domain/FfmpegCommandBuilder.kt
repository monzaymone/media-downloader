package com.mediaflow.downloader.domain

object FfmpegCommandBuilder {

    fun buildCommand(
        ffmpegPath: String,
        inputPath: String,
        outputPath: String,
        outputFormat: OutputFormat,
        audioBitrate: AudioBitrate
    ): List<String> {
        val command = mutableListOf(
            ffmpegPath,
            "-y",
            "-i",
            inputPath
        )

        when (outputFormat) {
            OutputFormat.MP3 -> {
                command.addAll(
                    listOf(
                        "-vn",
                        "-c:a", "libmp3lame",
                        "-b:a", audioBitrate.ffmpegArg
                    )
                )
            }

            OutputFormat.M4A -> {
                command.addAll(
                    listOf(
                        "-vn",
                        "-c:a", "aac",
                        "-b:a", audioBitrate.ffmpegArg,
                        "-movflags", "+faststart"
                    )
                )
            }

            OutputFormat.WAV -> {
                command.addAll(
                    listOf(
                        "-vn",
                        "-c:a", "pcm_s16le",
                        "-ar", "44100",
                        "-ac", "2"
                    )
                )
            }

            OutputFormat.MP4 -> {
                command.addAll(
                    listOf(
                        "-map", "0:v:0?",
                        "-map", "0:a:0?",
                        "-c:v", "libx264",
                        "-preset", "veryfast",
                        "-crf", "23",
                        "-pix_fmt", "yuv420p",
                        "-c:a", "aac",
                        "-b:a", "192k",
                        "-movflags", "+faststart"
                    )
                )
            }
        }

        command.addAll(
            listOf(
                "-progress", "pipe:1",
                "-nostats",
                outputPath
            )
        )
        return command
    }

    /**
     * Parses FFmpeg `-progress pipe:1` lines into a percentage in 0f..100f.
     * Note: Both `out_time_us` and `out_time_ms` emitted by FFmpeg's progress
     * reporter represent elapsed time in microseconds.
     */
    fun parseProgressPercent(line: String, totalDurationMs: Long): Float? {
        val trimmed = line.trim()
        if (trimmed == "progress=end") {
            return 100f
        }
        if (totalDurationMs <= 0L) {
            return null
        }

        val elapsedUs = when {
            trimmed.startsWith("out_time_us=") ->
                trimmed.removePrefix("out_time_us=").toLongOrNull()

            trimmed.startsWith("out_time_ms=") ->
                trimmed.removePrefix("out_time_ms=").toLongOrNull()

            else -> null
        } ?: return null

        if (elapsedUs < 0L) {
            return 0f
        }

        val elapsedMs = elapsedUs / 1000.0
        val percent = (elapsedMs / totalDurationMs.toDouble()) * 100.0
        return percent.toFloat().coerceIn(0f, 100f)
    }
}
