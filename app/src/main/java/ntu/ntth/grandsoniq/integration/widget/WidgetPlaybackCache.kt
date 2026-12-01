package ntu.ntth.grandsoniq.integration.widget

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import ntu.ntth.grandsoniq.core.model.AudioUrls
import ntu.ntth.grandsoniq.core.model.Song
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class WidgetPlaybackState(
    val song: Song? = null,
    val queue: List<Song> = emptyList(),
    val isPlaying: Boolean = false
)

/**
 * Lưu nhanh trạng thái bài hát + hàng đợi gần nhất vào SharedPreferences
 * để Widget hiển thị tức thì và khôi phục phát nhạc ngầm khi app bị đóng.
 */
@Singleton
class WidgetPlaybackCache @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun save(song: Song?, queue: List<Song>, isPlaying: Boolean) {
        prefs.edit {
            putBoolean(KEY_IS_PLAYING, isPlaying)
            if (song == null) {
                remove(KEY_CURRENT_SONG)
            } else {
                putString(KEY_CURRENT_SONG, song.toJson().toString())
            }
            if (queue.isEmpty()) {
                remove(KEY_QUEUE)
            } else {
                val arr = JSONArray()
                queue.take(30).forEach { arr.put(it.toJson()) }
                putString(KEY_QUEUE, arr.toString())
            }
        }
    }

    fun read(): WidgetPlaybackState {
        val song = prefs.getString(KEY_CURRENT_SONG, null)?.let(::parseSong)
        val queueJson = prefs.getString(KEY_QUEUE, null)
        val queue = buildList {
            if (!queueJson.isNullOrBlank()) {
                runCatching {
                    val arr = JSONArray(queueJson)
                    for (i in 0 until arr.length()) {
                        parseSongObj(arr.optJSONObject(i))?.let(::add)
                    }
                }
            }
        }
        val isPlaying = prefs.getBoolean(KEY_IS_PLAYING, false)
        return WidgetPlaybackState(
            song = song,
            queue = if (queue.isNotEmpty()) queue else listOfNotNull(song),
            isPlaying = isPlaying
        )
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
    }

    private fun parseSong(raw: String): Song? =
        runCatching { parseSongObj(JSONObject(raw)) }.getOrNull()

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
            duration = obj.optLong("duration", 0L)
        )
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
        private const val KEY_CURRENT_SONG = "current_song"
        private val KEY_QUEUE = "queue"
        private const val KEY_IS_PLAYING = "is_playing"
    }
}
