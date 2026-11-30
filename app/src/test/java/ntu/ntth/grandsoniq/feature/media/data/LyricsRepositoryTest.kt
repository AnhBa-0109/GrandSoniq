package ntu.ntth.grandsoniq.feature.media.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsRepositoryTest {

    private val repository = LyricsRepository()

    @Test
    fun `parseLyrics handles null and blank strings`() {
        assertTrue(repository.parseLyrics(null).isEmpty())
        assertTrue(repository.parseLyrics("   \n  ").isEmpty())
    }

    @Test
    fun `parseLyrics sorts LRC lines expands multi-timestamps and ignores metadata`() {
        val raw = """
            [ar:An Nhiên]
            [ti:Sau cơn mưa]
            [00:15.50]Đoạn sau
            [00:05.00][01:02.250]Điệp khúc ngân vang
            [00:01.2]Lời mở đầu
        """.trimIndent()

        val lines = repository.parseLyrics(raw)

        assertTrue(repository.isSyncedLyrics(lines))
        assertEquals(
            listOf(
                LyricLine(1_200L, "Lời mở đầu"),
                LyricLine(5_000L, "Điệp khúc ngân vang"),
                LyricLine(15_500L, "Đoạn sau"),
                LyricLine(62_250L, "Điệp khúc ngân vang")
            ),
            lines
        )
    }

    @Test
    fun `parseLyrics falls back to untimed lines when no timestamps exist`() {
        val raw = "Dòng một\\nDòng hai"
        val lines = repository.parseLyrics(raw)

        assertFalse(repository.isSyncedLyrics(lines))
        assertEquals(
            listOf(
                LyricLine(LyricsRepository.UNTIMED_LINE_MS, "Dòng một"),
                LyricLine(LyricsRepository.UNTIMED_LINE_MS, "Dòng hai")
            ),
            lines
        )
        assertEquals(-1, repository.findActiveLineIndex(lines, 5_000L))
    }

    @Test
    fun `findActiveLineIndex returns matching line using binary search`() {
        val lines = listOf(
            LyricLine(2_000L, "Line 0"),
            LyricLine(6_000L, "Line 1"),
            LyricLine(12_000L, "Line 2")
        )

        assertEquals(-1, repository.findActiveLineIndex(lines, 1_500L))
        assertEquals(0, repository.findActiveLineIndex(lines, 2_000L))
        assertEquals(1, repository.findActiveLineIndex(lines, 9_999L))
        assertEquals(2, repository.findActiveLineIndex(lines, 30_000L))
    }
}
