package ntu.ntth.grandsoniq.navigation

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import ntu.ntth.grandsoniq.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GrandSoniqNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun chatComposerKeepsItsHeightWhileSlidingIn() {
        val friendsTab = compose.onNode(hasText("Bạn bè") and isSelectable())
        friendsTab.performClick()
        compose.onNodeWithText("Hải Nam").assertExists()
        val composer = compose.onAllNodesWithContentDescription("Gửi tin nhắn")
        compose.mainClock.autoAdvance = false
        val framePositions = try {
            compose.onNodeWithText("Hải Nam").performSemanticsAction(SemanticsActions.OnClick) { it() }
            List(16) {
                compose.mainClock.advanceTimeByFrame()
                composer.fetchSemanticsNodes().singleOrNull()?.positionInRoot?.y
            }.filterNotNull()
        } finally {
            compose.mainClock.autoAdvance = true
        }
        val settledY = compose.onNodeWithContentDescription("Gửi tin nhắn").fetchSemanticsNode().positionInRoot.y
        assertTrue("Expected to measure the composer during the slide", framePositions.size > 1)
        assertEquals(listOf(settledY), framePositions.distinct())
        friendsTab.assertDoesNotExist()

        compose.onNodeWithContentDescription("Quay lại").performClick()
        friendsTab.assertIsSelected()
    }

    @Test
    fun sharedBarKeepsSelectionInSyncWithHomeAndDiscover() {
        val home = compose.onNode(hasText("Trang chủ") and isSelectable())
        val discover = compose.onNode(hasText("Khám phá") and isSelectable())

        home.assertIsSelected()
        discover.assertIsNotSelected().performClick()
        discover.assertIsSelected()
        home.assertIsNotSelected()
        compose.onNodeWithText("Bài hát, nghệ sĩ, album…").assertExists()
        compose.onNodeWithContentDescription("Thông báo").assertExists()
        compose.onNode(hasText("Thư viện") and isSelectable()).assertIsEnabled()
        val friends = compose.onNode(hasText("Bạn bè") and isSelectable())
        friends.assertIsEnabled().performClick()
        friends.assertIsSelected()
        compose.onNodeWithContentDescription("Thêm bạn").assertExists()

        home.performClick()
        home.assertIsSelected()
        discover.assertIsNotSelected()
        compose.onNodeWithText("Nhạc cho hôm nay").assertExists()
        compose.onNodeWithText("Chào bạn").assertDoesNotExist()
        compose.onNodeWithContentDescription("Thông báo").assertExists()
    }
}
