package dev.noloquideus.nothingplayer.remote

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ImportedLibraryTest {
    private fun parse(provider: ImportProvider, name: String, text: String) =
        ImportedLibraryParser.parse(provider, name, text.byteInputStream())

    @Test fun spotifyExportPreservesOrderAndDuplicatesAndOriginalLinks() {
        val json = """{"playlists":[{"name":"Morning","items":[
          {"track":{"trackName":"First","artistName":"Artist","albumName":"Album","trackUri":"spotify:track:0123456789ABCDEFGHIJKL"}},
          {"track":{"trackName":"Second","artistName":"B"}},
          {"track":{"trackName":"First","artistName":"Artist"}}
        ]}]}"""
        val playlist = parse(ImportProvider.SPOTIFY, "Playlist1.json", json).single()
        assertEquals("Morning", playlist.name)
        assertEquals(listOf("First", "Second", "First"), playlist.songs.map { it.title })
        assertEquals("https://open.spotify.com/track/0123456789ABCDEFGHIJKL", playlist.songs.first().originalUrl(playlist.provider))
        assertEquals(playlist.id, parse(ImportProvider.SPOTIFY, "Playlist2.json", json).single().id)
        assertTrue(playlist.songs.all { it.match == null })
    }

    @Test fun spotifyZipReadsOnlyPlaylistAndSavedLibraryFiles() {
        val stream = ByteArrayOutputStream()
        ZipOutputStream(stream).use { zip ->
            fun entry(name: String, body: String) { zip.putNextEntry(ZipEntry(name)); zip.write(body.toByteArray()); zip.closeEntry() }
            entry("My Data/YourLibrary.json", """{"tracks":[{"track":"Saved","artist":"Artist","album":"Album"}]}""")
            entry("My Data/StreamingHistory0.json", """{"tracks":[{"track":"Private history"}]}""")
        }
        val lib = ImportedLibraryParser.parse(ImportProvider.SPOTIFY, "account.zip", stream.toByteArray().inputStream())
        assertEquals(listOf("Liked songs"), lib.map { it.name })
        assertEquals(listOf("Saved"), lib.single().songs.map { it.title })
    }

    @Test fun applePlistImportsWholeLibraryAndReferencesWithoutPaths() {
        val xml = """<?xml version="1.0"?>
          <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
          <plist version="1.0"><dict><key>Tracks</key><dict>
          <key>1</key><dict><key>Name</key><string>A &amp; B</string><key>Artist</key><string>Artist</string><key>Total Time</key><integer>123456</integer><key>Location</key><string>file:///PRIVATE/secret.mp3</string></dict>
          <key>2</key><dict><key>Name</key><string>Second</string></dict>
          </dict><key>Playlists</key><array><dict><key>Name</key><string>Mix</string><key>Playlist Items</key><array><dict><key>Track ID</key><integer>2</integer></dict><dict><key>Track ID</key><integer>1</integer></dict></array></dict></array></dict></plist>"""
        val playlists = parse(ImportProvider.APPLE, "Library.xml", xml)
        assertEquals(listOf("All library tracks", "Mix"), playlists.map { it.name })
        assertEquals(listOf("Second","A & B"), playlists.last().songs.map { it.title })
        assertEquals(123456L, playlists.last().songs.last().durationMs)
        assertFalse(playlists.toString().contains("PRIVATE"))
    }

    @Test fun unsafeXmlEntityIsRejected() {
        val text = """<!DOCTYPE plist [<!ENTITY x SYSTEM "file:///PRIVATE">]><plist><dict>&x;</dict></plist>"""
        assertThrows(IllegalArgumentException::class.java) { parse(ImportProvider.APPLE, "Library.xml", text) }
    }

    @Test fun youtubeTakeoutKeepsVideoIdsWithoutInventingMetadata() {
        val lib = parse(ImportProvider.YOUTUBE, "My Mix-videos.csv", "Video ID,Time Added\nabcDEF123_- ,2026-01-01\n")
        val song = lib.single().songs.single()
        assertEquals("My Mix", lib.single().name)
        assertEquals("", song.title)
        assertEquals("https://music.youtube.com/watch?v=abcDEF123_-", song.originalUrl(ImportProvider.YOUTUBE))
    }

    @Test fun csvSupportsQuotedTitlesAndVkExport() {
        val songs = parse(ImportProvider.VK, "VK.csv", "Название,Исполнитель,Альбом,Плейлист\n\"Title, part 2\",Artist,Album,Favorites\n").single().songs
        assertEquals("Title, part 2", songs.single().title)
        assertEquals("Artist", songs.single().artist)
        assertNull(songs.single().originalUrl(ImportProvider.VK))
    }

    @Test fun m3uNeverCopiesArbitraryUrls() {
        val songs = parse(ImportProvider.VK,"mix.m3u","#EXTM3U\n#EXTINF:120,Artist - Title\nhttps://attacker.example/file?secret=123\n").single().songs
        assertEquals("Title", songs.single().title)
        assertEquals(120000L, songs.single().durationMs)
        assertFalse(songs.toString().contains("secret"))
    }

    @Test fun exactMatcherRejectsWrongArtistAmbiguityAndDuration() {
        val song = ImportedSong("Song!", "The Artist", durationMs = 180000)
        fun track(id: String, artist: String, duration: Long = 180000) = RemoteTrack(id, "audius", "Song", artist, durationMs = duration, streamUrl = "https://example.test/stream")
        val good = track("good", "THE ARTIST")
        assertEquals(good, exactMatch(song, listOf(good, track("other", "Other Artist"))))
        assertNull(exactMatch(song, listOf(track("other", "Other Artist"))))
        assertNull(exactMatch(song, listOf(good, track("different", "The Artist"))))
        assertNull(exactMatch(song, listOf(track("long", "The Artist", 300000))))
    }

    @Test fun pkceAndYoutubePlaylistIdAreStrict() {
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", pkceChallenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
        assertEquals("PL1234567890", LibraryImportClient.parsePlaylistId("https://music.youtube.com/playlist?list=PL1234567890"))
        assertNull(LibraryImportClient.parsePlaylistId("https://example.com/playlist?list=PL1234567890"))
    }
    @Test fun persistedTrackKeysNeverStoreCredentialBearingUrls() {
        val url = "https://server.example/track?token=private"
        val digest = remoteTrackKey(url)
        assertEquals(64, digest.length)
        assertEquals(digest, remoteTrackKey(url))
        assertFalse(digest.contains("private"))
        assertNotEquals(digest, remoteTrackKey(url + "different"))
    }
}
