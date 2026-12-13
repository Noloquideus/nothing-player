package dev.noloquideus.nothingplayer.data

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class LibraryProtectionTest {
    @Test fun removingLibraryEntryKeepsAudioAndFillingLyricsKeepsExistingText() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val artwork = DefaultArtworkRepository()
        val files = AndroidTrackFileManager(context, artwork)
        val deps = TrackRepositoryDependencies(database, database.trackDao(), database.artistDao(),
            database.trackArtistDao(), database.trackAudioVariantDao(), database.albumDao(),
            database.listeningDayDao(), artwork, files, files, files,
            RoomArtistRepository(database.artistDao(), database.trackArtistDao()), DefaultTrackLyricsRepository())
        val repo = TrackRepository(context, database.trackDao(), deps)
        val audio = File(context.filesDir, "music/test-${UUID.randomUUID()}.mp3")
        audio.parentFile?.mkdirs()
        audio.writeBytes(byteArrayOf(1, 2, 3, 4))
        val uri = Uri.fromFile(audio).toString()
        try {
            val row = TrackEntity(uri = uri, title = "Fixture", artist = "Fixture",
                durationMs = 1000, artwork = null, isAvailable = true, importedAt = 1,
                localFilePath = audio.absolutePath, lyrics = "Existing", lyricsLrc = "[00:01.00] Saved")
            database.trackDao().upsert(row)
            repo.fillMissingLyrics(uri, dev.noloquideus.nothingplayer.lyrics.LyricsMatch("Fixture", "Fixture",
                dev.noloquideus.nothingplayer.lyrics.LyricsSource.LRCLIB, "New", "[00:01.00] New"))
            val preserved = database.trackDao().getByUri(uri)!!
            assertEquals(row.lyrics, preserved.lyrics)
            assertEquals(row.lyricsLrc, preserved.lyricsLrc)
            repo.remove(uri)
            assertNull(database.trackDao().getByUri(uri))
            assertTrue(audio.isFile)
            assertArrayEquals(byteArrayOf(1, 2, 3, 4), audio.readBytes())
        } finally {
            // Delete only this test's own fixture.
            audio.delete()
            database.close()
        }
    }
}
