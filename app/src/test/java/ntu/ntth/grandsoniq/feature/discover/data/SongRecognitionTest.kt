package ntu.ntth.grandsoniq.feature.discover.data

import ntu.ntth.grandsoniq.core.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SongRecognitionTest {

    @Test
    fun `normalizeText strips Vietnamese accents timestamps and punctuation`() {
        val raw = "[00:24.15] Chiều Hôm Ấy — Đường về nhà!"
        assertEquals("chieu hom ay duong ve nha", RecognitionMatcher.normalizeText(raw))
    }

    @Test
    fun `buildWavBytes writes valid RIFF WAVE header and expected payload size`() {
        val samples = ShortArray(160) { (it * 100).toShort() }
        val wav = RecognitionMatcher.buildWavBytes(samples, sampleRateHz = 16_000)
        assertEquals(44 + samples.size * 2, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
    }

    @Test
    fun `parseAuddJson extracts title artist cover and preview`() {
        val json = """
            {
              "status": "success",
              "result": {
                "artist": "Sơn Tùng M-TP",
                "title": "Chúng Ta Của Hiện Tại",
                "album": "Single",
                "song_link": "https://lis.tn/abc",
                "spotify": {
                  "preview_url": "https://cdn/preview.mp3",
                  "album": {
                    "images": [
                      { "url": "https://cdn/cover.jpg" }
                    ]
                  }
                }
              }
            }
        """.trimIndent()

        val parsed = RecognitionMatcher.parseAuddJson(json)
        assertNotNull(parsed)
        assertEquals("Chúng Ta Của Hiện Tại", parsed?.title)
        assertEquals("Sơn Tùng M-TP", parsed?.artist)
        assertEquals("https://cdn/cover.jpg", parsed?.coverUrl)
        assertEquals("https://cdn/preview.mp3", parsed?.previewUrl)

        assertNull(RecognitionMatcher.parseAuddJson("""{"status":"success","result":null}"""))
        assertNull(RecognitionMatcher.parseAuddJson("""{"status":"error"}"""))
    }

    @Test
    fun `matchByQueryOrLyrics and matchAuddToCatalog find matching catalog songs`() {
        val s1 = Song(
            id = "s1",
            title = "Chiều Hôm Ấy",
            artistName = "JayKii",
            lyrics = "[00:10.00] Lần đầu gặp gỡ dưới ánh chiều\n[00:15.00] Câu ca còn đọng lại mãi"
        )
        val s2 = Song(
            id = "s2",
            title = "Nàng Thơ",
            artistName = "Hoàng Dũng",
            lyrics = "[00:08.00] Em ngày xưa khác rồi"
        )

        val lyricMatches = RecognitionMatcher.matchByQueryOrLyrics("dong lai mai", listOf(s1, s2))
        assertEquals(listOf("s1"), lyricMatches.map { it.id })

        val auddMatch = ExternalAuddMatch(title = "Nang Tho", artist = "Hoang Dung")
        val catalogHit = RecognitionMatcher.matchAuddToCatalog(auddMatch, listOf(s1, s2))
        assertEquals("s2", catalogHit?.id)

        assertEquals(null, RecognitionMatcher.matchAuddToCatalog(auddMatch.copy(artist = "Unknown"), listOf(s2)))
        assertEquals(null, RecognitionMatcher.matchAuddToCatalog(auddMatch, listOf(s2, s2.copy(id = "other"))))
    }
}
