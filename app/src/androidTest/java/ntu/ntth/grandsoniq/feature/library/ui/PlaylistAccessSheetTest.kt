package ntu.ntth.grandsoniq.feature.library.ui

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.*
import ntu.ntth.grandsoniq.core.ui.AccessOptions
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PlaylistAccessSheetTest {
    @get:Rule val ui = createComposeRule()
    private fun text(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    @Test fun fourChoicesStartUnselectedAndAllowSwitching() {
        ui.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                var selected by remember { mutableStateOf<PlaylistAccess?>(null) }
                AccessOptions(selected, true) { selected = it }
            }
        }
        for (mode in PlaylistAccess.entries) ui.onNodeWithText(text(mode.label)).assertIsNotSelected()
        for (mode in PlaylistAccess.entries) {
            ui.onNodeWithText(text(mode.label)).performClick().assertIsSelected()
            ui.onAllNodes(isSelected()).assertCountEquals(1)
        }
    }

    @Test fun vietnameseNarrowLayoutWithLargeText() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val config = android.content.res.Configuration(base.resources.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag("vi"))
        }
        val context = base.createConfigurationContext(config)
        ui.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalContext provides context,
                androidx.compose.ui.platform.LocalConfiguration provides config,
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, 1.3f)
            ) {
                GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.width(296.dp)) {
                        AccessOptions(PlaylistAccess.FRIENDS, true) {}
                    }
                }
            }
        }
        for (mode in PlaylistAccess.entries) ui.onNodeWithText(context.getString(mode.label)).assertIsDisplayed()
        ui.onNodeWithText("Bạn bè").assertIsSelected()
    }

    @Test fun limitedNeedsARecipientAndDefaultsToListener() {
        var result: PlaylistAccessChange? = null
        ui.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                PlaylistAccessSheet(PlaylistAccess.LIMITED, emptyMap(),
                    loadPeople = { listOf(PlaylistMember("b", "Demo B", role = PlaylistRole.LISTENER)) },
                    dismiss = {}, save = { result = it })
            }
        }
        ui.onNodeWithText(text(R.string.playlist_done)).assertIsNotEnabled()
        ui.onNodeWithText("Demo B").performClick()
        ui.onNodeWithText(text(R.string.playlist_done)).performClick()
        ui.runOnIdle { assertEquals(PlaylistAccessChange(PlaylistAccess.LIMITED,
            mapOf("b" to PlaylistRole.LISTENER)), result) }
    }

    @Test fun guestSeesSignInHintAndCannotSave() {
        ui.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                PlaylistAccessSheet(PlaylistAccess.LIMITED, emptyMap(),
                    loadPeople = { throw SecurityException() }, dismiss = {}, save = { error("Unexpected save") })
            }
        }
        ui.onNodeWithText(text(R.string.playlist_err_login_create)).assertIsDisplayed()
        ui.onNodeWithText(text(R.string.playlist_done)).assertIsNotEnabled()
    }

    @Test fun publicToFriendsNeedsConfirmation() {
        var result: PlaylistAccessChange? = null
        ui.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                PlaylistAccessSheet(PlaylistAccess.PUBLIC, emptyMap(),
                    original = Playlist(id = "p", name = "QA21", ownerId = "a", isPublic = true),
                    loadPeople = { emptyList() }, dismiss = {}, save = { result = it })
            }
        }
        ui.onNodeWithText(text(R.string.playlist_friends)).performClick()
        ui.onNodeWithText(text(R.string.common_save)).performClick()
        ui.onNodeWithText(text(R.string.playlist_narrow)).assertIsDisplayed()
        ui.runOnIdle { assertNull(result) }
        ui.onAllNodesWithText(text(R.string.common_save)).onLast().performClick()
        ui.runOnIdle { assertEquals(PlaylistAccessChange(PlaylistAccess.FRIENDS), result) }
    }

    @Test fun cancelSharingChangeLeavesOriginalAlone() {
        var saved = false
        var dismissed = false
        ui.setContent {
            GrandSoniqTheme(darkTheme = true, dynamicColor = false) {
                PlaylistAccessSheet(PlaylistAccess.PRIVATE, emptyMap(),
                    original = Playlist(id = "p", name = "QA21", ownerId = "a", isPublic = false),
                    loadPeople = { error("Should not query people") }, dismiss = { dismissed = true },
                    save = { saved = true })
            }
        }
        ui.onNodeWithText(text(R.string.common_save)).assertIsNotEnabled()
        ui.onNodeWithText(text(R.string.playlist_friends)).performClick()
        ui.onNodeWithText(text(R.string.common_save)).assertIsEnabled()
        ui.onNodeWithText(text(R.string.common_cancel)).performClick()
        ui.runOnIdle { assertTrue(dismissed); assertFalse(saved) }
    }
}
