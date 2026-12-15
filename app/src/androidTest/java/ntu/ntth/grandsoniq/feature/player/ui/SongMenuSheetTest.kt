package ntu.ntth.grandsoniq.feature.player.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.audio.SleepTimerPreset
import ntu.ntth.grandsoniq.core.audio.SleepTimerState
import ntu.ntth.grandsoniq.core.model.AudioUrls
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SongMenuSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun songMenuSheetContent_triggersAllActions() {
        var addedToPlaylist = false
        var playNextClicked = false
        var queueClicked = false
        var shared = false
        var infoClicked = false

        val song = Song(
            id = "s_menu",
            title = "Giấc Mơ Trưa",
            artistId = "art_2",
            artistName = "Thùy Chi",
            albumId = "alb_1"
        )

        composeRule.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                SongMenuSheetContent(
                    song = song,
                    isFavorite = false,
                    onToggleFavorite = {},
                    onAddToPlaylist = { addedToPlaylist = true },
                    onPlayNext = { playNextClicked = true },
                    onAddToQueue = { queueClicked = true },
                    onOpenLyrics = {},
                    onOpenSleepTimer = {},
                    onOpenArtist = {},
                    onOpenAlbum = {},
                    onShare = { shared = true },
                    onShowSongInfo = { infoClicked = true }
                )
            }
        }

        composeRule.onNodeWithText("Giấc Mơ Trưa").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Thêm vào playlist").performClick()
        composeRule.onNodeWithContentDescription("Phát tiếp theo").performClick()
        composeRule.onNodeWithContentDescription("Thêm vào danh sách chờ").performClick()
        composeRule.onNodeWithText("Chia sẻ bài hát").performClick()
        composeRule.onNodeWithText("Thông tin bài hát").performClick()

        assertTrue(addedToPlaylist)
        assertTrue(playNextClicked)
        assertTrue(queueClicked)
        assertTrue(shared)
        assertTrue(infoClicked)
    }

    @Test
    fun sleepTimerSheetContent_selectsPresetAndQuality() {
        var selectedPreset: SleepTimerPreset? = null
        var selectedQuality: AudioQuality? = null

        composeRule.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                SleepTimerSheetContent(
                    sleepTimer = SleepTimerState(
                        isActive = true,
                        preset = SleepTimerPreset.FIFTEEN_MINUTES,
                        remainingMs = 900_000L
                    ),
                    currentQuality = AudioQuality.HIGH,
                    currentSong = Song(
                        id = "s_q",
                        audioUrls = AudioUrls(normal = "n", high = "h", lossless = "l")
                    ),
                    onSelectPreset = { selectedPreset = it },
                    onSelectQuality = { selectedQuality = it }
                )
            }
        }

        composeRule.onNodeWithText("30 phút").performClick()
        composeRule.onNodeWithText("Lossless").performClick()

        assertEquals(SleepTimerPreset.THIRTY_MINUTES, selectedPreset)
        assertEquals(AudioQuality.LOSSLESS, selectedQuality)
    }
}
