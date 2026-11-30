package ntu.ntth.grandsoniq.feature.library.data

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.core.common.LocalAudioPermissionHelper
import ntu.ntth.grandsoniq.core.model.LocalDeviceSong
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalMusicScanner @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    fun hasPermission(): Boolean = LocalAudioPermissionHelper.hasReadAudioPermission(context)

    suspend fun scanDeviceSongs(): List<LocalDeviceSong> = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext emptyList()

        val songs = mutableListOf<LocalDeviceSong>()
        val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        runCatching {
            context.contentResolver.query(
                collectionUri,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                if (idCol < 0 || titleCol < 0 || durationCol < 0) return@use

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val duration = cursor.getLong(durationCol)
                    if (duration <= 0L) continue

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val rawTitle = cursor.getString(titleCol).orEmpty().trim()
                    val rawArtist = if (artistCol >= 0) cursor.getString(artistCol).orEmpty().trim() else ""

                    songs += LocalDeviceSong(
                        localId = id.toString(),
                        title = rawTitle.ifBlank { "Bài hát không rõ tên" },
                        artistName = rawArtist.takeUnless {
                            it.isBlank() || it.equals("<unknown>", ignoreCase = true)
                        } ?: "Nghệ sĩ không rõ",
                        filePath = contentUri.toString(),
                        durationMs = duration
                    )
                }
            }
        }
        songs
    }
}
