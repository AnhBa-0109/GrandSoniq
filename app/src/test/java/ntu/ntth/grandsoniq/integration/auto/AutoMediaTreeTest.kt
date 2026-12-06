package ntu.ntth.grandsoniq.integration.auto

import ntu.ntth.grandsoniq.core.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoMediaTreeTest {

    @Test
    fun `root and top level folders have valid browseable flags`() {
        val root = AutoMediaTree.rootMediaItem()
        assertEquals(AutoMediaTree.ROOT_ID, root.mediaId)
        assertTrue(root.mediaMetadata.isBrowsable == true)
        assertFalse(root.mediaMetadata.isPlayable == true)

        val categories = AutoMediaTree.topLevelCategories()
        assertEquals(5, categories.size)
        assertTrue(categories.all { it.mediaMetadata.isBrowsable == true && it.mediaMetadata.isPlayable == false })
    }

    @Test
    fun `playable song item sets playable metadata and voice search scores accent-insensitive`() {
        val s1 = Song(
            id = "s1",
            title = "Chiều Hôm Ấy",
            artistName = "JayKii",
            playCount = 1200L
        )
        val s2 = Song(
            id = "s2",
            title = "Có Chắc Yêu Là Đây",
            artistName = "Sơn Tùng M-TP",
            playCount = 5000L
        )

        val item = AutoMediaTree.toBrowseSongMediaItem(s1)
        assertEquals("s1", item.mediaId)
        assertTrue(item.mediaMetadata.isPlayable == true)
        assertFalse(item.mediaMetadata.isBrowsable == true)

        val byTitle = AutoMediaTree.scoreSongsForVoiceQuery("chieu hom ay", listOf(s1, s2))
        assertEquals("s1", byTitle.firstOrNull()?.id)

        val byArtist = AutoMediaTree.scoreSongsForVoiceQuery("Son Tung", listOf(s1, s2))
        assertEquals("s2", byArtist.firstOrNull()?.id)
    }

    @Test
    fun `pageList handles pagination and boundary ranges cleanly`() {
        val source = (1..10).toList()
        assertEquals(listOf(1, 2, 3), AutoMediaTree.pageList(source, page = 0, pageSize = 3))
        assertEquals(listOf(10), AutoMediaTree.pageList(source, page = 3, pageSize = 3))
        assertEquals(emptyList<Int>(), AutoMediaTree.pageList(source, page = 4, pageSize = 3))
        assertEquals(emptyList<Int>(), AutoMediaTree.pageList(source, page = -1, pageSize = 3))
    }
}
