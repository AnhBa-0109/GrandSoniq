package ntu.ntth.grandsoniq.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import ntu.ntth.grandsoniq.core.database.entity.DownloadOwner
import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity

private const val OWNED = """
    SELECT d.songId, d.title, d.artistName, d.localAudioPath, d.localCoverPath,
           d.fileSizeBytes, o.savedAt AS downloadedAt, d.version, d.keyId, d.audioBytes
    FROM downloaded_songs d JOIN download_owners o
    ON d.songId = o.songId AND d.version = o.version WHERE o.userId = :uid
"""

@Dao
interface DownloadedSongDao {
    @Query(OWNED + " ORDER BY o.savedAt DESC")
    fun observeAll(uid: String): Flow<List<DownloadedSongEntity>>

    @Query(OWNED + " AND d.songId = :songId")
    suspend fun owned(uid: String, songId: String): DownloadedSongEntity?

    @Query("SELECT songId FROM download_owners WHERE userId = :uid")
    suspend fun ids(uid: String): List<String>

    @Query("SELECT * FROM downloaded_songs WHERE songId = :songId AND version = :version")
    suspend fun findFile(songId: String, version: String): DownloadedSongEntity?

    @Query("SELECT * FROM downloaded_songs")
    suspend fun storedFiles(): List<DownloadedSongEntity>

    @Upsert
    suspend fun upsert(item: DownloadedSongEntity)

    @Upsert
    suspend fun grant(owner: DownloadOwner)

    @Query("DELETE FROM download_owners WHERE userId = :uid AND songId = :songId")
    suspend fun revoke(uid: String, songId: String)

    @Query("""DELETE FROM downloaded_songs WHERE songId = :songId AND version = :version
        AND NOT EXISTS (SELECT 1 FROM download_owners WHERE songId = :songId AND version = :version)""")
    suspend fun forgetUnused(songId: String, version: String): Int
}
