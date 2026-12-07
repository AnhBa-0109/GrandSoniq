package ntu.ntth.grandsoniq.core.ui

/**
 * Tính toán các bước hoán đổi vị trí khi kéo theo trục dọc dựa trên chiều cao hàng đo được.
 * Tái sử dụng chung giữa QueueSheet và PlaylistDetailScreen.
 */
internal data class VerticalDragStepResult(
    val nextIndex: Int,
    val remainingOffsetY: Float
)

internal fun stepVerticalDragSwap(
    currentIndex: Int,
    itemCount: Int,
    dragOffsetY: Float,
    rowHeightPx: Float,
    onSwap: (fromIndex: Int, toIndex: Int) -> Unit
): VerticalDragStepResult {
    if (currentIndex !in 0 until itemCount || rowHeightPx <= 1f) {
        return VerticalDragStepResult(currentIndex, dragOffsetY)
    }
    var idx = currentIndex
    var offset = dragOffsetY
    val threshold = rowHeightPx * 0.65f
    while (offset > threshold && idx < itemCount - 1) {
        val target = idx + 1
        onSwap(idx, target)
        idx = target
        offset -= rowHeightPx
    }
    while (offset < -threshold && idx > 0) {
        val target = idx - 1
        onSwap(idx, target)
        idx = target
        offset += rowHeightPx
    }
    return VerticalDragStepResult(idx, offset)
}
