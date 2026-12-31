package com.mediaflow.downloader

import com.mediaflow.downloader.domain.AudioBitrate
import com.mediaflow.downloader.domain.FfmpegCommandBuilder
import com.mediaflow.downloader.domain.OutputFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FfmpegCommandBuilderTest {

    @Test
    fun buildCommand_mp3_usesLibmp3lameAndSelectedBitrate() {
        val cmd = FfmpegCommandBuilder.buildCommand(
            ffmpegPath = "/lib/libffmpeg.so",
            inputPath = "/cache/in.mp4",
            outputPath = "/cache/out.mp3",
            outputFormat = OutputFormat.MP3,
            audioBitrate = AudioBitrate.B320
        )
        assertEquals(
            listOf(
                "/lib/libffmpeg.so", "-y", "-i", "/cache/in.mp4",
                "-vn", "-c:a", "libmp3lame", "-b:a", "320k",
                "-progress", "pipe:1", "-nostats", "/cache/out.mp3"
            ),
            cmd
        )
    }

    @Test
    fun buildCommand_m4a_usesAacAndFaststart() {
        val cmd = FfmpegCommandBuilder.buildCommand(
            ffmpegPath = "/lib/libffmpeg.so",
            inputPath = "/cache/in.mkv",
            outputPath = "/cache/out.m4a",
            outputFormat = OutputFormat.M4A,
            audioBitrate = AudioBitrate.B192
        )
        assertEquals(
            listOf(
                "/lib/libffmpeg.so", "-y", "-i", "/cache/in.mkv",
                "-vn", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart",
                "-progress", "pipe:1", "-nostats", "/cache/out.m4a"
            ),
            cmd
        )
    }

    @Test
    fun buildCommand_wav_usesPcmS16le44100Stereo() {
        val cmd = FfmpegCommandBuilder.buildCommand(
            ffmpegPath = "/lib/libffmpeg.so",
            inputPath = "/cache/in.mp3",
            outputPath = "/cache/out.wav",
            outputFormat = OutputFormat.WAV,
            audioBitrate = AudioBitrate.B128
        )
        assertEquals(
            listOf(
                "/lib/libffmpeg.so", "-y", "-i", "/cache/in.mp3",
                "-vn", "-c:a", "pcm_s16le", "-ar", "44100", "-ac", "2",
                "-progress", "pipe:1", "-nostats", "/cache/out.wav"
            ),
            cmd
        )
    }

    @Test
    fun buildCommand_mp4_usesLibx264OptionalMapsAndFaststart() {
        val cmd = FfmpegCommandBuilder.buildCommand(
            ffmpegPath = "/lib/libffmpeg.so",
            inputPath = "/cache/in.webm",
            outputPath = "/cache/out.mp4",
            outputFormat = OutputFormat.MP4,
            audioBitrate = AudioBitrate.B192
        )
        assertEquals(
            listOf(
                "/lib/libffmpeg.so", "-y", "-i", "/cache/in.webm",
                "-map", "0:v:0?", "-map", "0:a:0?",
                "-c:v", "libx264", "-preset", "veryfast", "-crf", "23", "-pix_fmt", "yuv420p",
                "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart",
                "-progress", "pipe:1", "-nostats", "/cache/out.mp4"
            ),
            cmd
        )
    }

    @Test
    fun parseProgressPercent_handlesOutTimeUsAndMsAndEnd() {
        // 30s out of 60s = 50%
        assertEquals(50f, FfmpegCommandBuilder.parseProgressPercent("out_time_us=30000000", 60_000L)!!, 0.01f)
        // FFmpeg out_time_ms is also microseconds
        assertEquals(25f, FfmpegCommandBuilder.parseProgressPercent("out_time_ms=15000000", 60_000L)!!, 0.01f)
        // Clamped above 100%
        assertEquals(100f, FfmpegCommandBuilder.parseProgressPercent("out_time_us=90000000", 60_000L)!!, 0.01f)
        // Negative elapsed clamps to 0
        assertEquals(0f, FfmpegCommandBuilder.parseProgressPercent("out_time_us=-500", 60_000L)!!, 0.01f)
        // End signal returns 100 even when duration is unknown
        assertEquals(100f, FfmpegCommandBuilder.parseProgressPercent("progress=end", 0L)!!, 0.01f)
        // Zero duration returns null for time lines
        assertNull(FfmpegCommandBuilder.parseProgressPercent("out_time_us=10000000", 0L))
        // Unrelated line returns null
        assertNull(FfmpegCommandBuilder.parseProgressPercent("bitrate=192.0kbits/s", 60_000L))
    }
}
