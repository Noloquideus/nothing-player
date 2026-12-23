package dev.noloquideus.nothingplayer.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ListeningDayDao {
    @Query("DELETE FROM listening_days")
    suspend fun clear()

    @Query("SELECT * FROM listening_days ORDER BY day DESC")
    fun observeAll(): Flow<List<ListeningDayEntity>>

    @Query("SELECT * FROM listening_days")
    suspend fun getAll(): List<ListeningDayEntity>

    @Query("SELECT * FROM listening_days WHERE day = :day")
    suspend fun getForDay(day: Long): List<ListeningDayEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(row: ListeningDayEntity)

    @Query("UPDATE listening_days SET playCount = playCount + 1, title = :title, artist = :artist WHERE day = :day AND trackUri = :uri")
    suspend fun incrementPlay(day: Long, uri: String, title: String, artist: String)

    @Query("UPDATE listening_days SET playedMs = playedMs + :deltaMs, title = :title, artist = :artist WHERE day = :day AND trackUri = :uri")
    suspend fun incrementTime(day: Long, uri: String, deltaMs: Long, title: String, artist: String)

    @Transaction
    suspend fun recordStart(day: Long, uri: String, title: String, artist: String) {
        insertIfMissing(ListeningDayEntity(day, uri, title, artist))
        incrementPlay(day, uri, title, artist)
    }

    @Transaction
    suspend fun recordTime(day: Long, uri: String, deltaMs: Long, title: String, artist: String) {
        insertIfMissing(ListeningDayEntity(day, uri, title, artist))
        incrementTime(day, uri, deltaMs, title, artist)
    }
}
