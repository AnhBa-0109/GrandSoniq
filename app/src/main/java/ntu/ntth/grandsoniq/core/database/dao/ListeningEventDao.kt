package ntu.ntth.grandsoniq.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ntu.ntth.grandsoniq.core.database.entity.ListeningEventEntity

@Dao
interface ListeningEventDao {

    @Insert
    suspend fun insert(event: ListeningEventEntity): Long

    @Query("UPDATE listening_events SET listenedMs = listenedMs + :deltaMs WHERE id = :id AND userId = :uid")
    suspend fun addListeningMs(uid: String, id: Long, deltaMs: Long)

    @Query(
        "SELECT * FROM listening_events " +
            "WHERE userId = :userId AND playedAt >= :sinceMs " +
            "ORDER BY playedAt DESC"
    )
    fun observeSince(userId: String, sinceMs: Long): Flow<List<ListeningEventEntity>>

    @Query(
        "SELECT * FROM listening_events " +
            "WHERE userId = :userId AND playedAt >= :sinceMs " +
            "ORDER BY playedAt DESC"
    )
    suspend fun getSince(userId: String, sinceMs: Long): List<ListeningEventEntity>

    @Query("DELETE FROM listening_events WHERE userId = :userId")
    suspend fun clearForUser(userId: String)
}
