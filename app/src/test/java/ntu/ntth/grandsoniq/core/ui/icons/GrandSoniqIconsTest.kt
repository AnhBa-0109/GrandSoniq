package ntu.ntth.grandsoniq.core.ui.icons

import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GrandSoniqIconsTest {

    @Test
    fun `all GrandSoniq icon sets build valid 24dp vectors with non-empty paths`() {
        val sets = GrandSoniqIcons.allSets()
        assertEquals(5, sets.size)

        val totalCount = sets.values.sumOf { it.size }
        assertTrue("Expected at least 100 custom icons, got $totalCount", totalCount >= 100)

        sets.forEach { (setName, icons) ->
            assertTrue("Icon set $setName must not be empty", icons.isNotEmpty())
            icons.forEach { (iconName, vector) ->
                assertEquals("$setName.$iconName defaultWidth", 24.dp, vector.defaultWidth)
                assertEquals("$setName.$iconName defaultHeight", 24.dp, vector.defaultHeight)
                assertEquals("$setName.$iconName viewportWidth", 24f, vector.viewportWidth)
                assertEquals("$setName.$iconName viewportHeight", 24f, vector.viewportHeight)
                assertTrue(
                    "$setName.$iconName must contain vector nodes",
                    countChildNodes(vector.root) > 0
                )
            }
        }
    }

    private fun countChildNodes(group: VectorGroup): Int = group.size
}
