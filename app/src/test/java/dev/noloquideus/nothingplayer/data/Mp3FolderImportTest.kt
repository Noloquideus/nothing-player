package dev.noloquideus.nothingplayer.data

import org.junit.Assert.*
import org.junit.Test

class Mp3FolderImportTest {
    @Test fun acceptsMp3FilesRegardlessOfExtensionCase() {
        assertTrue(isMp3Document("Song.mp3", true))
        assertTrue(isMp3Document("Исполнитель — Песня.MP3", true))
        assertTrue(isMp3Document("mix.v2.Mp3", true))
    }

    @Test fun ignoresDirectoriesAndOtherFiles() {
        assertFalse(isMp3Document("folder.mp3", false))
        assertFalse(isMp3Document("song.mp3.tmp", true))
        assertFalse(isMp3Document("song.lrc", true))
        assertFalse(isMp3Document("song.flac", true))
        assertFalse(isMp3Document(".mp3", true))
        assertFalse(isMp3Document(null, true))
    }
}
