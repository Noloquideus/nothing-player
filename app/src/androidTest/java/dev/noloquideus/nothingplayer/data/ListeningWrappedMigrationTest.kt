package dev.noloquideus.nothingplayer.data

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ListeningWrappedMigrationTest {
    @Test fun migration22To23RetainsHistoryAndRecordsHourlyDurations() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "listening-migration-${UUID.randomUUID()}.db"
        val schema = instrumentation.context.assets.open("dev.noloquideus.nothingplayer.data.AppDatabase/22.json")
            .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        val uri = "file:///test/listening.mp3"
        try {
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                val entities = schema.getJSONArray("entities")
                for (i in 0 until entities.length()) {
                    val entity = entities.getJSONObject(i)
                    val table = entity.getString("tableName")
                    db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                    val indices = entity.optJSONArray("indices")
                    if (indices != null) for (j in 0 until indices.length()) {
                        db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                    }
                }
                val setup = schema.getJSONArray("setupQueries")
                for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
                db.execSQL("INSERT INTO tracks(uri,title,artist,durationMs,isAvailable,importedAt,playCount,totalPlayedMs,lastPlayedAt) VALUES(?,?,?,?,?,?,?,?,?)", arrayOf(uri, "Fixture", "Artist", 10000, 1, 1, 2, 5000, 1000))
                db.execSQL("INSERT INTO listening_days(day,trackUri,title,artist,playedMs,playCount) VALUES(?,?,?,?,?,?)", arrayOf(1, uri, "Fixture", "Artist", 5000, 2))
                db.execSQL("INSERT INTO listening_sessions(startedAt,weekday,hourOfDay,trackUri,title,artist) VALUES(?,?,?,?,?,?)", arrayOf(1000, 4, 0, uri, "Fixture", "Artist"))
                db.version = 22
            }
            val migrated = Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(*AppDatabase.ALL_MIGRATIONS).build()
            try {
                assertEquals(5000L, migrated.listeningDayDao().observeAll().first().single().playedMs)
                assertEquals(uri, migrated.listeningSessionDao().observeAll().first().single().trackUri)
                assertTrue(migrated.listeningHourDao().observeAll().first().isEmpty())
                migrated.listeningHourDao().recordTime(1, 5, 1200)
                migrated.listeningHourDao().recordTime(1, 5, 800)
                assertEquals(2000L, migrated.listeningHourDao().observeAll().first().single().playedMs)
                migrated.listeningHourDao().clear()
                migrated.listeningDayDao().clear()
                migrated.listeningSessionDao().clear()
                migrated.trackDao().clearListeningCounters()
                assertTrue(migrated.listeningHourDao().observeAll().first().isEmpty())
                assertTrue(migrated.listeningDayDao().observeAll().first().isEmpty())
                assertTrue(migrated.listeningSessionDao().observeAll().first().isEmpty())
                val track = migrated.trackDao().getByUri(uri)!!
                assertEquals("Fixture", track.title)
                assertEquals(0L, track.totalPlayedMs)
                assertEquals(0, track.playCount)
                assertNull(track.lastPlayedAt)
            } finally { migrated.close() }
        } finally { context.deleteDatabase(name) }
    }
}
