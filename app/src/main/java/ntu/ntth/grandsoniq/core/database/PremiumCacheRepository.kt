package ntu.ntth.grandsoniq.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import ntu.ntth.grandsoniq.core.auth.PremiumCache
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PremiumCacheRepository internal constructor(
    private val dataStore: DataStore<Preferences>
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(context.userPrefsDataStore)

    suspend fun read(uid: String): PremiumCache? {
        if (uid.isBlank()) return null
        return dataStore.data.first().toPremiumCache(uid)
    }

    suspend fun saveVerified(uid: String, premiumUntil: Long?, now: Long) {
        if (uid.isBlank() || now <= 0L || (premiumUntil != null && premiumUntil < 0L)) return
        val keys = CacheKeys(uid)
        dataStore.edit { prefs ->
            val previousLastSeen = prefs[keys.lastSeenTime] ?: 0L
            prefs[keys.premiumUntil] = premiumUntil ?: 0L
            prefs[keys.lastVerifiedAt] = now
            prefs[keys.lastSeenTime] = maxOf(previousLastSeen, now)
        }
    }

    internal suspend fun saveVerifiedSnapshot(
        uid: String,
        premiumUntil: Long?,
        now: Long,
        isFromCache: Boolean,
        hasPendingWrites: Boolean
    ) {
        if (isFromCache || hasPendingWrites) return
        saveVerified(uid, premiumUntil, now)
    }

    suspend fun updateLastSeenTime(uid: String, now: Long): PremiumCache? {
        if (uid.isBlank()) return null
        val keys = CacheKeys(uid)
        var updated: PremiumCache? = null
        dataStore.edit { prefs ->
            val current = prefs.toPremiumCache(uid) ?: return@edit
            val newLastSeenTime = maxOf(current.lastSeenTime, now)
            prefs[keys.lastSeenTime] = newLastSeenTime
            updated = current.copy(lastSeenTime = newLastSeenTime)
        }
        return updated
    }

    private fun Preferences.toPremiumCache(uid: String): PremiumCache? {
        val keys = CacheKeys(uid)
        val premiumUntil = this[keys.premiumUntil] ?: return null
        val lastVerifiedAt = this[keys.lastVerifiedAt] ?: return null
        val lastSeenTime = this[keys.lastSeenTime] ?: return null
        if (premiumUntil < 0L || lastVerifiedAt <= 0L || lastSeenTime <= 0L) return null
        return PremiumCache(uid, premiumUntil, lastVerifiedAt, lastSeenTime)
    }

    private data class CacheKeys(
        val premiumUntil: Preferences.Key<Long>,
        val lastVerifiedAt: Preferences.Key<Long>,
        val lastSeenTime: Preferences.Key<Long>
    ) {
        constructor(uid: String) : this(
            longPreferencesKey("premium_${uid}_until"),
            longPreferencesKey("premium_${uid}_verified"),
            longPreferencesKey("premium_${uid}_seen")
        )
    }
}
