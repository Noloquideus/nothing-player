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
            database.listeningDayDao(), database.listeningSessionDao(), artwork, files, files, files,
            RoomArtistRepository(database.artistDao(), database.trackArtistDao()), DefaultTrackLyricsRepository())
        val repo = TrackRepository(context, database.trackDao(), deps)
        val audio = File(context.filesDir, "music/test-${UUID.randomUUID()}.mp3")
        audio.parentFile?.mkdirs()
        audio.writeBytes(byteArrayOf(1, 2, 3, 4))
        val uri = Uri.fromFile(audio).toString()
        val marker = "Fixture-" + UUID.randomUUID().toString().take(12)
        try {
            val row = TrackEntity(uri = uri, title = "Fixture", artist = marker,
                durationMs = 1000, artwork = null, isAvailable = true, importedAt = 1,
                localFilePath = audio.absolutePath, lyrics = "Existing", lyricsLrc = "[00:01.00] Saved")
            database.trackDao().upsert(row)
            repo.fillMissingLyrics(uri, dev.noloquideus.nothingplayer.lyrics.LyricsMatch("Fixture", "Fixture",
                dev.noloquideus.nothingplayer.lyrics.LyricsSource.LRCLIB, "New", "[00:01.00] New"))
            val preserved = database.trackDao().getByUri(uri)!!
            assertEquals(row.lyrics, preserved.lyrics)
            assertEquals(row.lyricsLrc, preserved.lyricsLrc)
            repo.remove(uri)
            assertNotNull(database.trackDao().getByUri(uri))
            assertNotNull(database.trackDao().getByUri(uri)!!.deletedAt)
            assertTrue(audio.isFile)
            assertArrayEquals(byteArrayOf(1, 2, 3, 4), audio.readBytes())
        } finally {
            // Delete only this test's uniquely named fixtures.
            val collection = android.provider.MediaStore.Downloads.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val resolver = context.contentResolver
            val publicFixtures = resolver.query(collection, arrayOf(android.provider.MediaStore.MediaColumns._ID),
                "${android.provider.MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${android.provider.MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
                arrayOf("Download/Nothing Player/", "$marker%"), null)?.use { cursor ->
                buildList { while (cursor.moveToNext()) add(android.content.ContentUris.withAppendedId(collection, cursor.getLong(0))) }
            }.orEmpty()
            publicFixtures.forEach { resolver.delete(it, null, null) }
            audio.delete()
            database.close()
        }
    }
}
