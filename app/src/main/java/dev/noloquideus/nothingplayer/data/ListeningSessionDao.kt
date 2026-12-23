package dev.noloquideus.nothingplayer.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ListeningSessionDao {
    @Query("DELETE FROM listening_sessions")
    suspend fun clear()

    @Insert
    suspend fun insert(session: ListeningSessionEntity)

    @Query("SELECT * FROM listening_sessions ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<ListeningSessionEntity>>
}
