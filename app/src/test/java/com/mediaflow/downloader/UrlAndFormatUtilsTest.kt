package com.mediaflow.downloader

import com.mediaflow.downloader.domain.UrlAndFormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlAndFormatUtilsTest {

    @Test
    fun extractFirstUrl_handlesShareSheetPayloadAndTrailingPunctuation() {
        val shared = "Check out this video! https://youtube.com/watch?v=dQw4w9WgXcQ)."
        assertEquals("https://youtube.com/watch?v=dQw4w9WgXcQ", UrlAndFormatUtils.extractFirstUrl(shared))
    }

    @Test
    fun extractFirstUrl_returnsNullWhenMissingOrInvalid() {
        assertNull(UrlAndFormatUtils.extractFirstUrl("No link here at all"))
        assertNull(UrlAndFormatUtils.extractFirstUrl("   "))
        assertNull(UrlAndFormatUtils.extractFirstUrl(null))
    }

    @Test
    fun extractBatchUrls_deduplicatesAndFiltersInvalidLines() {
        val input = """
            https://example.com/a.mp4
            not a url
            http://sample.org/video?id=2,
            https://example.com/a.mp4
            Watch https://youtu.be/abc123 and https://vimeo.com/999!
        """.trimIndent()

        assertEquals(
            listOf(
                "https://example.com/a.mp4",
                "http://sample.org/video?id=2",
                "https://youtu.be/abc123",
                "https://vimeo.com/999"
            ),
            UrlAndFormatUtils.extractBatchUrls(input)
        )
    }

    @Test
    fun sanitizeFileName_removesIllegalCharsAndTruncates() {
        val dirty = "  My: Best/Video*Ever?  <2026>|Clip.  "
        assertEquals("My Best Video Ever 2026 Clip", UrlAndFormatUtils.sanitizeFileName(dirty))
        assertEquals("mediaflow_output", UrlAndFormatUtils.sanitizeFileName("///:::"))
        val longName = "a".repeat(120)
        assertEquals(90, UrlAndFormatUtils.sanitizeFileName(longName).length)
    }

    @Test
    fun formatDuration_handlesMinutesAndHours() {
        assertEquals("0:00", UrlAndFormatUtils.formatDuration(0L))
        assertEquals("0:45", UrlAndFormatUtils.formatDuration(45L))
        assertEquals("3:07", UrlAndFormatUtils.formatDuration(187L))
        assertEquals("1:05:09", UrlAndFormatUtils.formatDuration(3909L))
    }

    @Test
    fun formatBytes_formatsUnitsClearly() {
        assertEquals("Unknown size", UrlAndFormatUtils.formatBytes(0L))
        assertEquals("512 B", UrlAndFormatUtils.formatBytes(512L))
        assertEquals("2 KB", UrlAndFormatUtils.formatBytes(2048L))
        assertEquals("1.5 MB", UrlAndFormatUtils.formatBytes(1_572_864L))
        assertEquals("2.00 GB", UrlAndFormatUtils.formatBytes(2L * 1024L * 1024L * 1024L))
    }
}
