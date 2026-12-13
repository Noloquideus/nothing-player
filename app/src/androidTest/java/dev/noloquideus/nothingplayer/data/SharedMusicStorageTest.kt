package dev.noloquideus.nothingplayer.data

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class SharedMusicStorageTest {
    @Test fun audioAndLyricsRemainReadableWithoutTheTemporaryFile() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val resolver = context.contentResolver
        val storage = LibraryProtection(context)
        val marker = "Fixture-" + UUID.randomUUID().toString().take(12)
        val temp = File.createTempFile("shared-audio-test-", ".mp3", context.cacheDir)
        val bytes = ByteArray(4096) { (it % 127).toByte() }
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        fun files(): Map<Uri, String> = resolver.query(collection,
            arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
            arrayOf("Download/Nothing Player/", "$marker%"), null)?.use { cursor ->
            buildMap {
                while (cursor.moveToNext()) put(ContentUris.withAppendedId(collection, cursor.getLong(0)), cursor.getString(1))
            }
        }.orEmpty()
        try {
            // Byte-level storage test; decoder validation is exercised separately.
            temp.writeBytes(bytes)
            val hash = storage.hash(Uri.fromFile(temp))
            val audio = storage.saveAudio(temp, "Title", marker)
            assertEquals(audio, storage.saveAudio(temp, "Title", marker))
            assertTrue(temp.delete())
            assertArrayEquals(bytes, resolver.openInputStream(audio)!!.use { it.readBytes() })
            assertEquals(audio, audioLocationUri("legacy-track-id", audio.toString()))
            val row = TrackEntity(uri = audio.toString(), title = "Title", artist = marker,
                durationMs = 1000, artwork = null, isAvailable = true, importedAt = 1,
                localFilePath = audio.toString(), audioHash = hash, lyrics = "Первый текст", lyricsLrc = "[00:01.00] Первый текст")
            storage.saveLyrics(row)
            storage.saveLyrics(row)
            val first = files()
            assertEquals(3, first.size)
            assertTrue(first.values.any { it.endsWith(".mp3") })
            assertTrue(first.values.any { it.endsWith(".lrc") })
            assertTrue(first.values.any { it.endsWith(".txt") })
            val oldLrc = first.entries.single { it.value.endsWith(".lrc") }.key
            storage.saveLyrics(row.copy(lyricsLrc = "[00:02.00] Второй текст"))
            assertEquals("[00:01.00] Первый текст", storage.readLocalText(oldLrc))
            assertEquals(2, files().values.count { it.endsWith(".lrc") })
        } finally {
            temp.delete()
            // Remove only this test's unique, newly created public fixtures.
            files().keys.forEach { resolver.delete(it, null, null) }
        }
    }

    @Test fun legacyFilePathAndImportedDocumentStillResolve() {
        assertEquals("file:///data/local/test.mp3", audioLocationUri("id", "/data/local/test.mp3").toString())
        val document = "content://example/document/42"
        assertEquals(document, audioLocationUri(document, null).toString())
    }
}
