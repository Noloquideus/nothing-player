package dev.noloquideus.nothingplayer.data

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.noloquideus.nothingplayer.data.LibraryDoctorPolicy.AudioStatus
import dev.noloquideus.nothingplayer.model.Track
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(AndroidJUnit4::class)
class LibraryDoctorScanTest {
    @Test fun scansRealFilesWithoutWrites() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val valid = File.createTempFile("doctor-", ".wav", context.cacheDir)
        val copy = File.createTempFile("doctor-", ".wav", context.cacheDir)
        val bad = File.createTempFile("doctor-", ".wav", context.cacheDir)
        val missing = File.createTempFile("doctor-", ".wav", context.cacheDir)
        try {
            writeWave(valid)
            copy.writeBytes(valid.readBytes())
            bad.writeText("not audio")
            assertTrue(missing.delete())
            val before = valid.readBytes()
            val tracks = listOf(valid, copy, bad, missing).map { file ->
                Track(uri = Uri.fromFile(file).toString(), title = "Fixture", artist = "Fixture", durationMs = 3000L)
            } + Track("nothingplayer://metadata/fixture", "Metadata entry", "Fixture", 0, isAvailable = false)
            val result = LibraryDoctorScanner(context).scan(tracks)
            assertEquals(AudioStatus.READABLE, result[0].status)
            assertEquals(AudioStatus.READABLE, result[1].status)
            assertEquals(result[0].hash, result[1].hash)
            assertEquals(AudioStatus.UNREADABLE, result[2].status)
            assertEquals(AudioStatus.INACCESSIBLE, result[3].status)
            assertEquals(AudioStatus.NO_LOCAL_AUDIO, result[4].status)
            assertEquals(1, LibraryDoctorPolicy.exactDuplicates(result).size)
            assertArrayEquals(before, valid.readBytes())
            assertArrayEquals(before, copy.readBytes())
        } finally {
            listOf(valid, copy, bad, missing).forEach { it.delete() }
        }
    }

    @Test fun batchKeepsPhysicalAudioAndProtectedEntriesAndSupportsRestore() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val artwork = DefaultArtworkRepository()
        val files = AndroidTrackFileManager(context, artwork)
        val dependencies = TrackRepositoryDependencies(database, database.trackDao(), database.artistDao(),
            database.trackArtistDao(), database.trackAudioVariantDao(), database.albumDao(),
            database.listeningDayDao(), database.listeningSessionDao(), artwork, files, files, files,
            RoomArtistRepository(database.artistDao(), database.trackArtistDao()), DefaultTrackLyricsRepository())
        val repository = TrackRepository(context, database.trackDao(), dependencies)
        val audio = File.createTempFile("doctor-duplicate-", ".wav", context.cacheDir)
        try {
            writeWave(audio)
            val original = audio.readBytes()
            val dao = database.trackDao()
            val rows = listOf("keep", "remove", "album", "versions").mapIndexed { index, id ->
                TrackEntity(uri = "nothingplayer://doctor/$id", title = if (index == 0) "  Fixture  " else "Fixture", artist = "Fixture artist", durationMs = 3000,
                    artwork = null, isAvailable = true, importedAt = index.toLong(), localFilePath = audio.absolutePath, playCount = if (index == 0) 10 else 1,
                    lyrics = "existing lyrics", lyricsSource = "MANUAL", lyricsUpdatedAt = 42L)
            }
            rows.forEach { dao.upsert(it) }
            val albumId = database.albumDao().insertAlbum(AlbumEntity(title = "Doctor fixture album"))
            database.albumDao().insertTrack(AlbumTrackEntity(albumId, rows[2].uri, 0))
            repeat(2) { index -> database.trackAudioVariantDao().insert(TrackAudioVariant(trackUri = rows[3].uri, label = "Version $index", sourceType = "DEVICE", sourceUrl = null, localFilePath = audio.absolutePath, durationMs = 3000L, audioHash = null, addedAt = index.toLong())) }
            val scanner = LibraryDoctorScanner(context)
            val probes = scanner.scan(rows.map(TrackEntity::asExternalModel))
            val groups = LibraryDoctorPolicy.exactDuplicates(probes)
            assertEquals(1, groups.size)
            val result = repository.doctorRemoveDuplicates(groups)
            assertEquals(1, result.changed)
            assertEquals(2, result.skipped)
            assertNull(dao.getByUri(rows[0].uri)?.deletedAt)
            assertNotNull(dao.getByUri(rows[1].uri)?.deletedAt)
            assertNull(dao.getByUri(rows[2].uri)?.deletedAt)
            assertNull(dao.getByUri(rows[3].uri)?.deletedAt)
            assertTrue(repository.restore(rows[1].uri))
            assertNull(dao.getByUri(rows[1].uri)?.deletedAt)
            val fix = LibraryDoctorPolicy.tagFix(probes.first())!!
            val tagsResult = repository.doctorRepairTags(listOf(fix))
            assertEquals(1, tagsResult.changed)
            val updated = dao.getByUri(rows[0].uri)!!
            assertEquals("Fixture", updated.title)
            assertEquals("existing lyrics", updated.lyrics)
            assertEquals("MANUAL", updated.lyricsSource)
            assertEquals(42L, updated.lyricsUpdatedAt)
            assertArrayEquals(original, audio.readBytes())
        } finally {
            audio.delete()
            database.close()
        }
    }

    private fun writeWave(file: File) {
        val rate = 8000
        val frames = rate * 3
        val buffer = ByteBuffer.allocate(44 + frames * 2).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray()).putInt(36 + frames * 2).put("WAVEfmt ".toByteArray())
            .putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2)
            .putShort(2).putShort(16).put("data".toByteArray()).putInt(frames * 2)
        repeat(frames) { buffer.putShort((it % 1024).toShort()) }
        file.writeBytes(buffer.array())
    }

}
