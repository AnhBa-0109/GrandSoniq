package ntu.ntth.grandsoniq.core.database

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.core.database.dao.DownloadedSongDao
import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

internal class FakeDownloadedSongDao : DownloadedSongDao {
    private val rows = MutableStateFlow<List<DownloadedSongEntity>>(emptyList())

    override fun observeAll(): Flow<List<DownloadedSongEntity>> =
        rows.map { list -> list.sortedByDescending { it.downloadedAt } }

    override fun observeById(songId: String): Flow<DownloadedSongEntity?> =
        rows.map { list -> list.firstOrNull { it.songId == songId } }

    override fun observeDownloadedSongIds(): Flow<List<String>> =
        rows.map { list -> list.map { it.songId } }

    override fun observeTotalSizeBytes(): Flow<Long> =
        rows.map { list -> list.sumOf { it.fileSizeBytes } }

    override suspend fun getById(songId: String): DownloadedSongEntity? =
        rows.value.firstOrNull { it.songId == songId }

    override suspend fun getAll(): List<DownloadedSongEntity> = rows.value

    override suspend fun upsert(item: DownloadedSongEntity) {
        rows.value = rows.value.filterNot { it.songId == item.songId } + item
    }

    override suspend fun deleteById(songId: String) {
        rows.value = rows.value.filterNot { it.songId == songId }
    }

    override suspend fun deleteAll() {
        rows.value = emptyList()
    }
}

class DownloadedSongDaoContractTest {
    @Test
    fun `upsert delete and total size flow update consistently`() = runBlocking {
        val dao = FakeDownloadedSongDao()
        assertEquals(0L, dao.observeTotalSizeBytes().first())

        dao.upsert(
            DownloadedSongEntity("s1", "Bài 1", "Ca sĩ A", "/a.mp3", "", 1_000L, 100L)
        )
        dao.upsert(
            DownloadedSongEntity("s2", "Bài 2", "Ca sĩ B", "/b.mp3", "", 2_500L, 200L)
        )

        assertEquals(3_500L, dao.observeTotalSizeBytes().first())
        assertEquals(listOf("s2", "s1"), dao.observeAll().first().map { it.songId })

        dao.deleteById("s1")
        assertEquals(2_500L, dao.observeTotalSizeBytes().first())
        assertNull(dao.getById("s1"))
    }
}
