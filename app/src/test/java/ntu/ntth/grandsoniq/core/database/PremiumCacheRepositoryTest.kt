package ntu.ntth.grandsoniq.core.database

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ntu.ntth.grandsoniq.core.auth.PremiumCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class PremiumCacheRepositoryTest {
    private lateinit var repository: PremiumCacheRepository

    @Before
    fun setUp() {
        repository = PremiumCacheRepository(InMemoryPreferencesDataStore())
    }

    @Test
    fun `save verified stores expiry and both local timestamps`() = runBlocking {
        repository.saveVerified("user-a", 20_000L, 10_000L)
        assertEquals(PremiumCache("user-a", 20_000L, 10_000L, 10_000L), repository.read("user-a"))
    }

    @Test
    fun `free account stores zero expiry as verified cache sentinel`() = runBlocking {
        repository.saveVerified("user-a", null, 10_000L)
        assertEquals(PremiumCache("user-a", 0L, 10_000L, 10_000L), repository.read("user-a"))
    }

    @Test
    fun `cache snapshot does not refresh verification time`() = runBlocking {
        repository.saveVerified("user-a", 20_000L, 10_000L)
        repository.saveVerifiedSnapshot("user-a", 30_000L, 11_000L, isFromCache = true, hasPendingWrites = false)

        assertEquals(PremiumCache("user-a", 20_000L, 10_000L, 10_000L), repository.read("user-a"))
    }

    @Test
    fun `server snapshot saves expiry and both local timestamps`() = runBlocking {
        repository.saveVerifiedSnapshot("user-a", 20_000L, 10_000L, isFromCache = false, hasPendingWrites = false)

        assertEquals(PremiumCache("user-a", 20_000L, 10_000L, 10_000L), repository.read("user-a"))
    }

    @Test
    fun `pending snapshot does not overwrite verified cache`() = runBlocking {
        repository.saveVerified("user-a", 20_000L, 10_000L)
        repository.saveVerifiedSnapshot("user-a", 30_000L, 11_000L, isFromCache = false, hasPendingWrites = true)

        assertEquals(PremiumCache("user-a", 20_000L, 10_000L, 10_000L), repository.read("user-a"))
    }

    @Test
    fun `last seen update never moves time backward`() = runBlocking {
        repository.saveVerified("user-a", 20_000L, 10_000L)
        assertEquals(10_000L, repository.updateLastSeenTime("user-a", 9_000L)?.lastSeenTime)
        assertEquals(12_000L, repository.updateLastSeenTime("user-a", 12_000L)?.lastSeenTime)
    }

    @Test
    fun `last seen is not created without an existing cache`() = runBlocking {
        assertNull(repository.updateLastSeenTime("user-a", 10_000L))
        assertNull(repository.read("user-a"))
    }

    @Test
    fun `failed online lookup leaves previous cache unchanged`() = runBlocking {
        repository.saveVerified("user-a", 20_000L, 10_000L)
        val oldCache = repository.read("user-a")
        val failedLookup: suspend () -> Long? = { throw IOException("Firestore unavailable") }
        val lookup = runCatching { failedLookup() }
        lookup.onSuccess { repository.saveVerified("user-a", it, 11_000L) }

        assertTrue(lookup.isFailure)
        assertEquals(oldCache, repository.read("user-a"))
    }

    @Test
    fun `cache keys are isolated by account uid`() = runBlocking {
        repository.saveVerified("user-a", 20_000L, 10_000L)
        assertNull(repository.read("user-b"))

        repository.saveVerified("user-b", 30_000L, 12_000L)
        assertEquals(PremiumCache("user-a", 20_000L, 10_000L, 10_000L), repository.read("user-a"))
        assertEquals(PremiumCache("user-b", 30_000L, 12_000L, 12_000L), repository.read("user-b"))
    }

    @Test
    fun `saving after account switch keeps previous uid cache`() = runBlocking {
        repository.saveVerified("user-a", 20_000L, 10_000L)
        repository.saveVerifiedSnapshot("user-b", 30_000L, 12_000L, isFromCache = false, hasPendingWrites = false)

        assertEquals(PremiumCache("user-a", 20_000L, 10_000L, 10_000L), repository.read("user-a"))
        assertEquals(PremiumCache("user-b", 30_000L, 12_000L, 12_000L), repository.read("user-b"))
    }

    @Test
    fun `invalid inputs do not overwrite cache`() = runBlocking {
        repository.saveVerified("user-a", 20_000L, 10_000L)
        val oldCache = repository.read("user-a")
        repository.saveVerified("user-a", -1L, 11_000L)
        repository.saveVerified("user-a", 30_000L, 0L)
        repository.saveVerified("", 30_000L, 11_000L)
        assertEquals(oldCache, repository.read("user-a"))
        assertTrue(repository.read("") == null)
    }
}

private class InMemoryPreferencesDataStore : DataStore<Preferences> {
    private val mutex = Mutex()
    private val preferences = MutableStateFlow(emptyPreferences())

    override val data: Flow<Preferences> = preferences

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        mutex.withLock {
            transform(preferences.value.toMutablePreferences()).toPreferences().also { preferences.value = it }
        }
}
