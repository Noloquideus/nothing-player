package dev.noloquideus.nothingplayer.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Actual active-playback wall time by local date and hour. Old history has no hour duration. */
@Entity(tableName = "listening_hours", primaryKeys = ["day", "hour"])
data class ListeningHourEntity(val day: Long, val hour: Int, val playedMs: Long = 0L)

@Dao
interface ListeningHourDao {
    @Query("DELETE FROM listening_hours")
    suspend fun clear()

    @Query("SELECT * FROM listening_hours ORDER BY day DESC, hour ASC")
    fun observeAll(): Flow<List<ListeningHourEntity>>

    @Query("SELECT * FROM listening_hours WHERE day = :day ORDER BY hour ASC")
    suspend fun getForDay(day: Long): List<ListeningHourEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(row: ListeningHourEntity)

    @Query("UPDATE listening_hours SET playedMs = playedMs + :deltaMs WHERE day = :day AND hour = :hour")
    suspend fun increment(day: Long, hour: Int, deltaMs: Long)

    @Transaction
    suspend fun recordTime(day: Long, hour: Int, deltaMs: Long) {
        insertIfMissing(ListeningHourEntity(day, hour))
        increment(day, hour, deltaMs)
    }
}
