package ntu.ntth.grandsoniq.feature.settings.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.database.NotificationPreferences
import ntu.ntth.grandsoniq.core.database.UserPreferences
import ntu.ntth.grandsoniq.core.database.dao.PlaybackCacheDao
import ntu.ntth.grandsoniq.core.database.dao.PlayerPreferencesDao
import ntu.ntth.grandsoniq.core.database.mapper.toDomain
import ntu.ntth.grandsoniq.core.database.mapper.toEntity
import ntu.ntth.grandsoniq.core.model.PlayerPreferences
import javax.inject.Inject
import javax.inject.Singleton

interface SettingsRepository {
    val audioQuality: Flow<AudioQuality>
    val downloadAudioQuality: Flow<AudioQuality>
    val wifiOnlyDownload: Flow<Boolean>
    val dataSaver: Flow<Boolean>
    val darkModeEnabled: Flow<Boolean>
    val privateListeningEnabled: Flow<Boolean>
    val hideFriendsWidgetOnLockScreen: Flow<Boolean>
    val notificationPreferences: Flow<NotificationPreferences>

    fun observePlayerPreferences(): Flow<PlayerPreferences>
    fun observeHasPlaybackCache(): Flow<Boolean>
    suspend fun setAudioQuality(quality: AudioQuality)
    suspend fun setDownloadAudioQuality(quality: AudioQuality)
    suspend fun setWifiOnlyDownload(enabled: Boolean)
    suspend fun setDataSaver(enabled: Boolean)
    suspend fun setDarkMode(enabled: Boolean)
    suspend fun setPrivateListening(enabled: Boolean)
    suspend fun setHideFriendsWidgetOnLockScreen(enabled: Boolean)
    suspend fun updateNotificationPreferences(
        accountSecurityEnabled: Boolean? = null,
        newReleasesEnabled: Boolean? = null,
        premiumUpdatesEnabled: Boolean? = null,
        systemAnnouncementsEnabled: Boolean? = null
    )
    suspend fun savePlayerPreferences(preferences: PlayerPreferences)
    suspend fun updatePlayerPreferences(transform: (PlayerPreferences) -> PlayerPreferences)
    suspend fun updatePlaybackModes(repeatMode: String, isShuffle: Boolean)
    suspend fun clearPlaybackCache()
}

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val userPreferences: UserPreferences,
    private val playerPreferencesDao: PlayerPreferencesDao,
    private val playbackCacheDao: PlaybackCacheDao
) : SettingsRepository {

    override val audioQuality: Flow<AudioQuality> =
        userPreferences.audioQualityKey.map { AudioQuality.fromKey(it) }

    override val downloadAudioQuality: Flow<AudioQuality> =
        userPreferences.downloadAudioQualityKey.map { AudioQuality.fromKey(it) }

    override val wifiOnlyDownload: Flow<Boolean> = userPreferences.wifiOnlyDownload
    override val dataSaver: Flow<Boolean> = userPreferences.dataSaver
    override val darkModeEnabled: Flow<Boolean> = userPreferences.darkModeEnabled
    override val privateListeningEnabled: Flow<Boolean> = userPreferences.privateListeningEnabled
    override val hideFriendsWidgetOnLockScreen: Flow<Boolean> = userPreferences.hideFriendsWidgetOnLockScreen
    override val notificationPreferences: Flow<NotificationPreferences> = userPreferences.notificationPreferences

    override fun observePlayerPreferences(): Flow<PlayerPreferences> =
        playerPreferencesDao.observePreferences().map { it?.toDomain() ?: PlayerPreferences() }

    override fun observeHasPlaybackCache(): Flow<Boolean> =
        playbackCacheDao.observeCache().map { cache -> cache != null && cache.lastSongId.isNotBlank() }

    override suspend fun setAudioQuality(quality: AudioQuality) {
        userPreferences.updatePlaybackSettings(audioQuality = quality.key)
    }

    override suspend fun setDownloadAudioQuality(quality: AudioQuality) {
        userPreferences.updatePlaybackSettings(downloadAudioQuality = quality.key)
    }

    override suspend fun setWifiOnlyDownload(enabled: Boolean) {
        userPreferences.updatePlaybackSettings(wifiOnlyDownload = enabled)
    }

    override suspend fun setDataSaver(enabled: Boolean) {
        userPreferences.updatePlaybackSettings(dataSaver = enabled)
    }

    override suspend fun setDarkMode(enabled: Boolean) {
        userPreferences.updatePlaybackSettings(darkMode = enabled)
    }

    override suspend fun setPrivateListening(enabled: Boolean) {
        userPreferences.updatePlaybackSettings(privateListening = enabled)
    }

    override suspend fun setHideFriendsWidgetOnLockScreen(enabled: Boolean) {
        userPreferences.updatePlaybackSettings(hideFriendsWidgetOnLockScreen = enabled)
    }

    override suspend fun updateNotificationPreferences(
        accountSecurityEnabled: Boolean?,
        newReleasesEnabled: Boolean?,
        premiumUpdatesEnabled: Boolean?,
        systemAnnouncementsEnabled: Boolean?
    ) {
        userPreferences.updateNotificationSettings(
            accountSecurityEnabled = accountSecurityEnabled,
            newReleasesEnabled = newReleasesEnabled,
            premiumUpdatesEnabled = premiumUpdatesEnabled,
            systemAnnouncementsEnabled = systemAnnouncementsEnabled
        )
    }

    override suspend fun savePlayerPreferences(preferences: PlayerPreferences) {
        withContext(Dispatchers.IO) {
            playerPreferencesDao.savePreferences(preferences.toEntity())
        }
    }

    override suspend fun updatePlayerPreferences(transform: (PlayerPreferences) -> PlayerPreferences) {
        withContext(Dispatchers.IO) {
            val current = playerPreferencesDao.getPreferences()?.toDomain() ?: PlayerPreferences()
            playerPreferencesDao.savePreferences(transform(current).toEntity())
        }
    }

    override suspend fun updatePlaybackModes(repeatMode: String, isShuffle: Boolean) {
        updatePlayerPreferences { current ->
            current.copy(repeatMode = repeatMode, isShuffle = isShuffle)
        }
    }

    override suspend fun clearPlaybackCache() {
        withContext(Dispatchers.IO) {
            playbackCacheDao.clear()
        }
    }
}
