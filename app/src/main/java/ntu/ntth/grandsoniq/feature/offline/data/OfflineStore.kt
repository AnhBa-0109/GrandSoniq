package ntu.ntth.grandsoniq.feature.offline.data

import android.content.Context
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.core.auth.AccountSession
import ntu.ntth.grandsoniq.core.auth.AccountSessions
import ntu.ntth.grandsoniq.core.database.AppDatabase
import ntu.ntth.grandsoniq.core.database.entity.DownloadOwner
import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OfflineStore @Inject constructor(
    private val db: AppDatabase,
    val sessions: AccountSessions,
    val storage: StorageManager,
    val keys: OfflineKeys,
    @param:ApplicationContext private val context: Context
) {
    val dao = db.downloadedSongDao()
    private val locks = Array(32) { Mutex() }
    private val revisions = java.util.concurrent.ConcurrentHashMap<Pair<String, String>, Long>()

    fun revision(uid: String, id: String) = revisions[uid to id] ?: 0L

    private val changes = MutableSharedFlow<Pair<AccountSession, String>>()
    val revoked = changes.asSharedFlow()
    private val initialized = Mutex()
    @Volatile private var reconciled = false

    suspend fun <T> locked(id: String, block: suspend () -> T): T {
        reconcile()
        return locks[id.hashCode() and 31].withLock { block() }
    }

    private suspend fun reconcile() = initialized.withLock {
        if (reconciled) return@withLock
        val referenced = dao.storedFiles().flatMap { listOf(it.localAudioPath, it.localCoverPath) }.toSet()
        for (dir in listOf(storage.audioDir, storage.coverDir)) {
            dir.listFiles()?.filter { it.absolutePath !in referenced }?.forEach { it.delete() }
        }
        reconciled = true
    }

    fun playable(row: DownloadedSongEntity) =
        row.audioBytes > 0 && File(row.localAudioPath).let {
            it.parentFile == storage.audioDir && it.isFile && it.length() == row.audioBytes
        }

    fun uri(session: AccountSession, id: String) =
        "gs-offline://${session.token}/" + android.net.Uri.encode(id)

    suspend fun publish(session: AccountSession, row: DownloadedSongEntity) {
        val uid = sessions.requireUid(session)
        val obsolete = db.withTransaction {
            val previous = dao.owned(uid, row.songId)
            val replaced = dao.findFile(row.songId, row.version)
            dao.upsert(row)
            dao.grant(DownloadOwner(uid, row.songId, row.version, System.currentTimeMillis()))
            val unused = previous?.takeIf { dao.forgetUnused(it.songId, it.version) > 0 }
            sessions.requireUid(session)
            listOfNotNull(unused, replaced?.takeIf { it.localAudioPath != row.localAudioPath })
        }
        obsolete.forEach { removeFiles(it) }
    }

    private fun removeFiles(row: DownloadedSongEntity): Long =
        listOf(row.localAudioPath, row.localCoverPath).filter(String::isNotBlank).sumOf {
            val file = File(it)
            val size = file.length()
            val isManaged = file.parentFile == storage.audioDir || file.parentFile == storage.coverDir
            if (isManaged && file.delete()) size else 0L
        }

    suspend fun remove(session: AccountSession, id: String): Long = withContext(Dispatchers.IO) {
        locked(id) {
            val uid = sessions.requireUid(session)
            val unused = db.withTransaction {
                val row = dao.owned(uid, id)
                dao.revoke(uid, id)
                val unused = row?.takeIf { dao.forgetUnused(id, it.version) > 0 }
                sessions.requireUid(session)
                unused
            }
            withContext(NonCancellable) {
                revisions[uid to id] = revision(uid, id) + 1
                changes.emit(session to id)
                unused?.let(::removeFiles) ?: 0L
            }
        }
    }

    // Keep unidentified audio out of the active store. A failed conversion leaves the source intact.
    suspend fun maintain() {
        reconcile()
        val quarantine = File(context.noBackupFilesDir, "offline_quarantine")
        val roots = listOf(context.filesDir, context.noBackupFilesDir)
        roots.forEachIndexed { index, root ->
            File(root, "offline_music").listFiles()?.filter { it.isFile }?.forEach { source ->
                currentCoroutineContext().ensureActive()
                runCatching {
                    quarantine.mkdirs()
                    val id = digest("$index/${source.name}")
                    val existing = quarantine.listFiles()?.firstOrNull { it.name.startsWith("$id.") && it.extension == "gsa" }
                    if (existing != null) {
                        val key = keys.read(existing.name.split('.')[1])
                        source.inputStream().use { key.verify(existing, id, "legacy", it) }
                    } else {
                        val key = keys.forWrite()
                        val tmp = File(quarantine, "$id.tmp")
                        try {
                            source.inputStream().use { input ->
                                tmp.outputStream().use { out ->
                                    key.encrypt(out, id, "legacy").use { input.copyTo(it) }
                                }
                            }
                            source.inputStream().use { key.verify(tmp, id, "legacy", it) }
                            check(tmp.renameTo(File(quarantine, "$id.${key.keyId}.gsa")))
                        } finally {
                            tmp.delete()
                        }
                    }
                    source.delete()
                }
            }
        }
    }

    fun pendingLegacyCount() = listOf(context.filesDir, context.noBackupFilesDir).sumOf { root ->
        File(root, "offline_music").listFiles()?.count { it.isFile } ?: 0
    }
}
