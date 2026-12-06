package ntu.ntth.grandsoniq.feature.player.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import ntu.ntth.grandsoniq.core.audio.EqualizerController
import ntu.ntth.grandsoniq.core.audio.EqualizerState
import ntu.ntth.grandsoniq.core.audio.ReplayGainState
import ntu.ntth.grandsoniq.core.model.RecognitionRecord
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.feature.discover.ui.AmbientRecognitionSheetContent
import ntu.ntth.grandsoniq.feature.discover.viewmodel.RecognitionPhase
import ntu.ntth.grandsoniq.feature.discover.viewmodel.RecognitionUiState
import ntu.ntth.grandsoniq.integration.auto.AutoMediaTree
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaybackControlsSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun queueSheet_displaysQueueAutoplayAndSavePlaylistControls() {
        var toggledAutoplay = false
        var saveClicked = false
        val songs = listOf(
            Song(id = "s1", title = "Bài Hát Một", artistName = "Ca Sĩ A"),
            Song(id = "s2", title = "Bài Hát Hai", artistName = "Ca Sĩ B")
        )

        composeRule.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                QueueSheetContent(
                    queue = songs,
                    currentIndex = 0,
                    isPlaying = true,
                    autoplayEnabled = false,
                    onPlayAt = {},
                    onRemoveAt = {},
                    onMoveAt = { _, _ -> },
                    onToggleAutoplay = { toggledAutoplay = it },
                    onSaveQueueAsPlaylist = { saveClicked = true }
                )
            }
        }

        composeRule.onNodeWithText("Bài Hát Một").assertIsDisplayed()
        composeRule.onNodeWithText("Bài Hát Hai").assertIsDisplayed()
        composeRule.onNodeWithTag("queue_save_playlist_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("queue_autoplay_switch").assertIsDisplayed().performClick()

        assertTrue(saveClicked)
        assertTrue(toggledAutoplay)
    }

    @Test
    fun equalizerSheet_allowsTogglingEqPresetAndReset() {
        var selectedPreset = ""
        var resetClicked = false
        var eqEnabledValue = false

        composeRule.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                EqualizerSheetContent(
                    eqState = EqualizerState(enabled = false, presetName = EqualizerController.PRESET_FLAT),
                    crossfadeSeconds = 4,
                    gaplessEnabled = true,
                    replayGainState = ReplayGainState(enabled = true, currentTrackGainDb = -3.5f),
                    onToggleEqEnabled = { eqEnabledValue = it },
                    onSelectPreset = { selectedPreset = it },
                    onChangeBandLevel = { _, _ -> },
                    onResetFlat = { resetClicked = true },
                    onCrossfadeChange = {},
                    onToggleGapless = {},
                    onToggleReplayGain = {}
                )
            }
        }

        composeRule.onNodeWithText("Equalizer & Âm thanh").assertIsDisplayed()
        composeRule.onNodeWithText("Rock").performClick()
        composeRule.onNodeWithTag("eq_reset_button").performClick()
        composeRule.onNodeWithTag("eq_enable_switch").performClick()

        assertEquals("Rock", selectedPreset)
        assertTrue(resetClicked)
        assertTrue(eqEnabledValue)
    }

    @Test
    fun recognitionSheet_displaysMatchedResultAndHistoryActions() {
        var playRecordClicked = false
        var addPlaylistClicked = false
        val matched = RecognitionRecord(
            id = 1L,
            songId = "s_rec",
            title = "Có Hẹn Với Thanh Xuân",
            artistName = "MONSTAR",
            matchSource = "audd"
        )

        composeRule.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                AmbientRecognitionSheetContent(
                    state = RecognitionUiState(
                        phase = RecognitionPhase.RESULT,
                        matchedRecord = matched,
                        history = listOf(matched)
                    ),
                    onStartListening = {},
                    onStopEarly = {},
                    onCancel = {},
                    onQueryChange = {},
                    onSubmitQuery = {},
                    onPlayRecord = { playRecordClicked = true },
                    onAddToPlaylist = { addPlaylistClicked = true },
                    onDeleteHistoryItem = {},
                    onClearHistory = {},
                    onClose = {}
                )
            }
        }

        composeRule.onNodeWithText("Có Hẹn Với Thanh Xuân").assertIsDisplayed()
        composeRule.onNodeWithText("Nghe ngay").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Playlist").assertIsDisplayed().performClick()

        assertTrue(playRecordClicked)
        assertTrue(addPlaylistClicked)
    }

    @Test
    fun autoMediaTree_toPlayableMediaItemResolvesUriAndArtworkOnAndroidRuntime() {
        val song = Song(
            id = "s_auto",
            title = "Có Chàng Trai Viết Lên Cây",
            artistName = "Phan Mạnh Quỳnh",
            coverUrl = "https://cdn.example/cover.jpg"
        )
        val item = AutoMediaTree.toPlayableMediaItem(song, "https://cdn.example/audio.mp3")
        assertEquals("s_auto", item.mediaId)
        assertEquals("https://cdn.example/audio.mp3", item.localConfiguration?.uri?.toString())
        assertEquals("https://cdn.example/cover.jpg", item.mediaMetadata.artworkUri?.toString())
    }
}
