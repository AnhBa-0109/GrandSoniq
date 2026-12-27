package ntu.ntth.grandsoniq.core.database

import android.content.ContextWrapper
import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.core.auth.AccountSessions
import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity
import ntu.ntth.grandsoniq.feature.discover.data.SearchHistory
import ntu.ntth.grandsoniq.feature.offline.data.*
import ntu.ntth.grandsoniq.feature.player.service.PlaybackDataSource
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.security.KeyStore
import java.util.UUID

@UnstableApi
class AccountOfflineDeviceTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun searchPrefsAreIsolated() {
        val history = SearchHistory(app)
        val a = UUID.randomUUID().toString()
        val b = UUID.randomUUID().toString()
        try {
            history.update(a) { listOf("Đêm|||mưa") }
            assertTrue(history.read(b).isEmpty())
            history.update(b) { listOf("B") }
            history.update(b) { emptyList() }
            assertEquals(listOf("Đêm|||mưa"), history.read(a))
        } finally {
            history.update(a) { emptyList() }
            history.update(b) { emptyList() }
        }
    }

    @Test fun keystoreSeekSessionSwitchRevocationAndLegacyUpgrade() = runBlocking {
        val testRoot = File(app.cacheDir, UUID.randomUUID().toString()).apply { mkdirs() }
        val context = object : ContextWrapper(app) {
            override fun getFilesDir() = File(testRoot, "files")
            override fun getNoBackupFilesDir() = File(testRoot, "noBackup")
        }
        val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val keys = OfflineKeys(context)
        var uid: String? = "A"
        val sessions = AccountSessions { uid }
        val store = OfflineStore(db, sessions, StorageManager(context), keys, context)
        val data = kotlin.random.Random(47).nextBytes(2200000)
        val legacy = File(context.filesDir, "offline_music/old.mp3")
        val player = PlaybackDataSource(DefaultDataSource.Factory(app).createDataSource(), store)
        var keyId: String? = null
        try {
            legacy.parentFile!!.mkdirs()
            legacy.writeBytes(data)
            store.maintain()
            assertEquals(0, store.pendingLegacyCount())
            assertFalse(legacy.exists())
            assertTrue(store.dao.ids("A").isEmpty())
            val key = keys.forWrite()
            keyId = key.keyId
            val audio = store.storage.audioFileFor("X")
            key.encrypt(audio.outputStream(), "X", "1").use { it.write(data) }
            OfflineKeys(context).read(key.keyId).verify(audio, "X", "1", data.inputStream())
            val row = DownloadedSongEntity("X", "Song", "", audio.path, "", audio.length(), 1, "1", key.keyId, audio.length())
            val a = sessions.changes.value
            store.publish(a, row)
            fun spec() = DataSpec.Builder().setUri(Uri.parse(store.uri(sessions.changes.value, "X")))
                .setPosition(1048500L).setLength(1024).build()
            val old = spec()
            assertEquals(1024L, player.open(old))
            val bytes = ByteArray(1024)
            var n = 0
            while (n < bytes.size) {
                val read = player.read(bytes, n, bytes.size - n)
                check(read > 0)
                n += read
            }
            assertArrayEquals(data.copyOfRange(1048500, 1049524), bytes)
            player.close()
            player.open(old)
            uid = "B"
            sessions.refresh()
            assertTrue(runCatching { player.read(bytes, 0, 32) }.isFailure)
            player.close()
            assertTrue(runCatching { player.open(old) }.isFailure)
            assertTrue(runCatching { player.open(spec()) }.isFailure)
            val b = sessions.changes.value
            store.publish(b, row)
            player.open(spec())
            assertEquals(0L, store.remove(b, "X"))
            assertTrue(runCatching { player.read(bytes, 0, 32) }.isFailure)
            player.close()
            assertTrue(audio.exists())
            uid = "A"
            sessions.refresh()
            assertFalse(sessions.active(a))
            assertTrue(runCatching { player.open(old) }.isFailure)
            player.open(spec())
            player.close()
            assertTrue(store.remove(sessions.changes.value, "X") > 0L)
            assertFalse(audio.exists())
        } finally {
            player.close()
            db.close()
            keyId?.let {
                KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry("grandsoniq.offline.$it")
            }
            testRoot.deleteRecursively()
        }
    }
}
