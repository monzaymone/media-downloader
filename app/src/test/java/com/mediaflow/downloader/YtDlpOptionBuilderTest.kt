package com.mediaflow.downloader

import com.mediaflow.downloader.domain.AudioBitrate
import com.mediaflow.downloader.domain.OutputFormat
import com.mediaflow.downloader.domain.VideoQuality
import com.mediaflow.downloader.domain.YtDlpOptionBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YtDlpOptionBuilderTest {

    @Test
    fun videoOptions_1080p_containsHeightCapAndMp4Merge() {
        val options = YtDlpOptionBuilder.buildOptions(
            outputFormat = OutputFormat.MP4,
            videoQuality = VideoQuality.Q1080P,
            audioBitrate = AudioBitrate.B192,
            outputPathTemplate = "/tmp/%(title).120B.%(ext)s"
        )
        val map = options.associate { it.flag to it.value }

        assertTrue(map.containsKey("--newline"))
        assertTrue(map.containsKey("--no-mtime"))
        assertTrue(map.containsKey("--no-playlist"))
        assertEquals("mp4", map["--merge-output-format"])
        assertEquals(
            "bestvideo[height<=1080][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=1080]+bestaudio/best[height<=1080]/best",
            map["-f"]
        )
        assertFalse(map.containsKey("-x"))
    }

    @Test
    fun videoOptions_best_hasNoHeightLimit() {
        val selector = YtDlpOptionBuilder.buildVideoFormatSelector(VideoQuality.BEST)
        assertEquals("bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best", selector)
    }

    @Test
    fun videoOptions_480p_uses480HeightConstraint() {
        val selector = YtDlpOptionBuilder.buildVideoFormatSelector(VideoQuality.Q480P)
        assertTrue(selector.contains("height<=480"))
    }

    @Test
    fun audioOptions_mp3_320k_includesExtractMetadataAndThumbnail() {
        val options = YtDlpOptionBuilder.buildOptions(
            outputFormat = OutputFormat.MP3,
            videoQuality = VideoQuality.BEST,
            audioBitrate = AudioBitrate.B320,
            outputPathTemplate = "/tmp/out.%(ext)s"
        )
        val map = options.associate { it.flag to it.value }

        assertEquals("bestaudio/best", map["-f"])
        assertTrue(map.containsKey("-x"))
        assertEquals("mp3", map["--audio-format"])
        assertEquals("320K", map["--audio-quality"])
        assertTrue(map.containsKey("--embed-metadata"))
        assertTrue(map.containsKey("--embed-thumbnail"))
    }

    @Test
    fun audioOptions_m4a_128k_uses128KQuality() {
        val options = YtDlpOptionBuilder.buildOptions(
            outputFormat = OutputFormat.M4A,
            videoQuality = VideoQuality.Q720P,
            audioBitrate = AudioBitrate.B128,
            outputPathTemplate = "/tmp/out.%(ext)s"
        )
        val map = options.associate { it.flag to it.value }

        assertEquals("m4a", map["--audio-format"])
        assertEquals("128K", map["--audio-quality"])
        assertTrue(map.containsKey("--embed-metadata"))
    }

    @Test
    fun audioOptions_wav_usesQualityZeroWithoutThumbnailEmbedding() {
        val options = YtDlpOptionBuilder.buildOptions(
            outputFormat = OutputFormat.WAV,
            videoQuality = VideoQuality.Q720P,
            audioBitrate = AudioBitrate.B320,
            outputPathTemplate = "/tmp/out.%(ext)s"
        )
        val map = options.associate { it.flag to it.value }

        assertEquals("wav", map["--audio-format"])
        assertEquals("0", map["--audio-quality"])
        assertFalse(map.containsKey("--embed-thumbnail"))
        assertFalse(map.containsKey("--embed-metadata"))
    }
}
