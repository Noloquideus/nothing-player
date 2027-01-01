package dev.noloquideus.nothingplayer.desktop

import java.io.File
import java.nio.file.Files
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopLinkVariantTest {
    @Test fun attachesNewFileAndKeepsOriginalWithoutFetchingNetwork() = runBlocking {
        assumeTrue(runCatching { File(DesktopRuntime.tool("ffprobe")).isFile }.getOrDefault(false))
        val root = Files.createTempDirectory("nothing-link-variant-test").toFile()
        try {
            LibraryStore(root).use { store ->
                val original = silence(File(root, "original.wav"), 8_000)
                val track = DesktopTrack("fixture", original.absolutePath, "Fixture", "Test", durationMs = 1000)
                store.add(listOf(track))
                val source = "https://example.invalid/fixture.wav"
                val download: suspend (String, File, (Int?) -> Unit) -> File = { _, directory, _ ->
                    silence(File(directory, "source.wav"), 16_000)
                }
                val updated = MetadataServices.directAudioVariant(source, track.id, store, {}, download)
                assertEquals(track.id, updated.id)
                assertEquals(track.title, updated.title)
                assertEquals(2, updated.variants.size)
                assertEquals(2_000L, updated.durationMs)
                assertTrue(original.isFile)
                assertTrue(File(updated.address).isFile)
                assertEquals(updated.address, store.state.value.tracks.single().address)
                assertEquals(original.absolutePath, AudioVariants.activate(updated, updated.variants.first().id).address)
                val duplicate = runCatching { MetadataServices.directAudioVariant(source, track.id, store, {}, download) }
                assertTrue(duplicate.isFailure)
                assertEquals(1, File(root, "downloads").listFiles()?.size)
                assertEquals(2, store.state.value.tracks.single().variants.size)
            }
        } finally { root.deleteRecursively() }
    }

    private fun silence(file: File, frames: Int): File {
        val format = AudioFormat(8000f, 16, 1, true, false)
        AudioInputStream(ByteArray(frames * 2).inputStream(), format, frames.toLong()).use {
            AudioSystem.write(it, AudioFileFormat.Type.WAVE, file)
        }
        return file
    }
}
