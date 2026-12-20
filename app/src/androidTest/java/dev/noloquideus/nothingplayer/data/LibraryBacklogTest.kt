package dev.noloquideus.nothingplayer.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID


@RunWith(AndroidJUnit4::class)
class LibraryBacklogTest {
    @Test
    fun permanentDeleteKeepsSharedManagedFileAndListeningHistory() = runBlocking {
        val env = environment()
        val audio = File(env.context.filesDir, "music/shared-${UUID.randomUUID()}.mp3")
        audio.parentFile?.mkdirs()
        audio.writeBytes(byteArrayOf(1, 2, 3, 4, 5))
        val first = "file-${UUID.randomUUID()}"
        val second = "file-${UUID.randomUUID()}"
        try {
            env.database.trackDao().upsert(track(first, audio.absolutePath, playCount = 4, playedMs = 12_000))
            env.database.trackDao().upsert(track(second, audio.absolutePath, playCount = 1, playedMs = 3_000))
            env.repo.recordPlayStart(first, day = 20_000)
            env.repo.recordPlayedMillis(first, 1_500, day = 20_000)
            env.repo.remove(first)
            assertTrue(env.repo.permanentlyDelete(first))
            assertTrue(audio.isFile)
            assertNotNull(env.database.trackDao().getByUri(second))
            assertEquals(1, env.database.listeningDayDao().getAll().count { it.trackUri == first })
            env.repo.remove(second)
            assertTrue(env.repo.permanentlyDelete(second))
            assertFalse(audio.isFile)
        } finally {
            audio.delete()
            env.database.close()
        }
    }


    @Test
    fun reimportRestoresSoftDeletedTrackWithoutDroppingPlayCount() = runBlocking {
        val env = environment()
        val wav = File(env.context.cacheDir, "reimport-${UUID.randomUUID()}.wav")
        writeSilentWav(wav)
        try {
            val imported = env.repo.importDownloaded(wav, "https://example.test/${wav.name}", "Reimport Song", "Reimport Artist", null, false)
            env.repo.recordPlayStart(imported.uri, day = 20_001)
            env.repo.remove(imported.uri)
            assertTrue(env.repo.tracks.first().none { it.uri == imported.uri })
            val restored = env.repo.importDownloaded(wav, "https://example.test/${wav.name}", "Reimport Song", "Reimport Artist", null, false)
            assertEquals(imported.uri, restored.uri)
            assertNull(env.database.trackDao().getByUri(imported.uri)?.deletedAt)
            assertEquals(1, env.database.trackDao().getByUri(imported.uri)?.playCount)
            assertTrue(env.repo.historyTracks.first().any { it.uri == imported.uri && it.playCount == 1 })
        } finally {
            env.database.trackDao().getBySourceUrlIncludingDeleted("https://example.test/${wav.name}")?.localFilePath?.let { File(it).delete() }
            wav.delete()
            env.database.close()
        }
    }


    private fun environment(): Env {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val artwork = DefaultArtworkRepository()
        val files = AndroidTrackFileManager(context, artwork)
        val deps = TrackRepositoryDependencies(
            database, database.trackDao(), database.artistDao(), database.trackArtistDao(),
            database.trackAudioVariantDao(), database.albumDao(), database.listeningDayDao(),
            database.listeningSessionDao(), artwork, files, files, files,
            RoomArtistRepository(database.artistDao(), database.trackArtistDao()), DefaultTrackLyricsRepository(),
        )
        return Env(context, database, TrackRepository(context, database.trackDao(), deps))
    }


    private fun track(uri: String, path: String, playCount: Int, playedMs: Long) = TrackEntity(
        uri = uri,
        title = uri,
        artist = "Fixture",
        durationMs = 1_000,
        artwork = null,
        isAvailable = true,
        importedAt = 1,
        localFilePath = path,
        playCount = playCount,
        totalPlayedMs = playedMs,
    )


    private fun writeSilentWav(file: File) {
        val sampleRate = 8_000
        val samples = sampleRate / 5
        val dataSize = samples * 2
        val header = ByteArray(44)
        fun writeString(offset: Int, value: String) { value.forEachIndexed { index, char -> header[offset + index] = char.code.toByte() } }
        fun writeInt(offset: Int, value: Int) {
            header[offset] = (value and 0xff).toByte()
            header[offset + 1] = (value shr 8 and 0xff).toByte()
            header[offset + 2] = (value shr 16 and 0xff).toByte()
            header[offset + 3] = (value shr 24 and 0xff).toByte()
        }
        fun writeShort(offset: Int, value: Int) {
            header[offset] = (value and 0xff).toByte()
            header[offset + 1] = (value shr 8 and 0xff).toByte()
        }
        writeString(0, "RIFF")
        writeInt(4, 36 + dataSize)
        writeString(8, "WAVE")
        writeString(12, "fmt ")
        writeInt(16, 16)
        writeShort(20, 1)
        writeShort(22, 1)
        writeInt(24, sampleRate)
        writeInt(28, sampleRate * 2)
        writeShort(32, 2)
        writeShort(34, 16)
        writeString(36, "data")
        writeInt(40, dataSize)
        file.writeBytes(header + ByteArray(dataSize))
    }


    private data class Env(
        val context: android.content.Context,
        val database: AppDatabase,
        val repo: TrackRepository,
    )
}
