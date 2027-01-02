package ntu.ntth.grandsoniq.feature.settings.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.CancellationException
import ntu.ntth.grandsoniq.feature.social.data.ListeningPresence
import ntu.ntth.grandsoniq.core.model.ProfilePrivacy
import ntu.ntth.grandsoniq.core.model.ProfilePrivacySection
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.database.NotificationPreferences
import ntu.ntth.grandsoniq.core.database.UserPreferences
import ntu.ntth.grandsoniq.core.database.dao.PlaybackCacheDao
import ntu.ntth.grandsoniq.core.database.dao.PlayerPreferencesDao
import ntu.ntth.grandsoniq.core.database.mapper.toDomain
import ntu.ntth.grandsoniq.core.database.mapper.toEntity
import ntu.ntth.grandsoniq.core.locale.AppLanguage
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.PlayerPreferences
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.Collections
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.UserSettingsFields
import ntu.ntth.grandsoniq.core.network.toUserSettingsSafe
import javax.inject.Inject
import javax.inject.Singleton

data class ProfilePrivacySnapshot(val privacy: ProfilePrivacy?, val confirmed: Boolean)

interface SettingsRepository {
    fun observeProfileVisibility(uid: String): Flow<ProfilePrivacy>
    fun observeOwnPrivacy(uid: String): Flow<ProfilePrivacySnapshot>
    suspend fun loadPrivacy(uid: String): ProfilePrivacy
    suspend fun setPrivacy(uid: String, field: ProfilePrivacySection, value: Boolean)

    val language: StateFlow<AppLanguage>
    val audioQuality: Flow<AudioQuality>
    val downloadAudioQuality: Flow<AudioQuality>
    val wifiOnlyDownload: Flow<Boolean>
    val dataSaver: Flow<Boolean>
    val darkModeEnabled: Flow<Boolean>
    val privateListeningEnabled: Flow<Boolean>
    val hideFriendsWidgetOnLockScreen: Flow<Boolean>
    val notificationPreferences: Flow<NotificationPreferences>

    suspend fun initializeLanguage(): AppLanguage
    suspend fun setLanguage(language: AppLanguage)
    suspend fun syncLanguageForSignedInUser(uid: String)
    fun stopRemoteLanguageSync()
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
    suspend fun syncNotificationsOnDeviceRegistration(uid: String, preferences: NotificationPreferences)
    suspend fun savePlayerPreferences(preferences: PlayerPreferences)
    suspend fun updatePlayerPreferences(transform: (PlayerPreferences) -> PlayerPreferences)
    suspend fun updatePlaybackModes(repeatMode: String, isShuffle: Boolean)
    suspend fun clearPlaybackCache()
}

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val userPreferences: UserPreferences,
    private val playerPreferencesDao: PlayerPreferencesDao,
    private val playbackCacheDao: PlaybackCacheDao,
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val appLocaleManager: AppLocaleManager,
    private val networkMonitor: NetworkMonitor,
    private val widgets: ntu.ntth.grandsoniq.integration.widget.WidgetPlaybackCache,
    private val sessions: ntu.ntth.grandsoniq.core.auth.AccountSessions
) : SettingsRepository {

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cloudSyncMutex = Mutex()
    private var remoteSettingsListener: ListenerRegistration? = null
    private var syncedUid: String? = null

    override val language: StateFlow<AppLanguage> = appLocaleManager.currentLanguage

    override fun observeOwnPrivacy(uid: String): Flow<ProfilePrivacySnapshot> = callbackFlow {
        var lastChecked: ProfilePrivacy? = null
        val listener = firestore.collection(Collections.USER_SETTINGS).document(uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    close(error)
                } else if (snapshot != null && !snapshot.metadata.hasPendingWrites()) {
                    val confirmed = !snapshot.metadata.isFromCache
                    val privacy = if (confirmed || snapshot.exists()) ProfilePrivacy.from(snapshot.data) else null
                    trySend(ProfilePrivacySnapshot(privacy, confirmed))
                    // Repair older clients' settings only after an authoritative snapshot.
                    if (confirmed && privacy != null && privacy != lastChecked) {
                        lastChecked = privacy
                        if (privacy != ProfilePrivacy() || snapshot.contains("show_playlists")) {
                            launch {
                                try {
                                    syncExistingVisibility(uid, privacy)
                                } catch (_: com.google.firebase.firestore.FirebaseFirestoreException) {
                                    lastChecked = null // Do not block the owner's settings if offline.
                                }
                            }
                        }
                    }
                }
            }
        awaitClose { listener.remove() }
    }

    private suspend fun syncExistingVisibility(uid: String, expected: ProfilePrivacy) {
        if (firebaseAuth.currentUser?.uid != uid) return
        val visible = firestore.collection(Collections.PROFILE_VISIBILITY).document(uid)
        // Rules verify against the current private settings, so a stale repair cannot overwrite a newer choice.
        if (visible.get(Source.SERVER).await().data != expected.publicFlags() && firebaseAuth.currentUser?.uid == uid) {
            visible.set(expected.publicFlags()).await()
        }
    }

    override fun observeProfileVisibility(uid: String): Flow<ProfilePrivacy> = callbackFlow {
        val listener = firestore.collection(Collections.PROFILE_VISIBILITY).document(uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    close(error)
                } else if (snapshot != null && !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()) {
                    trySend(ProfilePrivacy.from(snapshot.data))
                }
            }
        awaitClose { listener.remove() }
    }

    override suspend fun loadPrivacy(uid: String): ProfilePrivacy = withTimeout(10_000) {
        val collection = if (firebaseAuth.currentUser?.uid == uid) Collections.USER_SETTINGS
            else Collections.PROFILE_VISIBILITY
        val snapshot = firestore.collection(collection).document(uid).get(Source.SERVER).await()
        check(!snapshot.metadata.hasPendingWrites())
        ProfilePrivacy.from(snapshot.data)
    }

    override suspend fun setPrivacy(uid: String, field: ProfilePrivacySection, value: Boolean) {
        check(firebaseAuth.currentUser?.uid == uid && networkMonitor.currentStatus().isOnline)
        val document = firestore.collection(Collections.USER_SETTINGS).document(uid)
        // A transaction keeps this write out of Firestore's persistent offline write queue.
        val deadline = System.nanoTime() + 10_000_000_000L
        withTimeout(10_000) {
            firestore.runTransaction { transaction ->
                check(firebaseAuth.currentUser?.uid == uid && networkMonitor.currentStatus().isOnline && System.nanoTime() < deadline)
                // Bind the merge to the document version so an older, timed-out write can't overtake a newer one.
                val flags = ProfilePrivacy.from(transaction.get(document).data).with(field, value).publicFlags()
                check(firebaseAuth.currentUser?.uid == uid && System.nanoTime() < deadline)
                transaction.set(
                    document,
                    mapOf(field.field to value, UserSettingsFields.UPDATED_AT to FieldValue.serverTimestamp()),
                    SetOptions.merge()
                )
                transaction.set(firestore.collection(Collections.PROFILE_VISIBILITY).document(uid), flags)
                Unit
            }.await()
        }
    }

    override suspend fun initializeLanguage(): AppLanguage =
        appLocaleManager.initializeFromStorage()

    override suspend fun setLanguage(language: AppLanguage) {
        appLocaleManager.setLanguage(language)
        val uid = firebaseAuth.currentUser?.uid?.trim().orEmpty()
        if (uid.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    cloudSyncMutex.withLock {
                        firestore.collection(Collections.USER_SETTINGS)
                            .document(uid)
                            .set(
                                mapOf(
                                    UserSettingsFields.USER_ID to uid,
                                    UserSettingsFields.LANGUAGE_CODE to language.code,
                                    UserSettingsFields.UPDATED_AT to FieldValue.serverTimestamp()
                                ),
                                SetOptions.merge()
                            )
                            .await()
                    }
                }
            }
        }
    }

    override suspend fun syncLanguageForSignedInUser(uid: String) {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) {
            stopRemoteLanguageSync()
            return
        }
        if (syncedUid == cleanUid && remoteSettingsListener != null) {
            return
        }
        appLocaleManager.initializeFromStorage()
        withContext(Dispatchers.IO) {
            remoteSettingsListener?.remove()
            syncedUid = cleanUid
            val docRef = firestore.collection(Collections.USER_SETTINGS).document(cleanUid)
            var initialSyncDone = false
            var migratedPrivateListening = false
            var lastPrivateListening: Boolean? = null

            remoteSettingsListener = docRef.addSnapshotListener { snap, _ ->
                if (snap == null || snap.metadata.hasPendingWrites()) {
                    return@addSnapshotListener
                }
                if (!snap.metadata.isFromCache) {
                    val remotePrivate = snap.getBoolean(UserSettingsFields.IS_PRIVATE_LISTENING)
                    if (remotePrivate == null && !migratedPrivateListening) {
                        migratedPrivateListening = true
                        repoScope.launch {
                            try {
                                migratePrivateListening(cleanUid)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                android.util.Log.w("SettingsRepository", "Private listening migration failed", error)
                            }
                        }
                    } else if (remotePrivate != null && lastPrivateListening != remotePrivate) {
                        lastPrivateListening = remotePrivate
                        repoScope.launch {
                            if (syncedUid == cleanUid) {
                                userPreferences.updatePlaybackSettings(privateListening = remotePrivate)
                                syncPresencePrivacy(cleanUid, remotePrivate, snap.getTimestamp(UserSettingsFields.UPDATED_AT))
                            }
                        }
                    }
                }
                if (!initialSyncDone) {
                    if (!snap.exists() && snap.metadata.isFromCache && networkMonitor.currentStatus().isOnline) {
                        return@addSnapshotListener
                    }
                    initialSyncDone = true
                    repoScope.launch {
                        cloudSyncMutex.withLock {
                            val remoteCode = snap.getString(UserSettingsFields.LANGUAGE_CODE)
                                ?: snap.getString("languageCode")
                            val remoteLanguage = AppLanguage.fromCodeOrNull(remoteCode)
                            if (remoteLanguage != null && remoteLanguage != appLocaleManager.currentLanguageValue()) {
                                appLocaleManager.setLanguage(remoteLanguage)
                            }
                            val hasCloudAudioOrNotif = snap.exists() && (
                                snap.contains(UserSettingsFields.AUDIO_QUALITY) ||
                                    snap.contains(UserSettingsFields.WIFI_ONLY_DOWNLOAD) ||
                                    snap.contains(UserSettingsFields.DATA_SAVER) ||
                                    snap.contains(UserSettingsFields.NOTIF_NEW_RELEASES)
                                )
                            if (hasCloudAudioOrNotif) {
                                snap.toUserSettingsSafe()?.let { cloud ->
                                    userPreferences.applyCloudUserSettings(
                                        audioQuality = AudioQuality.fromKey(cloud.audioQuality).key,
                                        wifiOnlyDownload = cloud.wifiOnlyDownload,
                                        dataSaver = cloud.dataSaver,
                                        notifAccountSecurity = cloud.notifAccountSecurity,
                                        notifNewReleases = cloud.notifNewReleases,
                                        notifPremiumUpdates = cloud.notifPremiumUpdates,
                                        notifSystemAnnouncements = cloud.notifSystemAnnouncements
                                    )
                                }
                            } else {
                                runCatching {
                                    docRef.set(buildCurrentCloudPayload(cleanUid), SetOptions.merge()).await()
                                }
                            }
                            if (remoteLanguage == null && snap.exists() && hasCloudAudioOrNotif) {
                                val localLanguage = appLocaleManager.currentLanguageValue()
                                runCatching {
                                    docRef.set(
                                        mapOf(
                                            UserSettingsFields.USER_ID to cleanUid,
                                            UserSettingsFields.LANGUAGE_CODE to localLanguage.code,
                                            UserSettingsFields.UPDATED_AT to FieldValue.serverTimestamp()
                                        ),
                                        SetOptions.merge()
                                    ).await()
                                }
                            }
                        }
                    }
                    return@addSnapshotListener
                }

                if (!snap.exists()) return@addSnapshotListener
                val code = snap.getString(UserSettingsFields.LANGUAGE_CODE) ?: snap.getString("languageCode")
                val latestRemote = AppLanguage.fromCodeOrNull(code)
                if (latestRemote != null && latestRemote != appLocaleManager.currentLanguageValue()) {
                    appLocaleManager.applyInMemory(latestRemote)
                    repoScope.launch {
                        userPreferences.setLanguageCode(latestRemote.code)
                    }
                }
                snap.toUserSettingsSafe()?.let { cloud ->
                    repoScope.launch {
                        userPreferences.applyCloudUserSettings(
                            audioQuality = AudioQuality.fromKey(cloud.audioQuality).key,
                            wifiOnlyDownload = cloud.wifiOnlyDownload,
                            dataSaver = cloud.dataSaver,
                            notifAccountSecurity = cloud.notifAccountSecurity,
                            notifNewReleases = cloud.notifNewReleases,
                            notifPremiumUpdates = cloud.notifPremiumUpdates,
                            notifSystemAnnouncements = cloud.notifSystemAnnouncements
                        )
                    }
                }
            }
        }
    }

    override fun stopRemoteLanguageSync() {
        remoteSettingsListener?.remove()
        remoteSettingsListener = null
        syncedUid = null
    }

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

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun observeHasPlaybackCache(): Flow<Boolean> =
        sessions.changes.flatMapLatest { session ->
            val uid = session.uid ?: return@flatMapLatest kotlinx.coroutines.flow.flowOf(false)
            kotlinx.coroutines.flow.combine(playbackCacheDao.observeCache(uid), widgets.snapshots()) { row, state ->
                sessions.active(session) && (!row?.lastSongId.isNullOrBlank() || state.song != null || state.queue.isNotEmpty())
            }
        }

    override suspend fun setAudioQuality(quality: AudioQuality) {
        userPreferences.updatePlaybackSettings(audioQuality = quality.key)
        pushLocalCloudSettings()
    }

    override suspend fun setDownloadAudioQuality(quality: AudioQuality) {
        userPreferences.updatePlaybackSettings(downloadAudioQuality = quality.key)
    }

    override suspend fun setWifiOnlyDownload(enabled: Boolean) {
        userPreferences.updatePlaybackSettings(wifiOnlyDownload = enabled)
        pushLocalCloudSettings()
    }

    override suspend fun setDataSaver(enabled: Boolean) {
        userPreferences.updatePlaybackSettings(dataSaver = enabled)
        pushLocalCloudSettings()
    }

    override suspend fun setDarkMode(enabled: Boolean) {
        userPreferences.updatePlaybackSettings(darkMode = enabled)
    }

    override suspend fun setPrivateListening(enabled: Boolean) {
        val uid = firebaseAuth.currentUser?.uid
        userPreferences.updatePlaybackSettings(privateListening = enabled)
        if (uid == null) return
        if (enabled) ListeningPresence.publish(uid, null)
        firestore.collection(Collections.USER_SETTINGS).document(uid).set(
            mapOf(
                UserSettingsFields.USER_ID to uid,
                UserSettingsFields.IS_PRIVATE_LISTENING to enabled,
                UserSettingsFields.UPDATED_AT to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).await()
    }

    private suspend fun migratePrivateListening(uid: String) {
        val settings = firestore.collection(Collections.USER_SETTINGS).document(uid)
        val user = firestore.collection(Collections.USERS).document(uid)
        firestore.runTransaction { transaction ->
            if (!transaction.get(settings).contains(UserSettingsFields.IS_PRIVATE_LISTENING)) {
                val profile = transaction.get(user)
                val previous = profile.getBoolean("is_private_listening")
                    ?: profile.getBoolean("isPrivateListening")
                    ?: false
                transaction.set(
                    settings,
                    mapOf(
                        UserSettingsFields.USER_ID to uid,
                        UserSettingsFields.IS_PRIVATE_LISTENING to previous,
                        UserSettingsFields.UPDATED_AT to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
            }
        }.await()
    }

    private suspend fun syncPresencePrivacy(uid: String, enabled: Boolean, changedAt: com.google.firebase.Timestamp?) {
        try {
            ListeningPresence.syncPrivacy(uid, enabled, changedAt?.toDate()?.time ?: 0L)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            android.util.Log.w("SettingsRepository", "Listening presence privacy sync failed", error)
        }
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
        pushLocalCloudSettings()
    }

    override suspend fun syncNotificationsOnDeviceRegistration(uid: String, preferences: NotificationPreferences) {
        firestore.collection(Collections.USER_SETTINGS)
            .document(uid)
            .set(
                mapOf(
                    UserSettingsFields.USER_ID to uid,
                    UserSettingsFields.NOTIF_ACCOUNT_SECURITY to preferences.accountSecurityEnabled,
                    UserSettingsFields.NOTIF_NEW_RELEASES to preferences.newReleasesEnabled,
                    UserSettingsFields.NOTIF_PREMIUM_UPDATES to preferences.premiumUpdatesEnabled,
                    UserSettingsFields.NOTIF_SYSTEM_ANNOUNCEMENTS to preferences.systemAnnouncementsEnabled,
                    UserSettingsFields.UPDATED_AT to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
            .await()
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
        val uid = firebaseAuth.currentUser?.uid ?: return
        withContext(Dispatchers.IO) {
            playbackCacheDao.clear(uid)
            widgets.clearPlayback(uid)
        }
    }

    private suspend fun pushLocalCloudSettings() {
        val uid = firebaseAuth.currentUser?.uid?.trim().orEmpty()
        if (uid.isBlank()) return
        withContext(Dispatchers.IO) {
            runCatching {
                cloudSyncMutex.withLock {
                    firestore.collection(Collections.USER_SETTINGS)
                        .document(uid)
                        .set(buildCurrentCloudPayload(uid), SetOptions.merge())
                        .await()
                }
            }
        }
    }

    private suspend fun buildCurrentCloudPayload(uid: String): Map<String, Any> {
        val quality = AudioQuality.fromKey(userPreferences.audioQualityKey.first())
        val wifiOnly = userPreferences.wifiOnlyDownload.first()
        val dataSaver = userPreferences.dataSaver.first()
        val notifications = userPreferences.notificationPreferences.first()
        return buildUserSettingsCloudMap(
            uid = uid,
            language = appLocaleManager.currentLanguageValue(),
            audioQuality = quality,
            wifiOnlyDownload = wifiOnly,
            dataSaver = dataSaver,
            notifications = notifications,
            updatedAtValue = FieldValue.serverTimestamp()
        )
    }
}

internal fun buildUserSettingsCloudMap(
    uid: String,
    language: AppLanguage,
    audioQuality: AudioQuality,
    wifiOnlyDownload: Boolean,
    dataSaver: Boolean,
    notifications: NotificationPreferences,
    updatedAtValue: Any
): Map<String, Any> = mapOf(
    UserSettingsFields.USER_ID to uid,
    UserSettingsFields.LANGUAGE_CODE to language.code,
    UserSettingsFields.AUDIO_QUALITY to audioQuality.key,
    UserSettingsFields.WIFI_ONLY_DOWNLOAD to wifiOnlyDownload,
    UserSettingsFields.DATA_SAVER to dataSaver,
    UserSettingsFields.NOTIF_ACCOUNT_SECURITY to notifications.accountSecurityEnabled,
    UserSettingsFields.NOTIF_NEW_RELEASES to notifications.newReleasesEnabled,
    UserSettingsFields.NOTIF_PREMIUM_UPDATES to notifications.premiumUpdatesEnabled,
    UserSettingsFields.NOTIF_SYSTEM_ANNOUNCEMENTS to notifications.systemAnnouncementsEnabled,
    UserSettingsFields.UPDATED_AT to updatedAtValue
)
