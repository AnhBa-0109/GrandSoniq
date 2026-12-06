package ntu.ntth.grandsoniq.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "grandsoniq_user_preferences"
)

@Singleton
class UserPreferences @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val dataStore = context.userPrefsDataStore

    val localMusicPermissionDenied: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_LOCAL_MUSIC_PERMISSION_DENIED] ?: false
    }

    val localMusicPromptAsked: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_LOCAL_MUSIC_PROMPT_ASKED] ?: false
    }

    val audioQualityKey: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_AUDIO_QUALITY] ?: "high"
    }

    val downloadAudioQualityKey: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_DOWNLOAD_AUDIO_QUALITY] ?: prefs[KEY_AUDIO_QUALITY] ?: "high"
    }

    val wifiOnlyDownload: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_WIFI_ONLY_DOWNLOAD] ?: true
    }

    val dataSaver: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_DATA_SAVER] ?: false
    }

    val darkModeEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_DARK_MODE] ?: true
    }

    val privateListeningEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_PRIVATE_LISTENING] ?: false
    }

    val hideFriendsWidgetOnLockScreen: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_HIDE_FRIENDS_LOCK_SCREEN] ?: true
    }

    suspend fun setLocalMusicPermissionDenied(denied: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LOCAL_MUSIC_PERMISSION_DENIED] = denied
            prefs[KEY_LOCAL_MUSIC_PROMPT_ASKED] = true
        }
    }

    suspend fun markLocalMusicPromptAsked() {
        dataStore.edit { prefs ->
            prefs[KEY_LOCAL_MUSIC_PROMPT_ASKED] = true
        }
    }

    suspend fun updatePlaybackSettings(
        audioQuality: String? = null,
        downloadAudioQuality: String? = null,
        wifiOnlyDownload: Boolean? = null,
        dataSaver: Boolean? = null,
        darkMode: Boolean? = null,
        privateListening: Boolean? = null,
        hideFriendsWidgetOnLockScreen: Boolean? = null
    ) {
        dataStore.edit { prefs ->
            audioQuality?.let { prefs[KEY_AUDIO_QUALITY] = it }
            downloadAudioQuality?.let { prefs[KEY_DOWNLOAD_AUDIO_QUALITY] = it }
            wifiOnlyDownload?.let { prefs[KEY_WIFI_ONLY_DOWNLOAD] = it }
            dataSaver?.let { prefs[KEY_DATA_SAVER] = it }
            darkMode?.let { prefs[KEY_DARK_MODE] = it }
            privateListening?.let { prefs[KEY_PRIVATE_LISTENING] = it }
            hideFriendsWidgetOnLockScreen?.let { prefs[KEY_HIDE_FRIENDS_LOCK_SCREEN] = it }
        }
    }

    companion object {
        private val KEY_LOCAL_MUSIC_PERMISSION_DENIED =
            booleanPreferencesKey("local_music_permission_denied")
        private val KEY_LOCAL_MUSIC_PROMPT_ASKED =
            booleanPreferencesKey("local_music_prompt_asked")
        private val KEY_AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        private val KEY_DOWNLOAD_AUDIO_QUALITY = stringPreferencesKey("download_audio_quality")
        private val KEY_WIFI_ONLY_DOWNLOAD = booleanPreferencesKey("wifi_only_download")
        private val KEY_DATA_SAVER = booleanPreferencesKey("data_saver")
        private val KEY_DARK_MODE = booleanPreferencesKey("dark_mode")
        private val KEY_PRIVATE_LISTENING = booleanPreferencesKey("private_listening")
        private val KEY_HIDE_FRIENDS_LOCK_SCREEN =
            booleanPreferencesKey("hide_friends_widget_on_lock_screen")
    }
}
