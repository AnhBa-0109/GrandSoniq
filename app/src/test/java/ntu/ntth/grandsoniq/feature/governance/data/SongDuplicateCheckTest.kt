package ntu.ntth.grandsoniq.feature.governance.data

import ntu.ntth.grandsoniq.core.model.ModerationStatus
import ntu.ntth.grandsoniq.core.model.Song
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SongDuplicateCheckTest {

    private val existingApprovedSong = Song(
        id = "song_1",
        title = "Nắng Ấm Xa Dần",
        artistId = "art_st",
        artistIds = listOf("art_st"),
        artistName = "Sơn Tùng M-TP",
        moderationStatus = ModerationStatus.APPROVED
    )

    private val existingPendingSong = Song(
        id = "song_2",
        title = "Chúng Ta Của Hiện Tại",
        artistId = "art_st",
        artistIds = listOf("art_st"),
        artistName = "Sơn Tùng M-TP",
        moderationStatus = ModerationStatus.PENDING
    )

    @Test
    fun `allows same song title when artist is different`() {
        assertFalse(
            AdminGovernanceService.isDuplicateSongMatch(
                existing = existingApprovedSong,
                title = "Nắng Ấm Xa Dần",
                targetArtistIds = listOf("art_other"),
                targetArtistName = "Ca Sĩ Cover"
            )
        )
    }

    @Test
    fun `blocks duplicate when both title and artist id match`() {
        assertTrue(
            AdminGovernanceService.isDuplicateSongMatch(
                existing = existingPendingSong,
                title = "  chúng   ta  của hiện tại ",
                targetArtistIds = listOf("art_st"),
                targetArtistName = "Sơn Tùng M-TP"
            )
        )
    }

    @Test
    fun `blocks duplicate when both title and artist name match even before artist id resolved`() {
        assertTrue(
            AdminGovernanceService.isDuplicateSongMatch(
                existing = existingApprovedSong,
                title = "nắng ấm xa dần",
                targetArtistIds = emptyList(),
                targetArtistName = "  sơn tùng  m-tp "
            )
        )
    }

    @Test
    fun `allows resubmitting same title and artist if previous submission was rejected or removed`() {
        val rejected = existingApprovedSong.copy(moderationStatus = ModerationStatus.REJECTED)
        val removed = existingApprovedSong.copy(moderationStatus = ModerationStatus.REMOVED)
        assertFalse(
            AdminGovernanceService.isDuplicateSongMatch(
                existing = rejected,
                title = "Nắng Ấm Xa Dần",
                targetArtistIds = listOf("art_st"),
                targetArtistName = "Sơn Tùng M-TP"
            )
        )
        assertFalse(
            AdminGovernanceService.isDuplicateSongMatch(
                existing = removed,
                title = "Nắng Ấm Xa Dần",
                targetArtistIds = listOf("art_st"),
                targetArtistName = "Sơn Tùng M-TP"
            )
        )
    }

    @Test
    fun `allows different song title for same artist`() {
        assertFalse(
            AdminGovernanceService.isDuplicateSongMatch(
                existing = existingApprovedSong,
                title = "Cơn Mưa Ngang Qua",
                targetArtistIds = listOf("art_st"),
                targetArtistName = "Sơn Tùng M-TP"
            )
        )
    }
}
