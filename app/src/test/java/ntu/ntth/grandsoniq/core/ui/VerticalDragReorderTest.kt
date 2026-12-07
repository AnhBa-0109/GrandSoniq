package ntu.ntth.grandsoniq.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class VerticalDragReorderTest {

    @Test
    fun `stepVerticalDragSwap swaps forward and backward smoothly`() {
        val items = mutableListOf("a", "b", "c", "d")
        val rowHeight = 100f

        // Drag index 0 down by 170px -> crosses 0.65 * 100 twice (0->1, 1->2? Wait: 170 - 100 = 70 > 65!)
        val downResult = stepVerticalDragSwap(
            currentIndex = 0,
            itemCount = items.size,
            dragOffsetY = 170f,
            rowHeightPx = rowHeight
        ) { from, to ->
            val moved = items.removeAt(from)
            items.add(to, moved)
        }

        assertEquals(2, downResult.nextIndex)
        assertEquals(-30f, downResult.remainingOffsetY, 0.01f)
        assertEquals(listOf("b", "c", "a", "d"), items)

        // Drag index 2 back up by 150px (remaining -30 + -150 = -180 -> crosses -65 twice)
        val upResult = stepVerticalDragSwap(
            currentIndex = downResult.nextIndex,
            itemCount = items.size,
            dragOffsetY = downResult.remainingOffsetY - 150f,
            rowHeightPx = rowHeight
        ) { from, to ->
            val moved = items.removeAt(from)
            items.add(to, moved)
        }

        assertEquals(0, upResult.nextIndex)
        assertEquals(20f, upResult.remainingOffsetY, 0.01f)
        assertEquals(listOf("a", "b", "c", "d"), items)
    }
}
