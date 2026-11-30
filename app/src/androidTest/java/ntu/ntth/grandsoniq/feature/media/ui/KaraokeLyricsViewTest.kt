package ntu.ntth.grandsoniq.feature.media.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.feature.media.data.LyricLine
import ntu.ntth.grandsoniq.feature.player.viewmodel.PlayerUiState
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KaraokeLyricsViewTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun karaokeLyricsScreen_rendersLinesAndSeeksOnLineTap() {
        var seekedPosition = -1L
        var backClicked = false

        val state = PlayerUiState(
            currentSong = Song(
                id = "s_lyrics",
                title = "Ánh Trăng Đêm",
                artistName = "Hải Nam",
                duration = 180_000L
            ),
            isPlaying = true,
            currentPositionMs = 15_000L,
            durationMs = 180_000L,
            progress = 15_000f / 180_000f,
            lyrics = listOf(
                LyricLine(0L, "Gió nhẹ lướt qua thềm"),
                LyricLine(12_000L, "Ánh trăng sáng soi màn đêm"),
                LyricLine(25_000L, "Câu hát mãi ngân vang")
            ),
            hasSyncedLyrics = true,
            activeLyricIndex = 1
        )

        composeRule.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                KaraokeLyricsScreen(
                    state = state,
                    onBack = { backClicked = true },
                    onSeekTo = { seekedPosition = it },
                    onTogglePlayPause = {},
                    onSkipPrevious = {},
                    onSkipNext = {},
                    onShare = {}
                )
            }
        }

        composeRule.onNodeWithText("Ánh Trăng Đêm").assertIsDisplayed()
        composeRule.onNodeWithText("Karaoke").assertIsDisplayed()
        composeRule.onNodeWithText("Câu hát mãi ngân vang").assertIsDisplayed().performClick()
        assertEquals(25_000L, seekedPosition)

        composeRule.onNodeWithTag("lyrics_karaoke_toggle").performClick()
        composeRule.onNodeWithTag("lyrics_back_button").performClick()
        assertTrue(backClicked)
    }

    @Test
    fun karaokeLyricsScreen_showsEmptyStateWhenLyricsMissing() {
        composeRule.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                KaraokeLyricsScreen(
                    state = PlayerUiState(
                        currentSong = Song(id = "s_empty", title = "Không Lời"),
                        lyrics = emptyList()
                    ),
                    onBack = {},
                    onSeekTo = {},
                    onTogglePlayPause = {},
                    onSkipPrevious = {},
                    onSkipNext = {},
                    onShare = {}
                )
            }
        }

        composeRule.onNodeWithText("Chưa có lời bài hát cho ca khúc này").assertIsDisplayed()
    }
}
