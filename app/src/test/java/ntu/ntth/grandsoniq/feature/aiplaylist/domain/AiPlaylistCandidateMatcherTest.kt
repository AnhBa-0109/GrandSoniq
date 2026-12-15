package ntu.ntth.grandsoniq.feature.aiplaylist.domain

import ntu.ntth.grandsoniq.core.model.ModerationStatus
import ntu.ntth.grandsoniq.core.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiPlaylistCandidateMatcherTest {

    private fun sampleCatalog(): List<Song> = listOf(
        Song(
            id = "s_nang_tho",
            title = "Nàng Thơ",
            artistId = "art_hoang_dung",
            artistName = "Hoàng Dũng",
            genre = "Ballad",
            genreID = "ballad",
            mood = "Sad",
            bpm = 72,
            vibeTags = listOf("romantic", "chill", "rainy_night", "late_night", "coding"),
            audioUrl = "https://cdn.example/nang_tho.mp3",
            playCount = 500
        ),
        Song(
            id = "s_la_lung",
            title = "Lạ Lùng",
            artistId = "art_vu",
            artistName = "Vũ.",
            genre = "Ballad",
            genreID = "ballad",
            mood = "Sad",
            bpm = 76,
            vibeTags = listOf("indie", "chill", "rainy_night", "coding", "focus"),
            audioUrl = "https://cdn.example/la_lung.mp3",
            isPremium = true,
            playCount = 600
        ),
        Song(
            id = "s_buong_mat_na",
            title = "Buông Lớp Mặt Nạ",
            artistId = "art_khi",
            artistName = "Khỉ Xù Mì",
            genre = "V-Pop",
            genreID = "vpop",
            mood = "Sad",
            bpm = 76,
            vibeTags = listOf("ballad_sad", "rainy_night", "focus"),
            audioUrl = "https://cdn.example/buong.mp3",
            playCount = 300
        ),
        Song(
            id = "s_thanh_do_rap",
            title = "Thành Đô",
            artistId = "art_gurbane",
            artistName = "Gurbane",
            genre = "Rap / Hip-Hop",
            genreID = "rap",
            mood = "Dark",
            bpm = 96,
            vibeTags = listOf("rap", "hip-hop"),
            audioUrl = "https://cdn.example/thanh_do.mp3",
            playCount = 900
        ),
        Song(
            id = "s_hai_dua_tre_feat_rap",
            title = "Hai Đứa Trẻ (Feat. Suboi)",
            artistId = "art_pmc",
            artistName = "Phương Mỹ Chi, Suboi",
            genre = "V-Pop",
            genreID = "vpop",
            mood = "Sad",
            bpm = 86,
            vibeTags = listOf("rap", "feat_rap", "hip-hop"),
            audioUrl = "https://cdn.example/hai_dua_tre.mp3",
            playCount = 850
        ),
        Song(
            id = "s_remix",
            title = "Rồi Nâng Cái Ly (Remix)",
            artistId = "art_nal",
            artistName = "Nal",
            genre = "V-Pop",
            genreID = "vpop",
            mood = "Energetic",
            bpm = 132,
            vibeTags = listOf("remix", "edm", "party"),
            audioUrl = "https://cdn.example/remix.mp3",
            playCount = 700
        ),
        Song(
            id = "s_no_url",
            title = "Bài Chưa Có Link Nhạc",
            artistId = "art_other",
            artistName = "Ca Sĩ A",
            genre = "V-Pop",
            genreID = "vpop",
            mood = "Sad",
            bpm = 74,
            audioUrl = ""
        ),
        Song(
            id = "s_pending",
            title = "Bài Chờ Duyệt",
            artistId = "art_other2",
            artistName = "Ca Sĩ B",
            genre = "V-Pop",
            genreID = "vpop",
            mood = "Sad",
            bpm = 75,
            moderationStatus = ModerationStatus.PENDING,
            audioUrl = "https://cdn.example/pending.mp3"
        )
    )

    @Test
    fun `never selects unapproved songs or tracks without valid audio url`() {
        val filter = AiPlaylistFilterSpec(
            includeGenres = listOf("vpop", "ballad"),
            includeMoods = listOf("sad"),
            targetCount = 20
        )

        val matches = AiPlaylistCandidateMatcher.match(sampleCatalog(), filter)
        val ids = matches.map { it.song.id }.toSet()

        assertFalse("s_no_url" in ids)
        assertFalse("s_pending" in ids)
        assertTrue(ids.all { id -> sampleCatalog().any { it.id == id } })
    }

    @Test
    fun `strictly excludes rap genre and feat rap tracks for rainy coding vpop prompt`() {
        val filter = AiPlaylistPromptFallback.parse("nhạc V-Pop buồn để code đêm mưa, không rap")

        val matches = AiPlaylistCandidateMatcher.match(sampleCatalog(), filter)
        val ids = matches.map { it.song.id }.toSet()

        assertTrue("s_nang_tho" in ids)
        assertTrue("s_la_lung" in ids)
        assertTrue("s_buong_mat_na" in ids)
        assertFalse("s_thanh_do_rap" in ids)
        assertFalse("s_hai_dua_tre_feat_rap" in ids)
        assertFalse("s_remix" in ids)
    }

    @Test
    fun `playableOnlyForFreeTier filters out premium songs`() {
        val filter = AiPlaylistFilterSpec(
            includeGenres = listOf("ballad", "vpop"),
            includeMoods = listOf("sad"),
            excludeGenres = listOf("rap"),
            excludeKeywords = listOf("rap", "remix")
        )

        val matches = AiPlaylistCandidateMatcher.match(
            catalogSongs = sampleCatalog(),
            filter = filter,
            playableOnlyForFreeTier = true
        )

        assertTrue(matches.isNotEmpty())
        assertTrue(matches.none { it.song.isPremium })
        assertFalse(matches.any { it.song.id == "s_la_lung" })
    }

    @Test
    fun `returns empty list instead of inventing tracks when requested genre is not in catalog`() {
        val filter = AiPlaylistFilterSpec(
            includeGenres = listOf("jazz"),
            includeMoods = listOf("chill")
        )

        val matches = AiPlaylistCandidateMatcher.match(sampleCatalog(), filter)

        assertTrue(matches.isEmpty())
    }

    @Test
    fun `distributes artists so one artist does not dominate top recommendations`() {
        val manyFromSameArtist = (1..6).map { i ->
            Song(
                id = "s_same_$i",
                title = "Bài Buồn $i",
                artistId = "art_same",
                artistName = "Nghệ Sĩ A",
                genre = "Ballad",
                genreID = "ballad",
                mood = "Sad",
                bpm = 74,
                audioUrl = "https://cdn.example/$i.mp3",
                playCount = 1000L
            )
        }
        val otherArtist = Song(
            id = "s_other",
            title = "Bài Buồn Khác",
            artistId = "art_other",
            artistName = "Nghệ Sĩ B",
            genre = "Ballad",
            genreID = "ballad",
            mood = "Sad",
            bpm = 74,
            audioUrl = "https://cdn.example/other.mp3",
            playCount = 100L
        )
        val filter = AiPlaylistFilterSpec(
            includeGenres = listOf("ballad"),
            includeMoods = listOf("sad"),
            targetCount = 4
        )

        val matches = AiPlaylistCandidateMatcher.match(manyFromSameArtist + otherArtist, filter)
        val top3Ids = matches.take(3).map { it.song.id }

        assertTrue("s_other" in top3Ids)
        assertEquals(4, matches.size)
    }

    @Test
    fun `relaxes genre or bpm softly when strict matches are scarce while preserving exclusions`() {
        val filter = AiPlaylistFilterSpec(
            includeGenres = listOf("vpop"),
            excludeGenres = listOf("rap"),
            excludeKeywords = listOf("rap", "remix"),
            includeMoods = listOf("sad"),
            bpmMin = 68,
            bpmMax = 78
        )

        val matches = AiPlaylistCandidateMatcher.match(sampleCatalog(), filter)
        val ids = matches.map { it.song.id }.toSet()

        assertTrue("s_buong_mat_na" in ids)
        // Bài ballad buồn lân cận vẫn được gợi ý mềm nhưng tuyệt đối không dính rap
        assertTrue("s_nang_tho" in ids)
        assertFalse("s_thanh_do_rap" in ids)
        assertFalse("s_hai_dua_tre_feat_rap" in ids)
        assertTrue(matches.any { it.song.id == "s_nang_tho" && it.matchLevel == AiMatchLevel.RELAXED })
    }
}
