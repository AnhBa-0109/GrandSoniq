package ntu.ntth.grandsoniq.feature.discover.data

import org.junit.Assert.*
import org.junit.Test

class SearchHistoryTest {
    @Test fun recentSearchesAreTrimmedDistinctAndLimited() {
        val list = (1..12).fold(emptyList<String>()) { previous, i -> SearchHistory.add(previous, "Song $i") }
        assertEquals(10, list.size)
        assertEquals("Song 3", list.last())
        val next = SearchHistory.add(list, "  SONG 3 ")
        assertEquals("SONG 3", next.first())
        assertEquals(10, next.size)
        assertFalse("Song 3" in next)
        assertEquals("a|||b", SearchHistory.add(next, "a|||b").first())
    }
}
