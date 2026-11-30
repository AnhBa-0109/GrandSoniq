package ntu.ntth.grandsoniq.feature.social.ui

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import ntu.ntth.grandsoniq.feature.social.viewmodel.SocialViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FriendsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun findByPartialNameAndManageIncomingRequests() {
        val viewModel = SocialViewModel()
        compose.setContent { FriendsScreen(viewModel) }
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
    fun showsConversationFromTheDesignAndOpensItsSharedMusic() {
        val viewModel = SocialViewModel()
        compose.setContent { FriendsScreen(viewModel) }
        val firstMessage = compose.onNodeWithText("Có bài nào nghe lúc đi về không?")
        val back = compose.onNodeWithContentDescription("Quay lại")
        assertSlide(compose.onNodeWithText("Hải Nam"), firstMessage, fromRight = true)
        compose.onNodeWithText("Hôm nay,", substring = true).assertExists()
        compose.onNodeWithText("Thử bài này nè").assertExists()
        compose.onNodeWithText("Đường về nhà").assertExists()
        compose.onNodeWithContentDescription("Phát bài Đường về nhà").assertIsNotEnabled()
        val chatBackPosition = back.fetchSemanticsNode().positionInRoot

        assertSlide(
            compose.onNodeWithContentDescription("Thông tin hộp chat"),
            compose.onNodeWithText("Nhạc đã chia sẻ"),
            fromRight = true
        )
        assertEquals(chatBackPosition, back.fetchSemanticsNode().positionInRoot)
        compose.onNodeWithText("Đường về nhà").assertExists()

        assertSlide(back, firstMessage, fromRight = false)
        assertSlide(back, compose.onNodeWithText("Bạn bè"), fromRight = false)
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

    @Test
    fun sendsMessagesInSeparateConversationsAndSharesASong() {
        val viewModel = SocialViewModel()
        compose.setContent { FriendsScreen(viewModel) }
        compose.onNodeWithText("Thu Hà").performClick()
        compose.onNodeWithText("Bạn nghe bài này chưa?").assertExists()
        compose.onNode(hasSetTextAction()).performTextInput("Bài đó hay lắm!")
        compose.onNodeWithContentDescription("Gửi tin nhắn").performClick()
        compose.onNodeWithText("Bài đó hay lắm!").assertExists()

        compose.onNodeWithText("Hồ sơ").assertDoesNotExist()
        compose.onNodeWithContentDescription("Quay lại").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("chill cuoi")
        compose.onNodeWithText("Chill cuối tuần").performClick()
        compose.onNodeWithText("3 thành viên").assertExists()
        compose.onNodeWithText("Mọi người có bài nào hay thì gửi vào đây nhé.").assertExists()
        compose.onNodeWithText("Bài đó hay lắm!").assertDoesNotExist()

        compose.onNodeWithContentDescription("Chia sẻ bài hát").performClick()
        compose.onNodeWithText("Một ngày nhẹ tênh").performClick()
        compose.onNodeWithText("Một ngày nhẹ tênh").assertExists()
        compose.onNodeWithContentDescription("Thông tin hộp chat").performClick()
        compose.onNodeWithText("Nhạc đã chia sẻ").assertExists()
        compose.onNodeWithText("2 bài hát").assertExists()
        compose.onNodeWithText("Một ngày nhẹ tênh").assertExists()
        compose.onNodeWithContentDescription("Phát bài Một ngày nhẹ tênh").assertIsNotEnabled()
        compose.onNodeWithText("Xem hồ sơ").assertIsNotEnabled()
        compose.onNodeWithText("Tắt thông báo").performClick()
        compose.onNodeWithText("Bật thông báo").assertExists()
        compose.onNodeWithContentDescription("Quay lại").performClick()
        compose.onNodeWithText("Một ngày nhẹ tênh").assertExists()
        compose.onNodeWithContentDescription("Quay lại").performClick()
        compose.onNodeWithText("Đã chia sẻ bài hát · Một ngày nhẹ tênh", substring = true).assertExists()
    }
}
