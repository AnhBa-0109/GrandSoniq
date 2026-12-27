package ntu.ntth.grandsoniq.feature.offline.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.audio.AudioQuality
import ntu.ntth.grandsoniq.core.audio.resolveAudioUrl
import ntu.ntth.grandsoniq.core.audio.resolveEffectiveQuality
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.PermissionDeniedException
import ntu.ntth.grandsoniq.core.database.UserPreferences
import ntu.ntth.grandsoniq.core.auth.AccountSession
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Quản lý hàng đợi tải nhạc offline, ràng buộc Wi-Fi, kiểm tra dung lượng & toàn vẹn file.
 */
@Singleton
class DownloadManager @Inject constructor(
    private val store: OfflineStore,
    private val storageManager: StorageManager,
    private val userPreferences: UserPreferences,
    private val networkMonitor: NetworkMonitor,
    private val accessControlManager: AccessControlManager,
    private val appLocaleManager: AppLocaleManager
) {
    private val _downloadingIds = MutableStateFlow<Set<String>>(emptySet())
    val downloadingIds: StateFlow<Set<String>> = _downloadingIds.asStateFlow()
    private var owner: AccountSession? = null

    @Synchronized
    fun reset(session: AccountSession) {
        if (owner !== session && session === store.sessions.changes.value) {
            owner = session
            _downloadingIds.value = emptySet()
        }
    }

    @Synchronized
    private fun mark(session: AccountSession, id: String, start: Boolean): Boolean {
        reset(session)
        if (owner !== session || (start && id in _downloadingIds.value)) return false
        _downloadingIds.update { if (start) it + id else it - id }
        return true
    }

    suspend fun downloadSong(song: Song, session: AccountSession): Result<DownloadedSongEntity> = withContext(Dispatchers.IO) {
        val uid = store.sessions.requireUid(session)
        if (accessControlManager.currentUser.value?.uid != uid) {
            return@withContext Result.failure(IllegalStateException(appLocaleManager.getString(R.string.download_account_loading)))
        }
        val permission = accessControlManager.check(AppPermission.DOWNLOAD_OFFLINE, emitDenialEvent = true)
        if (permission is PermissionCheckResult.Denied) {
            return@withContext Result.failure(PermissionDeniedException(permission))
        }
        if (song.id.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException(appLocaleManager.getString(R.string.download_err_missing_song_id))
            )
        }
        val net = networkMonitor.currentStatus()
        if (!net.isOnline) {
            return@withContext Result.failure(
                IllegalStateException(appLocaleManager.getString(R.string.download_err_no_network))
            )
        }
        val wifiOnly = userPreferences.wifiOnlyDownload.first()
        if (wifiOnly && !net.isWifi) {
            return@withContext Result.failure(
                IllegalStateException(appLocaleManager.getString(R.string.download_err_wifi_only))
            )
        }

        val preferredDownloadQuality = AudioQuality.fromKey(userPreferences.downloadAudioQualityKey.first())
        val qualityPermission = accessControlManager.checkAudioQuality(preferredDownloadQuality, emitDenialEvent = false)
        val requestedQuality = if (qualityPermission.isAllowed) preferredDownloadQuality else AudioQuality.NORMAL
        val quality = song.resolveEffectiveQuality(requestedQuality)
        val audioUrl = song.resolveAudioUrl(quality)
        if (audioUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException(appLocaleManager.getString(R.string.download_err_no_audio_url))
            )
        }

        if (!mark(session, song.id, true)) {
            return@withContext Result.failure(IllegalStateException(appLocaleManager.getString(R.string.download_err_already_downloading)))
        }
        fun checkOwner() {
            store.sessions.requireUid(session)
            check(accessControlManager.currentUser.value?.uid == uid) {
                appLocaleManager.getString(R.string.download_account_loading)
            }
            val access = accessControlManager.check(AppPermission.DOWNLOAD_OFFLINE)
            if (access is PermissionCheckResult.Denied) throw PermissionDeniedException(access)
        }
        try {
            store.locked(song.id) {
                checkOwner()
                val version = digest("v1:$quality:$audioUrl")
                val old = store.dao.findFile(song.id, version)
                if (old != null && store.playable(old) && store.keys.available(old.keyId)) {
                    val cipher = store.keys.read(old.keyId)
                    val valid = runCatching { cipher.verify(File(old.localAudioPath), song.id, version) }.isSuccess
                    if (valid) {
                        checkOwner()
                        store.publish(session, old)
                        return@locked Result.success(old)
                    }
                }
                val cipher = store.keys.forWrite()
                val name = UUID.randomUUID().toString()
                val audio = storageManager.audioFileFor(name)
                val cover = storageManager.coverFileFor(name)
                var published = false
                try {
                    downloadToFileAtomic(audioUrl, audio, session) { cipher.encrypt(it, song.id, version) }
                    cipher.verify(audio, song.id, version)
                    if (song.coverUrl.isNotBlank()) {
                        try {
                            downloadToFileAtomic(song.coverUrl, cover, session)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            cover.delete()
                        }
                    }
                    val row = DownloadedSongEntity(
                        song.id, song.title, song.artistName, audio.absolutePath,
                        if (cover.exists()) cover.absolutePath else "",
                        audio.length() + cover.length(), System.currentTimeMillis(),
                        version, cipher.keyId, audio.length()
                    )
                    currentCoroutineContext().ensureActive()
                    withContext(NonCancellable) {
                        checkOwner()
                        store.publish(session, row)
                        published = true
                    }
                    Result.success(row)
                } finally {
                    if (!published) {
                        audio.delete()
                        cover.delete()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            mark(session, song.id, false)
        }
    }

    private suspend fun downloadToFileAtomic(
        urlString: String,
        targetFile: File,
        session: AccountSession,
        wrap: (java.io.OutputStream) -> java.io.OutputStream = { it }
    ) {
        val cleanUrl = urlString.trim()
        val parsedUri = runCatching { URI.create(cleanUrl) }.getOrNull()
            ?: error(appLocaleManager.getString(R.string.download_err_invalid_url))
        val scheme = parsedUri.scheme?.lowercase().orEmpty()
        if ((scheme != "https" && scheme != "http") || parsedUri.host.isNullOrBlank()) {
            error(appLocaleManager.getString(R.string.download_err_unsupported_url))
        }

        targetFile.parentFile?.mkdirs()
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        var currentUrl = parsedUri.toURL()
        var redirects = 0
        var activeConn: HttpURLConnection? = null

        try {
            while (true) {
                currentCoroutineContext().ensureActive()
                val conn = (currentUrl.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    useCaches = false
                    instanceFollowRedirects = false
                }
                activeConn = conn
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location").orEmpty()
                    conn.disconnect()
                    if (location.isBlank() || redirects >= MAX_REDIRECTS) {
                        error(appLocaleManager.getString(R.string.download_err_redirect))
                    }
                    redirects++
                    currentUrl = URL(currentUrl, location)
                    continue
                }
                if (code !in 200..299) {
                    error(appLocaleManager.getString(R.string.download_err_http_code, code))
                }

                val expectedLength = conn.contentLengthLong
                if (expectedLength > MAX_FILE_BYTES) {
                    error(appLocaleManager.getString(R.string.download_err_file_too_large))
                }
                val availableBytes = storageManager.availableDeviceBytes()
                if (expectedLength > 0L && availableBytes > 0L && expectedLength + MIN_FREE_BUFFER_BYTES > availableBytes) {
                    error(appLocaleManager.getString(R.string.download_err_insufficient_storage))
                }

                var totalBytes = 0L
                conn.inputStream.use { input ->
                    tempFile.outputStream().use { raw ->
                        wrap(raw).use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                store.sessions.requireUid(session)
                                val read = input.read(buffer)
                                if (read < 0) break
                                totalBytes += read
                                if (totalBytes > MAX_FILE_BYTES) {
                                    throw IOException(appLocaleManager.getString(R.string.download_err_size_limit))
                                }
                                output.write(buffer, 0, read)
                            }
                        }
                    }
                }
                if (totalBytes <= 0L || (expectedLength > 0L && totalBytes != expectedLength)) {
                    throw IOException(appLocaleManager.getString(R.string.download_err_incomplete))
                }
                store.sessions.requireUid(session)
                check(tempFile.renameTo(targetFile))
                return
            }
        } catch (t: Throwable) {
            runCatching { tempFile.delete() }
            throw t
        } finally {
            activeConn?.disconnect()
        }
    }

    private companion object {
        const val MAX_REDIRECTS = 5
        const val MAX_FILE_BYTES = 150L * 1024 * 1024
        const val MIN_FREE_BUFFER_BYTES = 20L * 1024 * 1024
    }
}
