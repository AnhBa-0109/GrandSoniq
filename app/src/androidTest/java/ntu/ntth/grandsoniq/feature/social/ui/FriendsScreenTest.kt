package ntu.ntth.grandsoniq.feature.social.ui

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import ntu.ntth.grandsoniq.feature.social.viewmodel.SocialViewModel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FriendsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun findByPartialNameAndManageIncomingRequests() {
        val viewModel = SocialViewModel()
        compose.setContent { FriendsScreen(viewModel) }
        compose.onNodeWithText("Đề xuất bạn bè").assertExists()
        compose.onNodeWithText("1 Bạn bè chung").assertExists()
        compose.onNodeWithText("Nghe 20 phút trước").assertExists()

        compose.onNodeWithText("Nguyễn Văn A").performClick()
        compose.onNodeWithText("@nguyen-van-a").assertDoesNotExist()
        compose.onNodeWithText("Playlist công khai").assertExists()
        compose.onNodeWithText("Lời mời").assertDoesNotExist()
        compose.onNodeWithText("Theo dõi").performClick()
        compose.onNodeWithText("Đang theo dõi").assertExists()
        compose.onNodeWithContentDescription("Quay lại").performClick()
        compose.onNodeWithText("Đề xuất bạn bè").assertExists()

        compose.onNodeWithContentDescription("Thêm bạn").performClick()

        compose.onNode(hasSetTextAction()).performTextInput("nguyen van")
        compose.onNodeWithText("Nguyễn Văn A").assertExists()
        compose.onNodeWithText("Phạm Văn B").assertDoesNotExist()
        compose.onNodeWithText("Kết bạn").performClick()
        compose.onNodeWithText("Đã gửi").assertExists()

        compose.onNodeWithText("Lời mời").performClick()
        compose.onAllNodesWithText("Chấp nhận").onFirst().performClick()
        compose.onNodeWithText("Mai Anh").assertDoesNotExist()
        compose.onNodeWithText("Từ chối").performClick()
        compose.onNodeWithText("Bạn chưa có lời mời kết bạn.").assertExists()

        compose.onNodeWithContentDescription("Quay lại").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("mai anh")
        compose.onNodeWithText("Mai Anh").assertExists()
        compose.onNodeWithText("Bảo Nam").assertDoesNotExist()
    }

    @Test
    fun opensTheSelectedFriendProfileAndPreservesSearchOnReturn() {
        val viewModel = SocialViewModel()
        compose.setContent { FriendsScreen(viewModel) }
        val search = compose.onNode(hasSetTextAction())
        search.performTextInput("minh anh")
        compose.onNodeWithText("Thu Hà").assertDoesNotExist()

        assertSlide(
            compose.onNodeWithText("Minh Anh"),
            compose.onNodeWithText("Playlist công khai"),
            fromRight = true
        )
        compose.onNodeWithText("Minh Anh").assertExists()
        compose.onNodeWithText("Playlist công khai").assertExists()
        compose.onNodeWithText("List nhạc Chill").assertExists()
        compose.onNodeWithText("12 Bài hát").assertExists()
        compose.onNodeWithText("10.30k").assertExists()
        compose.onNodeWithText("Theo dõi").performClick()
        compose.onNodeWithText("Đang theo dõi").assertExists()
        compose.onNodeWithText("Nhắn tin").assertDoesNotExist()

        assertSlide(
            compose.onNodeWithContentDescription("Quay lại"),
            compose.onNodeWithText("Bạn bè"),
            fromRight = false
        )
        compose.onNodeWithText("Minh Anh").assertExists()
        compose.onNodeWithText("Thu Hà").assertDoesNotExist()

        search.performTextClearance()
        compose.onNodeWithText("Thu Hà").performClick()
        compose.onNodeWithText("Thu Hà").assertExists()
        compose.onNodeWithText("Chưa có playlist công khai.").assertExists()
        compose.onNodeWithText("List nhạc Chill").assertDoesNotExist()

        compose.onNodeWithContentDescription("Quay lại").performClick()
        search.performTextInput("minh anh")
        compose.onNodeWithText("Minh Anh").performClick()
        compose.onNodeWithText("Đang theo dõi").performClick()
        compose.onNodeWithText("Theo dõi").assertExists()
    }

    private fun assertSlide(
        trigger: SemanticsNodeInteraction,
        incoming: SemanticsNodeInteraction,
        fromRight: Boolean
    ) {
        compose.mainClock.autoAdvance = false
        try {
            trigger.performClick()
            compose.mainClock.advanceTimeBy(144)
            val movingX = incoming.fetchSemanticsNode().positionInRoot.x
            compose.mainClock.advanceTimeBy(320)
            val restingX = incoming.fetchSemanticsNode().positionInRoot.x
            assertTrue(
                "Expected horizontal motion from ${if (fromRight) "right" else "left"}: $movingX → $restingX",
                if (fromRight) movingX > restingX else movingX < restingX
            )
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

}
