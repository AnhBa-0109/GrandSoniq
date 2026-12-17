package ntu.ntth.grandsoniq.feature.player.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.audio.EqualizerController
import ntu.ntth.grandsoniq.core.audio.EqualizerState
import ntu.ntth.grandsoniq.core.audio.ReplayGainState
import ntu.ntth.grandsoniq.core.audio.SleepTimerState
import ntu.ntth.grandsoniq.core.model.AudioUrls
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
    fun queueSheet_preservesEarlierSongsWhenPlayingLaterTrackInQueue() {
        var clickedIndex = -1
        val songs = listOf(
            Song(id = "s1", title = "Bài Trước Một", artistName = "Ca Sĩ A"),
            Song(id = "s2", title = "Bài Trước Hai", artistName = "Ca Sĩ B"),
            Song(id = "s3", title = "Bài Đang Phát", artistName = "Ca Sĩ C"),
            Song(id = "s4", title = "Bài Tiếp Theo", artistName = "Ca Sĩ D")
        )

        composeRule.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                QueueSheetContent(
                    queue = songs,
                    currentIndex = 2,
                    isPlaying = true,
                    autoplayEnabled = false,
                    onPlayAt = { clickedIndex = it },
                    onRemoveAt = {},
                    onMoveAt = { _, _ -> },
                    onToggleAutoplay = {},
                    onSaveQueueAsPlaylist = {}
                )
            }
        }

        composeRule.onNodeWithText("Bài Đang Phát").assertIsDisplayed()
        composeRule.onNodeWithText("Bài Tiếp Theo").assertIsDisplayed()
        composeRule.onNodeWithText("Bài Trước Một").assertIsDisplayed().performClick()
        assertEquals(0, clickedIndex)
    }

    @Test
    fun queueSheet_freeTierShowsPremiumPromptWhenAttemptingToReorder() {
        var upgradeTriggered = 0
        var moveCalled = false
        val songs = listOf(
            Song(id = "s1", title = "Bài Một", artistName = "Ca Sĩ A"),
            Song(id = "s2", title = "Bài Hai", artistName = "Ca Sĩ B")
        )

        composeRule.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                QueueSheetContent(
                    queue = songs,
                    currentIndex = 0,
                    isPlaying = true,
                    autoplayEnabled = false,
                    canReorderQueue = false,
                    onPlayAt = {},
                    onRemoveAt = {},
                    onMoveAt = { _, _ -> moveCalled = true },
                    onReorderRestricted = { upgradeTriggered++ },
                    onToggleAutoplay = {},
                    onSaveQueueAsPlaylist = {}
                )
            }
        }

        composeRule.onNodeWithTag("queue_premium_reorder_banner").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("queue_locked_reorder_1").assertIsDisplayed().performClick()

        assertEquals(2, upgradeTriggered)
        assertEquals(false, moveCalled)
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

    @Test
    fun sleepTimerSheet_hidesUnavailableQualitiesAndHighlightsEffectiveQuality() {
        var selectedQuality: AudioQuality? = null
        val twoTierSong = Song(
            id = "s_two",
            audioUrls = AudioUrls(normal = "https://cdn/128.mp3", high = "https://cdn/320.mp3")
        )

        composeRule.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                SleepTimerSheetContent(
                    sleepTimer = SleepTimerState(),
                    currentQuality = AudioQuality.LOSSLESS,
                    effectiveQuality = AudioQuality.HIGH,
                    currentSong = twoTierSong,
                    onSelectPreset = {},
                    onSelectQuality = { selectedQuality = it }
                )
            }
        }

        composeRule.onNodeWithText("Thường").assertIsDisplayed()
        composeRule.onNodeWithText("Cao").assertIsDisplayed()
        composeRule.onNodeWithText("Lossless").assertDoesNotExist()
        composeRule.onNodeWithText("Cài đặt chung ưu tiên Lossless — bài này hiện phát ở Cao.").assertIsDisplayed()

        composeRule.onNodeWithText("Thường").performClick()
        assertEquals(AudioQuality.NORMAL, selectedQuality)
    }

    @Test
    fun sleepTimerSheet_showsSingleRowForSingleQualitySong() {
        val singleFlacSong = Song(
            id = "s_one_flac",
            audioUrl = "https://cdn/only.flac",
            audioUrls = AudioUrls()
        )

        composeRule.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                SleepTimerSheetContent(
                    sleepTimer = SleepTimerState(),
                    currentQuality = AudioQuality.HIGH,
                    effectiveQuality = AudioQuality.LOSSLESS,
                    currentSong = singleFlacSong,
                    onSelectPreset = {},
                    onSelectQuality = {}
                )
            }
        }

        composeRule.onNodeWithText("Lossless").assertIsDisplayed()
        composeRule.onNodeWithText("Thường").assertDoesNotExist()
        composeRule.onNodeWithText("Cao").assertDoesNotExist()
    }
}
