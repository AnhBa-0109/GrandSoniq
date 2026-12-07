package ntu.ntth.grandsoniq.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrandSoniqFeedbackTest {

    @Test
    fun `inferTypeFromMessage classifies success, error, warning and info cleanly`() {
        assertEquals(
            FeedbackType.SUCCESS,
            GrandSoniqSnackbarGuard.inferTypeFromMessage("Đã thêm vào hàng đợi")
        )
        assertEquals(
            FeedbackType.ERROR,
            GrandSoniqSnackbarGuard.inferTypeFromMessage("Không thể lưu thay đổi lên máy chủ")
        )
        assertEquals(
            FeedbackType.WARNING,
            GrandSoniqSnackbarGuard.inferTypeFromMessage("\"Bài hát\" đã có trong hàng đợi")
        )
        assertEquals(
            FeedbackType.INFO,
            GrandSoniqSnackbarGuard.inferTypeFromMessage("Chất lượng âm thanh: Cao")
        )
    }

    @Test
    fun `shouldSuppressDuplicate blocks identical message within dedup window`() {
        val baseTime = 1_000_000L
        assertFalse(
            GrandSoniqSnackbarGuard.shouldSuppressDuplicate(
                message = "Đã thêm vào hàng đợi",
                type = FeedbackType.SUCCESS,
                nowMs = baseTime
            )
        )
        assertTrue(
            GrandSoniqSnackbarGuard.shouldSuppressDuplicate(
                message = "Đã thêm vào hàng đợi",
                type = FeedbackType.SUCCESS,
                nowMs = baseTime + 500L
            )
        )
        assertFalse(
            GrandSoniqSnackbarGuard.shouldSuppressDuplicate(
                message = "Đã thêm vào hàng đợi",
                type = FeedbackType.SUCCESS,
                nowMs = baseTime + 1_500L
            )
        )
    }
}
