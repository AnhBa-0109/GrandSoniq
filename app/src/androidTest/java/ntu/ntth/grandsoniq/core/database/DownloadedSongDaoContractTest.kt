package ntu.ntth.grandsoniq.core.database

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import ntu.ntth.grandsoniq.core.database.entity.DownloadOwner
import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity
import org.junit.Assert.*
import org.junit.Test

class DownloadedSongDaoContractTest {
    @Test fun upgradeKeepsUnownedRowsOutOfEveryAccount() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-${java.util.UUID.randomUUID()}.db"
        // Seed the unrelated tables using Room, then recreate only the v4 tables being migrated.
        val seed = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        try {
            val sql = seed.openHelper.writableDatabase
            sql.execSQL("DROP TABLE download_owners")
            sql.execSQL("DROP TABLE downloaded_songs")
            sql.execSQL("DROP TABLE recognition_history")
            sql.execSQL("DROP TABLE playback_cache")
            sql.execSQL("""CREATE TABLE downloaded_songs (songId TEXT NOT NULL PRIMARY KEY,
                title TEXT NOT NULL, artistName TEXT NOT NULL, localAudioPath TEXT NOT NULL,
                localCoverPath TEXT NOT NULL, fileSizeBytes INTEGER NOT NULL, downloadedAt INTEGER NOT NULL)""")
            sql.execSQL("""CREATE TABLE recognition_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                songId TEXT NOT NULL, title TEXT NOT NULL, artistName TEXT NOT NULL, coverUrl TEXT NOT NULL,
                audioUrl TEXT NOT NULL, matchSource TEXT NOT NULL, confidence REAL NOT NULL, recognizedAt INTEGER NOT NULL)""")
            sql.execSQL("""CREATE TABLE playback_cache (id INTEGER NOT NULL PRIMARY KEY, lastSongId TEXT NOT NULL,
                lastPositionMs INTEGER NOT NULL, queueJson TEXT NOT NULL, updatedAt INTEGER NOT NULL)""")
            sql.execSQL("INSERT INTO downloaded_songs VALUES ('X','X','','old.mp3','',10,1)")
            sql.execSQL("INSERT INTO recognition_history VALUES (1,'X','X','','','','',1,1)")
            sql.execSQL("INSERT INTO playback_cache VALUES (0,'X',1,'[]',1)")
            sql.execSQL("INSERT INTO cached_feed VALUES ('fixture','[]',1)")
            sql.version = 4
        } finally {
            seed.close()
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_4_5).build()
        try {
            for (uid in listOf("A", "B")) {
                assertNull(db.downloadedSongDao().owned(uid, "X"))
                assertNull(db.playbackCacheDao().getCache(uid))
                assertTrue(db.recognitionHistoryDao().getRecent(uid).isEmpty())
            }
            for (table in listOf("legacy_downloads", "legacy_playback_cache", "recognition_history", "cached_feed")) {
                db.openHelper.readableDatabase.query("SELECT * FROM $table").use { assertEquals(1, it.count) }
            }
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun recognitionAndPlaybackAreScoped() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val history = db.recognitionHistoryDao()
            val queue = db.playbackCacheDao()
            for (uid in listOf("A", "B")) {
                history.insert(ntu.ntth.grandsoniq.core.database.entity.RecognitionHistoryEntity(
                    songId = uid, title = uid, artistName = "", coverUrl = "", audioUrl = "",
                    matchSource = "", confidence = 1f, recognizedAt = if (uid == "B") 2 else 1, userId = uid
                ))
                queue.saveCache(ntu.ntth.grandsoniq.core.database.entity.PlaybackCacheEntity(
                    userId = uid, lastSongId = uid, lastPositionMs = 0, queueJson = "[]", updatedAt = 1
                ))
            }
            val a = history.getRecent("A", 1).single()
            assertEquals("A", a.songId)
            history.deleteById("B", a.id)
            history.clearAll("B")
            queue.clear("B")
            assertEquals(a, history.getRecent("A").single())
            assertTrue(history.getRecent("B").isEmpty())
            assertEquals("A", queue.getCache("A")?.lastSongId)
            assertNull(queue.getCache("B"))
        } finally {
            db.close()
        }
    }

    @Test fun ownershipTimeAndCleanupAreIndependent() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val dao = db.downloadedSongDao()
            val row = DownloadedSongEntity("X", "Title", "", "x.gsa", "", 150, 1, "v", "key", 150)
            dao.upsert(row)
            dao.grant(DownloadOwner("A", "X", "v", 10))
            assertNull(dao.owned("B", "X"))
            assertTrue(dao.observeAll("B").first().isEmpty())
            dao.grant(DownloadOwner("B", "X", "v", 20))
            assertEquals(10L, dao.owned("A", "X")?.downloadedAt)
            assertEquals(20L, dao.owned("B", "X")?.downloadedAt)
            dao.revoke("B", "X")
            assertEquals(0, dao.forgetUnused("X", "v"))
            assertNotNull(dao.owned("A", "X"))
            dao.revoke("A", "X")
            assertEquals(1, dao.forgetUnused("X", "v"))
        } finally {
            db.close()
        }
    }
}
