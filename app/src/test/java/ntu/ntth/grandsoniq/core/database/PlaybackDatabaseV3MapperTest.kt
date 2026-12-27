package ntu.ntth.grandsoniq.core.database

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.core.database.dao.RecognitionHistoryDao
import ntu.ntth.grandsoniq.core.database.entity.PlayerPreferencesEntity
import ntu.ntth.grandsoniq.core.database.entity.RecognitionHistoryEntity
import ntu.ntth.grandsoniq.core.database.mapper.toDomain
import ntu.ntth.grandsoniq.core.database.mapper.toEntity
import ntu.ntth.grandsoniq.core.model.PlayerPreferences
import ntu.ntth.grandsoniq.core.model.RecognitionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackDatabaseV3MapperTest {

    private class FakeRecognitionHistoryDao : RecognitionHistoryDao {
        private val items = MutableStateFlow<List<RecognitionHistoryEntity>>(emptyList())
        private var nextId = 1L

        override fun observeRecent(uid: String, limit: Int): Flow<List<RecognitionHistoryEntity>> =
            items.map { list -> list.filter { it.userId == uid }.sortedByDescending { it.recognizedAt }.take(limit) }

        override suspend fun getRecent(uid: String, limit: Int): List<RecognitionHistoryEntity> =
            items.value.filter { it.userId == uid }.sortedByDescending { it.recognizedAt }.take(limit)

        override suspend fun insert(entity: RecognitionHistoryEntity): Long {
            val assignedId = if (entity.id == 0L) nextId++ else entity.id
            val stored = entity.copy(id = assignedId)
            items.value = items.value.filterNot { it.id == assignedId } + stored
            return assignedId
        }

        override suspend fun deleteById(uid: String, id: Long) {
            items.value = items.value.filterNot { it.id == id && it.userId == uid }
        }

        override suspend fun clearAll(uid: String) {
            items.value = items.value.filterNot { it.userId == uid }
        }
    }

    @Test
    fun `playerPreferences v3 fields map cleanly between domain and entity`() {
        val domain = PlayerPreferences(
            eqPreset = "Vocal",
            eqBandsJson = "[-250,100,500,450,150]",
            crossfadeSeconds = 6,
            sleepTimerEndMs = 1_800_000_000_000L,
            repeatMode = "all",
            isShuffle = true,
            autoplayEnabled = false,
            gaplessEnabled = false,
            replayGainEnabled = true,
            equalizerEnabled = true
        )

        val entity: PlayerPreferencesEntity = domain.toEntity()
        val roundTrip = entity.toDomain()

        assertEquals(domain, roundTrip)
        assertFalse(roundTrip.autoplayEnabled)
        assertFalse(roundTrip.gaplessEnabled)
        assertTrue(roundTrip.replayGainEnabled)
        assertTrue(roundTrip.equalizerEnabled)
    }

    @Test
    fun `recognitionRecord maps round-trip and fake DAO preserves ordering and delete`() = runBlocking {
        val dao = FakeRecognitionHistoryDao()
        val rec1 = RecognitionRecord(
            songId = "s1",
            title = "Bài Một",
            artistName = "Nghệ Sĩ 1",
            matchSource = "audd",
            confidence = 0.95f,
            recognizedAt = 1_000L
        )
        val rec2 = RecognitionRecord(
            songId = "s2",
            title = "Bài Hai",
            artistName = "Nghệ Sĩ 2",
            matchSource = "lyrics_match",
            confidence = 0.9f,
            recognizedAt = 2_000L
        )

        val id1 = dao.insert(rec1.toEntity().copy(userId = "A"))
        val id2 = dao.insert(rec2.toEntity().copy(userId = "A"))

        val recent = dao.observeRecent("A").first().map { it.toDomain() }
        assertEquals(listOf(id2, id1), recent.map { it.id })
        assertEquals("Bài Hai", recent.first().title)

        dao.deleteById("A", id2)
        assertEquals(listOf(id1), dao.getRecent("A").map { it.id })

        dao.clearAll("A")
        assertTrue(dao.getRecent("A").isEmpty())
    }
}
