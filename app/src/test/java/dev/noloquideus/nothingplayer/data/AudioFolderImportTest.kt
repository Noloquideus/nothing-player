package dev.noloquideus.nothingplayer.data

import org.junit.Assert.*
import org.junit.Test

class AudioFolderImportTest {
    @Test fun acceptsMp3FilesRegardlessOfExtensionCase() {
        assertTrue(isAudioDocument("Song.mp3", true))
        assertTrue(isAudioDocument("Исполнитель — Песня.MP3", true))
        assertTrue(isAudioDocument("mix.v2.Mp3", true))
    }

    @Test fun acceptsSupportedAudioFormats() {
        listOf("mp3", "m4a", "aac", "ogg", "opus", "flac", "wav").forEach { extension ->
            assertTrue(isAudioDocument("Track.$extension", true))
            assertTrue(isAudioDocument("Track.${extension.uppercase()}", true))
        }
        assertTrue(isAudioDocument("Artist - Track.m4a", true))
        assertTrue(isAudioDocument("\u0410\u0440\u0442\u0438\u0441\u0442 - \u0422\u0440\u0435\u043a.m4a", true))
    }

    @Test fun ignoresDirectoriesAndOtherFiles() {
        assertFalse(isAudioDocument("folder.mp3", false))
        assertFalse(isAudioDocument("song.mp3.tmp", true))
        assertFalse(isAudioDocument("song.lrc", true))
        assertFalse(isAudioDocument("song.jpg", true))
        assertFalse(isAudioDocument("song.m4a.tmp", true))
        assertFalse(isAudioDocument("song", true))
        assertFalse(isAudioDocument(".m4a", true))
        assertFalse(isAudioDocument(".mp3", true))
        assertFalse(isAudioDocument(null, true))
    }
}
