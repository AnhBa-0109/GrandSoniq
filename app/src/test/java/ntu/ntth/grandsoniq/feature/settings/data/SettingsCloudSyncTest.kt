package ntu.ntth.grandsoniq.feature.settings.data

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import android.content.Context
import android.content.SharedPreferences
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.database.NotificationPreferences
import ntu.ntth.grandsoniq.core.database.UserPreferences
import ntu.ntth.grandsoniq.core.database.dao.PlaybackCacheDao
import ntu.ntth.grandsoniq.core.database.dao.PlayerPreferencesDao
import ntu.ntth.grandsoniq.core.locale.AppLanguage
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.core.notifications.FcmTokenManager
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.player.service.AudioEngineHost
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import ntu.ntth.grandsoniq.feature.settings.viewmodel.SettingsViewModel
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.UserSettingsFields
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyMap
import org.mockito.ArgumentMatchers.anyString
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.RETURNS_SELF
import org.mockito.Mockito.doAnswer
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsCloudSyncTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `buildUserSettingsCloudMap produces exact 10 snake_case fields including language_code for table 03`() {
        val payload = buildUserSettingsCloudMap(
            uid = "user_01",
            language = AppLanguage.EN,
            audioQuality = AudioQuality.LOSSLESS,
            wifiOnlyDownload = false,
            dataSaver = true,
            notifications = NotificationPreferences(
                accountSecurityEnabled = true,
                newReleasesEnabled = false,
                premiumUpdatesEnabled = true,
                systemAnnouncementsEnabled = false
            ),
            updatedAtValue = 1_700_000_000_000L
        )

        assertEquals(10, payload.size)
        assertEquals("user_01", payload[UserSettingsFields.USER_ID])
        assertEquals("en", payload[UserSettingsFields.LANGUAGE_CODE])
        assertEquals("lossless", payload[UserSettingsFields.AUDIO_QUALITY])
        assertEquals(false, payload[UserSettingsFields.WIFI_ONLY_DOWNLOAD])
        assertEquals(true, payload[UserSettingsFields.DATA_SAVER])
        assertEquals(true, payload[UserSettingsFields.NOTIF_ACCOUNT_SECURITY])
        assertEquals(false, payload[UserSettingsFields.NOTIF_NEW_RELEASES])
        assertEquals(true, payload[UserSettingsFields.NOTIF_PREMIUM_UPDATES])
        assertEquals(false, payload[UserSettingsFields.NOTIF_SYSTEM_ANNOUNCEMENTS])
        assertEquals(1_700_000_000_000L, payload[UserSettingsFields.UPDATED_AT])

        // Local-only device settings must stay out of Firestore table 03.
        assertFalse(payload.containsKey("dark_mode"))
        assertFalse(payload.containsKey("download_audio_quality"))
        assertFalse(payload.containsKey("private_listening"))
        assertFalse(payload.containsKey("hide_friends_widget_on_lock_screen"))
    }

    @Test
    fun `one new releases toggle writes user settings once and keeps the other flags`() = runTest(testDispatcher) {
        val initial = NotificationPreferences(
            accountSecurityEnabled = false,
            newReleasesEnabled = true,
            premiumUpdatesEnabled = true,
            systemAnnouncementsEnabled = false
        )
        val notifications = MutableStateFlow(initial)
        val preferences = mock(UserPreferences::class.java)
        `when`(preferences.audioQualityKey).thenReturn(flowOf("high"))
        `when`(preferences.downloadAudioQualityKey).thenReturn(flowOf("high"))
        `when`(preferences.wifiOnlyDownload).thenReturn(flowOf(true))
        `when`(preferences.dataSaver).thenReturn(flowOf(false))
        `when`(preferences.notificationPreferences).thenReturn(notifications)
        doAnswer {
            notifications.value = notifications.value.copy(newReleasesEnabled = false)
            Unit
        }.`when`(preferences).updateNotificationSettings(newReleasesEnabled = false)
        val locale = mock(AppLocaleManager::class.java)
        `when`(locale.currentLanguage).thenReturn(MutableStateFlow(AppLanguage.VI))
        `when`(locale.currentLanguageValue()).thenReturn(AppLanguage.VI)
        `when`(locale.getString(anyInt())).thenReturn("Notifications")
        `when`(locale.getString(anyInt(), anyString())).thenReturn("Saved")
        val firestore = mock(FirebaseFirestore::class.java)
        val settingsDoc = stubDocument(firestore, "user_settings", "user_01")
        val playerPreferences = mock(PlayerPreferencesDao::class.java)
        `when`(playerPreferences.observePreferences()).thenReturn(flowOf(null))
        val repository = SettingsRepositoryImpl(
            preferences, playerPreferences, mock(PlaybackCacheDao::class.java),
            signedInAuth(), firestore, locale, mock(NetworkMonitor::class.java),
            mock(ntu.ntth.grandsoniq.integration.widget.WidgetPlaybackCache::class.java),
            mock(ntu.ntth.grandsoniq.core.auth.AccountSessions::class.java)
        )
        val authRepository = mock(AuthRepository::class.java)
        `when`(authRepository.observeCurrentUser()).thenReturn(flowOf(null))
        val viewModel = SettingsViewModel(
            repository, authRepository, mock(PlaybackController::class.java),
            mock(AccessControlManager::class.java), mock(AudioEngineHost::class.java), locale
        )

        val saved = async(start = CoroutineStart.UNDISPATCHED) { viewModel.events.first() }
        viewModel.setNewReleaseNotifications(false)
        saved.await()
        advanceUntilIdle()

        verify(preferences).updateNotificationSettings(newReleasesEnabled = false)
        assertEquals(false, settingsDoc.writes.single()["notif_new_releases"])
        assertEquals(initial.accountSecurityEnabled, settingsDoc.writes.single()["notif_account_security"])
        assertEquals(initial.premiumUpdatesEnabled, settingsDoc.writes.single()["notif_premium_updates"])
        assertEquals(initial.systemAnnouncementsEnabled, settingsDoc.writes.single()["notif_system_announcements"])
        verify(firestore, times(1)).collection("user_settings")
    }

    @Test
    fun `device registration still writes user devices before syncing preferences`() = runTest(testDispatcher) {
        val context = mock(Context::class.java)
        val sharedPreferences = mock(SharedPreferences::class.java)
        val editor = mock(SharedPreferences.Editor::class.java, RETURNS_SELF)
        `when`(context.getSharedPreferences(anyString(), anyInt())).thenReturn(sharedPreferences)
        `when`(sharedPreferences.getString("device_id", null)).thenReturn("android_test")
        `when`(sharedPreferences.edit()).thenReturn(editor)
        val preferences = mock(UserPreferences::class.java)
        val notificationPreferences = NotificationPreferences(newReleasesEnabled = false)
        `when`(preferences.notificationPreferences).thenReturn(flowOf(notificationPreferences))
        val firestore = mock(FirebaseFirestore::class.java)
        val deviceDoc = stubDocument(firestore, "user_devices", "android_test")
        val repository = mock(SettingsRepository::class.java)

        FcmTokenManager(
            context,
            signedInAuth(),
            firestore,
            preferences,
            repository,
            ntu.ntth.grandsoniq.core.auth.DeviceIdentityStore(context)
        )
            .syncTokenForCurrentUser(explicitToken = "test-token")

        val payload = deviceDoc.writes.single()
        assertEquals("android_test", payload["device_id"])
        assertEquals("user_01", payload["user_id"])
        assertEquals("test-token", payload["fcm_token"])
        assertEquals("android", payload["platform"])
        assertEquals(setOf("device_id", "user_id", "fcm_token", "platform", "updated_at"), payload.keys)
        val order = inOrder(deviceDoc.reference, repository)
        order.verify(deviceDoc.reference).set(payload, SetOptions.merge())
        order.verify(repository).syncNotificationsOnDeviceRegistration("user_01", notificationPreferences)
        verify(editor).putString("synced_fcm_token", "test-token")
        verify(firestore, never()).collection("user_settings")
    }

    private fun signedInAuth(): FirebaseAuth {
        val auth = mock(FirebaseAuth::class.java)
        val user = mock(FirebaseUser::class.java)
        `when`(auth.currentUser).thenReturn(user)
        `when`(user.uid).thenReturn("user_01")
        return auth
    }

    private data class DocumentWrites(
        val reference: DocumentReference,
        val writes: List<Map<String, Any>>
    )

    private fun stubDocument(firestore: FirebaseFirestore, collectionName: String, id: String): DocumentWrites {
        val collection = mock(CollectionReference::class.java)
        val document = mock(DocumentReference::class.java)
        val writes = mutableListOf<Map<String, Any>>()
        `when`(firestore.collection(collectionName)).thenReturn(collection)
        `when`(collection.document(id)).thenReturn(document)
        `when`(document.set(anyMap<String, Any>(), eq(SetOptions.merge()))).thenAnswer { invocation ->
            writes.add(invocation.getArgument(0))
            Tasks.forResult<Void>(null)
        }
        return DocumentWrites(document, writes)
    }
}
