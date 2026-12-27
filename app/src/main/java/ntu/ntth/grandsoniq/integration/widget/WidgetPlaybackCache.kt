package ntu.ntth.grandsoniq.integration.widget

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import ntu.ntth.grandsoniq.core.model.AudioUrls
import ntu.ntth.grandsoniq.core.model.Song
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class WidgetQuickPlaylist(
    val id: String,
    val name: String,
    val songs: List<Song>,
    val songCount: Int = songs.size
)

data class WidgetPlaybackState(
    val song: Song? = null,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val userQueuedSongIds: Set<String> = emptySet(),
    val autoplaySongIds: Set<String> = emptySet(),
    val sourceTitle: String = "",
    val isPlaying: Boolean = false,
    val isFavorite: Boolean = false,
    val isLoggedIn: Boolean = false,
    val privateListeningEnabled: Boolean = false,
    val hideFriendsOnLockScreen: Boolean = true,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val progress: Float = 0f,
    val currentLyricLine: String = "",
    val nextLyricLine: String = "",
    val favoriteSongs: List<Song> = emptyList(),
    val recentSongs: List<Song> = emptyList(),
    val dailyMixSongs: List<Song> = emptyList(),
    val pinnedPlaylist: WidgetQuickPlaylist? = null,
    val libraryPlaylists: List<WidgetQuickPlaylist> = emptyList(),
    val dnaTopArtist: String = "",
    val dnaMinutes: Long = 0L,
    val dnaTopGenre: String = "",
    val customization: WidgetCustomizationConfig = WidgetCustomizationConfig()
)

@Singleton
class WidgetPlaybackCache @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val prefs get() = context.getSharedPreferences(accountFile(), Context.MODE_PRIVATE)

    fun save(
        song: Song?,
        queue: List<Song>,
        isPlaying: Boolean,
        currentIndex: Int = -1,
        isFavorite: Boolean = false,
        currentPositionMs: Long = 0L,
        durationMs: Long = 0L,
        progress: Float = 0f,
        currentLyricLine: String = "",
        nextLyricLine: String = "",
        userQueuedSongIds: Set<String> = emptySet(),
        autoplaySongIds: Set<String> = emptySet(),
        sourceTitle: String = ""
    ) {
        prefs.edit {
            putBoolean(KEY_IS_PLAYING, isPlaying)
            putBoolean(KEY_IS_FAVORITE, isFavorite)
            putInt(KEY_CURRENT_INDEX, currentIndex)
            putLong(KEY_POSITION_MS, currentPositionMs.coerceAtLeast(0L))
            putLong(KEY_DURATION_MS, durationMs.coerceAtLeast(0L))
            putFloat(KEY_PROGRESS, progress.coerceIn(0f, 1f))
            putString(KEY_CURRENT_LYRIC, currentLyricLine)
            putString(KEY_NEXT_LYRIC, nextLyricLine)
            putString(KEY_SOURCE_TITLE, sourceTitle)
            putString(KEY_USER_QUEUED_IDS, JSONArray(userQueuedSongIds.toList()).toString())
            putString(KEY_AUTOPLAY_IDS, JSONArray(autoplaySongIds.toList()).toString())

            if (song == null) {
                remove(KEY_CURRENT_SONG)
            } else {
                putString(KEY_CURRENT_SONG, song.toJson().toString())
            }
            if (queue.isEmpty()) {
                remove(KEY_QUEUE)
            } else {
                putString(KEY_QUEUE, queue.take(100).toJsonArray().toString())
            }
        }
        publishSnapshot()
    }

    fun snapshots() = observe(context)

    fun clearPlayback(uid: String) {
        val file = context.getSharedPreferences(accountFile(uid), Context.MODE_PRIVATE)
        file.edit {
            listOf(
                KEY_CURRENT_SONG, KEY_QUEUE, KEY_CURRENT_INDEX, KEY_USER_QUEUED_IDS, KEY_AUTOPLAY_IDS,
                KEY_SOURCE_TITLE, KEY_IS_PLAYING, KEY_IS_FAVORITE, KEY_POSITION_MS, KEY_DURATION_MS,
                KEY_PROGRESS, KEY_CURRENT_LYRIC, KEY_NEXT_LYRIC
            ).forEach { remove(it) }
        }
        publishSnapshot()
    }

    fun setPlaying(isPlaying: Boolean) {
        prefs.edit {
            putBoolean(KEY_IS_PLAYING, isPlaying)
        }
        publishSnapshot()
    }

    fun updateFavorite(isFavorite: Boolean) {
        prefs.edit {
            putBoolean(KEY_IS_FAVORITE, isFavorite)
        }
        publishSnapshot()
    }

    fun saveAccountAndPrivacy(
        isLoggedIn: Boolean,
        privateListeningEnabled: Boolean,
        hideFriendsOnLockScreen: Boolean
    ) {
        prefs.edit {
            putBoolean(KEY_IS_LOGGED_IN, isLoggedIn)
            putBoolean(KEY_PRIVATE_LISTENING, privateListeningEnabled)
            putBoolean(KEY_HIDE_FRIENDS_LOCK_SCREEN, hideFriendsOnLockScreen)
            if (!isLoggedIn) {
                remove(KEY_FAVORITE_SONGS)
                remove(KEY_RECENT_SONGS)
                remove(KEY_DAILY_MIX_SONGS)
                remove(KEY_PINNED_PLAYLIST)
                remove(KEY_LIBRARY_PLAYLISTS)
                putBoolean(KEY_IS_FAVORITE, false)
            }
        }
        publishSnapshot()
    }

    fun selectQuickAccessAccount(uid: String) {
        if (prefs.getString("quick_uid", null) == uid) return
        prefs.edit {
            putString("quick_uid", uid)
            remove("quick_updated_at")
            remove(KEY_FAVORITE_SONGS)
            remove(KEY_RECENT_SONGS)
            remove(KEY_DAILY_MIX_SONGS)
            remove(KEY_PINNED_PLAYLIST)
            remove(KEY_LIBRARY_PLAYLISTS)
        }
        publishSnapshot()
    }

    fun quickAccessUpdatedAt(): Long = prefs.getLong("quick_updated_at", 0L)

    fun saveQuickAccess(
        favoriteSongs: List<Song>,
        recentSongs: List<Song>,
        playlists: List<WidgetQuickPlaylist>,
        dailyMixSongs: List<Song> = emptyList(),
        pinnedPlaylist: WidgetQuickPlaylist? = null
    ) {
        prefs.edit {
            putLong("quick_updated_at", System.currentTimeMillis())
            putString(KEY_FAVORITE_SONGS, favoriteSongs.take(20).toJsonArray().toString())
            putString(KEY_RECENT_SONGS, recentSongs.take(20).toJsonArray().toString())
            putString(KEY_DAILY_MIX_SONGS, dailyMixSongs.take(20).toJsonArray().toString())
            if (pinnedPlaylist != null) {
                putString(KEY_PINNED_PLAYLIST, pinnedPlaylist.toJson().toString())
            } else {
                remove(KEY_PINNED_PLAYLIST)
            }
            val playlistArray = JSONArray()
            playlists.take(4).forEach { playlist ->
                playlistArray.put(playlist.toJson())
            }
            putString(KEY_LIBRARY_PLAYLISTS, playlistArray.toString())
        }
        publishSnapshot()
    }

    data class WidgetRecognizedSong(
        val songId: String = "",
        val title: String = "",
        val artistName: String = "",
        val coverUrl: String = "",
        val recognizedAt: Long = 0L
    )

    fun saveLastRecognition(
        owner: String,
        title: String,
        artistName: String,
        coverUrl: String,
        songId: String = "",
        recognizedAt: Long = System.currentTimeMillis()
    ) {
        context.getSharedPreferences(accountFile(owner), Context.MODE_PRIVATE).edit {
            putString(KEY_RECOGNIZED_SONG_ID, songId)
            putString(KEY_RECOGNIZED_TITLE, title)
            putString(KEY_RECOGNIZED_ARTIST, artistName)
            putString(KEY_RECOGNIZED_COVER_URL, coverUrl)
            putLong(KEY_RECOGNIZED_AT, recognizedAt)
        }
        publishSnapshot()
    }

    fun readLastRecognition(): WidgetRecognizedSong? {
        val title = prefs.getString(KEY_RECOGNIZED_TITLE, "").orEmpty().trim()
        if (title.isBlank()) return null
        return WidgetRecognizedSong(
            songId = prefs.getString(KEY_RECOGNIZED_SONG_ID, "").orEmpty(),
            title = title,
            artistName = prefs.getString(KEY_RECOGNIZED_ARTIST, "").orEmpty(),
            coverUrl = prefs.getString(KEY_RECOGNIZED_COVER_URL, "").orEmpty(),
            recognizedAt = prefs.getLong(KEY_RECOGNIZED_AT, 0L)
        )
    }

    fun saveWeeklyDna(
        topArtist: String,
        totalMinutes: Long,
        topGenre: String
    ) {
        prefs.edit {
            putString(KEY_DNA_TOP_ARTIST, topArtist.trim())
            putLong(KEY_DNA_MINUTES, totalMinutes.coerceAtLeast(0L))
            putString(KEY_DNA_TOP_GENRE, topGenre.trim())
        }
        publishSnapshot()
    }

    fun saveCustomization(config: WidgetCustomizationConfig) {
        prefs.edit {
            putString(KEY_WIDGET_CUSTOMIZATION, config.toJsonString())
        }
        publishSnapshot()
    }

    fun readCustomization(): WidgetCustomizationConfig =
        WidgetCustomizationConfig.fromJsonString(prefs.getString(KEY_WIDGET_CUSTOMIZATION, null))

    private fun publishSnapshot() {
        liveState.value = read()
    }

    fun read(): WidgetPlaybackState {
        val song = prefs.getString(KEY_CURRENT_SONG, null)?.let(::parseSong)
        val queue = parseSongArray(prefs.getString(KEY_QUEUE, null))
        val effectiveQueue = if (queue.isNotEmpty()) queue else listOfNotNull(song)
        val rawIndex = prefs.getInt(KEY_CURRENT_INDEX, -1)
        val resolvedIndex = when {
            rawIndex in effectiveQueue.indices -> rawIndex
            song != null -> effectiveQueue.indexOfFirst { it.id == song.id }
            else -> -1
        }
        val durationMs = prefs.getLong(KEY_DURATION_MS, 0L)
            .takeIf { it > 0L } ?: (song?.duration ?: 0L)
        val positionMs = prefs.getLong(KEY_POSITION_MS, 0L).coerceAtLeast(0L)
        val progress = prefs.getFloat(KEY_PROGRESS, 0f).coerceIn(0f, 1f)

        return WidgetPlaybackState(
            song = song,
            queue = effectiveQueue,
            currentIndex = resolvedIndex,
            userQueuedSongIds = parseStringSet(prefs.getString(KEY_USER_QUEUED_IDS, null)),
            autoplaySongIds = parseStringSet(prefs.getString(KEY_AUTOPLAY_IDS, null)),
            sourceTitle = prefs.getString(KEY_SOURCE_TITLE, "").orEmpty(),
            isPlaying = prefs.getBoolean(KEY_IS_PLAYING, false),
            isFavorite = prefs.getBoolean(KEY_IS_FAVORITE, false),
            isLoggedIn = prefs.getBoolean(KEY_IS_LOGGED_IN, false),
            privateListeningEnabled = prefs.getBoolean(KEY_PRIVATE_LISTENING, false),
            hideFriendsOnLockScreen = prefs.getBoolean(KEY_HIDE_FRIENDS_LOCK_SCREEN, true),
            currentPositionMs = positionMs,
            durationMs = durationMs,
            progress = progress,
            currentLyricLine = prefs.getString(KEY_CURRENT_LYRIC, "").orEmpty(),
            nextLyricLine = prefs.getString(KEY_NEXT_LYRIC, "").orEmpty(),
            favoriteSongs = parseSongArray(prefs.getString(KEY_FAVORITE_SONGS, null)),
            recentSongs = parseSongArray(prefs.getString(KEY_RECENT_SONGS, null)),
            dailyMixSongs = parseSongArray(prefs.getString(KEY_DAILY_MIX_SONGS, null)),
            pinnedPlaylist = prefs.getString(KEY_PINNED_PLAYLIST, null)?.let { raw ->
                runCatching { parseQuickPlaylistObj(JSONObject(raw)) }.getOrNull()
            },
            libraryPlaylists = parseQuickPlaylists(prefs.getString(KEY_LIBRARY_PLAYLISTS, null)),
            dnaTopArtist = prefs.getString(KEY_DNA_TOP_ARTIST, "").orEmpty(),
            dnaMinutes = prefs.getLong(KEY_DNA_MINUTES, 0L).coerceAtLeast(0L),
            dnaTopGenre = prefs.getString(KEY_DNA_TOP_GENRE, "").orEmpty(),
            customization = readCustomization()
        )
    }

    private fun List<Song>.toJsonArray(): JSONArray = JSONArray().apply {
        forEach { put(it.toJson()) }
    }

    private fun Song.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("artistId", artistId)
        put("artistIds", JSONArray(resolvedArtistIds()))
        put("artistName", artistName)
        put("artistNames", JSONArray(resolvedArtistNames()))
        put("albumId", albumId)
        put("audioUrl", audioUrl)
        put("normalUrl", audioUrls.normal)
        put("highUrl", audioUrls.high)
        put("losslessUrl", audioUrls.lossless)
        put("coverUrl", coverUrl)
        put("duration", duration)
        put("lyrics", lyrics)
    }

    private fun parseSong(raw: String): Song? =
        runCatching { parseSongObj(JSONObject(raw)) }.getOrNull()

    private fun parseSongArray(raw: String?): List<Song> {
        if (raw.isNullOrBlank()) return emptyList()
        return buildList {
            runCatching {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    parseSongObj(arr.optJSONObject(i))?.let(::add)
                }
            }
        }
    }

    private fun WidgetQuickPlaylist.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("songCount", songCount)
        put("songs", songs.take(20).toJsonArray())
    }

    private fun parseQuickPlaylistObj(obj: JSONObject?): WidgetQuickPlaylist? {
        obj ?: return null
        val id = obj.optString("id")
        val name = obj.optString("name")
        if (id.isBlank() || name.isBlank()) return null
        val songs = buildList {
            val songsArr = obj.optJSONArray("songs")
            if (songsArr != null) {
                for (j in 0 until songsArr.length()) {
                    parseSongObj(songsArr.optJSONObject(j))?.let(::add)
                }
            }
        }
        return WidgetQuickPlaylist(id, name, songs, obj.optInt("songCount", songs.size))
    }

    private fun parseQuickPlaylists(raw: String?): List<WidgetQuickPlaylist> {
        if (raw.isNullOrBlank()) return emptyList()
        return buildList {
            runCatching {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    parseQuickPlaylistObj(arr.optJSONObject(i))?.let(::add)
                }
            }
        }
    }

    private fun parseSongObj(obj: JSONObject?): Song? {
        obj ?: return null
        val id = obj.optString("id")
        if (id.isBlank()) return null
        val artistIds = obj.optStringList("artistIds")
        val artistNames = obj.optStringList("artistNames")
        return Song(
            id = id,
            title = obj.optString("title"),
            artistId = obj.optString("artistId").ifBlank { artistIds.firstOrNull().orEmpty() },
            artistIds = artistIds,
            artistName = obj.optString("artistName").ifBlank { artistNames.joinToString(", ") },
            artistNames = artistNames,
            albumId = obj.optString("albumId"),
            audioUrl = obj.optString("audioUrl"),
            audioUrls = AudioUrls(
                normal = obj.optString("normalUrl"),
                high = obj.optString("highUrl"),
                lossless = obj.optString("losslessUrl")
            ),
            coverUrl = obj.optString("coverUrl"),
            duration = obj.optLong("duration", 0L),
            lyrics = obj.optString("lyrics")
        )
    }

    private fun parseStringSet(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return buildSet {
            runCatching {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    arr.optString(i).trim().takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "grandsoniq_widget_cache"

        private fun accountFile(uid: String? = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid): String {
            return if (uid == null) "${PREFS_NAME}_guest" else "${PREFS_NAME}_${android.net.Uri.encode(uid)}"
        }

        fun accountChanged(context: Context) {
            liveState.value = WidgetPlaybackCache(context).read()
        }
        private const val KEY_CURRENT_SONG = "current_song"
        private const val KEY_QUEUE = "queue"
        private const val KEY_CURRENT_INDEX = "current_index"
        private const val KEY_USER_QUEUED_IDS = "user_queued_ids"
        private const val KEY_AUTOPLAY_IDS = "autoplay_ids"
        private const val KEY_SOURCE_TITLE = "source_title"
        private const val KEY_IS_PLAYING = "is_playing"
        private const val KEY_IS_FAVORITE = "is_favorite"
        private const val KEY_IS_LOGGED_IN = "is_logged_in"
        private const val KEY_PRIVATE_LISTENING = "private_listening_enabled"
        private const val KEY_HIDE_FRIENDS_LOCK_SCREEN = "hide_friends_lock_screen"
        private const val KEY_POSITION_MS = "position_ms"
        private const val KEY_DURATION_MS = "duration_ms"
        private const val KEY_PROGRESS = "progress"
        private const val KEY_CURRENT_LYRIC = "current_lyric"
        private const val KEY_NEXT_LYRIC = "next_lyric"
        private const val KEY_FAVORITE_SONGS = "favorite_songs"
        private const val KEY_RECENT_SONGS = "recent_songs"
        private const val KEY_DAILY_MIX_SONGS = "daily_mix_songs"
        private const val KEY_PINNED_PLAYLIST = "pinned_playlist"
        private const val KEY_LIBRARY_PLAYLISTS = "library_playlists"
        private const val KEY_RECOGNIZED_SONG_ID = "recognized_song_id"
        private const val KEY_RECOGNIZED_TITLE = "recognized_title"
        private const val KEY_RECOGNIZED_ARTIST = "recognized_artist"
        private const val KEY_RECOGNIZED_COVER_URL = "recognized_cover_url"
        private const val KEY_RECOGNIZED_AT = "recognized_at"
        private const val KEY_DNA_TOP_ARTIST = "dna_top_artist"
        private const val KEY_DNA_MINUTES = "dna_minutes"
        private const val KEY_DNA_TOP_GENRE = "dna_top_genre"
        private const val KEY_WIDGET_CUSTOMIZATION = "widget_customization_json"

        private val liveStateLock = Any()
        private val liveState = MutableStateFlow<WidgetPlaybackState?>(null)
        private val lockStateTick = MutableStateFlow(0L)
        private val pinnedWidgetTick = MutableStateFlow(0L)

        fun observe(context: Context): Flow<WidgetPlaybackState> {
            val cache = WidgetPlaybackCache(context.applicationContext)
            synchronized(liveStateLock) {
                liveState.value = cache.read()
            }
            return liveState.filterNotNull()
        }

        fun observeLockTick(): StateFlow<Long> = lockStateTick.asStateFlow()

        fun notifyLockStateChanged() {
            lockStateTick.value += 1L
        }

        fun observePinnedTick(): StateFlow<Long> = pinnedWidgetTick.asStateFlow()

        fun notifyWidgetsPinned() {
            pinnedWidgetTick.value += 1L
        }
    }
}
