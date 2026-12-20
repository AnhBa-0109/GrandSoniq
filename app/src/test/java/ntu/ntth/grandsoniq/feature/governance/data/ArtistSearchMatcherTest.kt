package ntu.ntth.grandsoniq.feature.governance.data

import ntu.ntth.grandsoniq.core.model.Artist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistSearchMatcherTest {

    private val sampleArtists = listOf(
        Artist(id = "art_st", name = "Sơn Tùng M-TP", bio = "Ca sĩ V-Pop", isVerified = true),
        Artist(id = "art_mt", name = "Mỹ Tâm", bio = "Nhạc sĩ Pop", isVerified = true),
        Artist(id = "art_dv", name = "Đen Vâu", bio = "Rapper Việt", isVerified = true),
        Artist(id = "art_ht", name = "Hải Tú", bio = "Nghệ sĩ độc quyền", isVerified = false),
        Artist(id = "art_mn", name = "MONO", bio = "Pop R&B", isVerified = true),
        Artist(id = "art_ht2", name = "Hoàng Thùy Linh", bio = "V-Pop", isVerified = true)
    )

    @Test
    fun `matches Vietnamese names when user types without accents`() {
        val result = ArtistSearchMatcher.suggestArtists("son tung", sampleArtists)
        assertEquals("art_st", result.firstOrNull()?.id)
    }

    @Test
    fun `matches D with stroke when user types plain d`() {
        val result = ArtistSearchMatcher.suggestArtists("den vau", sampleArtists)
        assertEquals("art_dv", result.firstOrNull()?.id)
    }

    @Test
    fun `matches fuzzy typos and missing characters`() {
        val result = ArtistSearchMatcher.suggestArtists("sontng", sampleArtists)
        assertTrue(result.any { it.id == "art_st" })

        val myTamTypo = ArtistSearchMatcher.suggestArtists("my taam", sampleArtists)
        assertEquals("art_mt", myTamTypo.firstOrNull()?.id)
    }

    @Test
    fun `matches acronyms and word prefixes`() {
        val result = ArtistSearchMatcher.suggestArtists("htl", sampleArtists)
        assertEquals("art_ht2", result.firstOrNull()?.id)
    }

    @Test
    fun `excludes already selected artist ids from suggestions`() {
        val result = ArtistSearchMatcher.suggestArtists(
            query = "",
            artists = sampleArtists,
            excludeIds = setOf("art_st", "art_mt")
        )
        assertFalse(result.any { it.id == "art_st" || it.id == "art_mt" })
    }

    @Test
    fun `findExactMatch matches accent-insensitive and collapsed spaces`() {
        assertEquals("art_st", ArtistSearchMatcher.findExactMatch("  son   tung m-tp ", sampleArtists)?.id)
        assertEquals("art_dv", ArtistSearchMatcher.findExactMatch("Den Vau", sampleArtists)?.id)
        assertNull(ArtistSearchMatcher.findExactMatch("Son Tung", sampleArtists))
        assertNull(ArtistSearchMatcher.findExactMatch("   ", sampleArtists))
    }
}
