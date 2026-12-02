package ntu.ntth.grandsoniq.feature.offline.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thống kê dung lượng nhạc đã tải/cache và giải phóng bộ nhớ thiết bị.
 */
@Singleton
class StorageManager internal constructor(
    private val rootDir: File
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(context.filesDir)

    private val audioDir: File
        get() = File(rootDir, "offline_music").apply { mkdirs() }

    private val coverDir: File
        get() = File(rootDir, "offline_covers").apply { mkdirs() }

    fun audioFileFor(songId: String): File = File(audioDir, "${sanitizeFileName(songId)}.mp3")

    fun coverFileFor(songId: String): File = File(coverDir, "${sanitizeFileName(songId)}.jpg")

    fun availableDeviceBytes(): Long = runCatching { rootDir.usableSpace }.getOrDefault(0L)

    fun totalDeviceBytes(): Long = runCatching { rootDir.totalSpace }.getOrDefault(0L)

    suspend fun deleteSongFiles(audioPath: String, coverPath: String) = withContext(Dispatchers.IO) {
        if (audioPath.isNotBlank()) runCatching { File(audioPath).delete() }
        if (coverPath.isNotBlank()) runCatching { File(coverPath).delete() }
        Unit
    }

    suspend fun clearAllOfflineFiles() = withContext(Dispatchers.IO) {
        audioDir.listFiles()?.forEach { runCatching { it.delete() } }
        coverDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    suspend fun computeUsedBytes(): Long = withContext(Dispatchers.IO) {
        val audioBytes = audioDir.listFiles()?.sumOf { it.length() } ?: 0L
        val coverBytes = coverDir.listFiles()?.sumOf { it.length() } ?: 0L
        audioBytes + coverBytes
    }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")

    companion object {
        fun formatSize(bytes: Long): String {
            if (bytes <= 0L) return "0 MB"
            val gb = bytes / (1024.0 * 1024.0 * 1024.0)
            if (gb >= 1.0) {
                return String.format(Locale.US, "%.1f GB", gb)
            }
            val mb = bytes / (1024.0 * 1024.0)
            return if (mb >= 0.1) {
                String.format(Locale.US, "%.1f MB", mb)
            } else {
                val kb = (bytes / 1024.0).coerceAtLeast(1.0)
                String.format(Locale.US, "%.0f KB", kb)
            }
        }
    }
}
