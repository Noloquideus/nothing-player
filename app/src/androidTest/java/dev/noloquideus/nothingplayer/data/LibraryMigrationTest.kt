package dev.noloquideus.nothingplayer.data

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class LibraryMigrationTest {
    @Test fun migration15To16PreservesTracksLyricsAndAlbumMembership() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "migration-${UUID.randomUUID()}.db"
        val schema = instrumentation.context.assets.open("dev.noloquideus.nothingplayer.data.AppDatabase/15.json")
            .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        val uri = "file:///test/music/fixture.mp3"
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
                db.execSQL("INSERT INTO tracks(uri,title,artist,durationMs,isAvailable,importedAt,lyrics,lyricsLrc,localFilePath) VALUES(?,?,?,?,?,?,?,?,?)",
                    arrayOf(uri, "Fixture", "Artist", 1000, 1, 1, "Saved", "[00:01.00] Saved", "/test/music/fixture.mp3"))
                db.execSQL("INSERT INTO albums(id,title,createdAt) VALUES(1,'Album',1)")
                db.execSQL("INSERT INTO album_tracks(albumId,trackUri,sortOrder) VALUES(1,?,0)", arrayOf(uri))
                db.version = 15
            }
            val migrated = Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(*AppDatabase.ALL_MIGRATIONS).build()
            try {
                val track = migrated.trackDao().getByUri(uri)!!
                assertEquals("Saved", track.lyrics)
                assertEquals("[00:01.00] Saved", track.lyricsLrc)
                assertEquals("/test/music/fixture.mp3", track.localFilePath)
                assertEquals(uri, migrated.albumDao().tracksInAlbum(1).single().trackUri)
            } finally { migrated.close() }
        } finally { context.deleteDatabase(name) }
    }
}
