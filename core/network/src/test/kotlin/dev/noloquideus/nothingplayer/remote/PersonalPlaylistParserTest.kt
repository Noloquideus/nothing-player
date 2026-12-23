package dev.noloquideus.nothingplayer.remote

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PersonalPlaylistParserTest {
    private fun parse(provider: ImportProvider, name: String, data: String) =
        ImportedLibraryParser.parse(provider, name, data.byteInputStream())

    @Test fun vkMetadataAndLocalHtml() {
        val json = """{"response":{"items":[{"id":456,"owner_id":-123,"title":"Title","artist":"Artist","duration":180,"url":"https://evil.example/stream?token=secret"}]}}"""
        val song = parse(ImportProvider.VK, "audio.json", json).single().songs.single()
        assertEquals("Artist", song.artist)
        assertEquals(180_000L, song.durationMs)
        assertEquals("https://vk.com/audio-123_456", song.originalUrl(ImportProvider.VK))
        val html = """<html><script>doNotExecute()</script><div class="audio_row"><span class="audio_row__performers">A &amp; B</span><a class="_audio_row__title_inner" href="https://vk.com/audio-123_456?secret=x">Song</a></div></html>"""
        val row = parse(ImportProvider.VK, "audios.html", html).single().songs.single()
        assertEquals("A & B", row.artist)
        assertEquals("Song", row.title)
        assertEquals("https://vk.com/audio-123_456", row.originalUrl(ImportProvider.VK))
    }

    @Test fun yandexPlaylistPreservesOrderArtistsAndPublicLink() {
        val json = """{"result":{"playlist":{"title":"List","tracks":[{"track":{"id":"55","title":"One","artists":[{"name":"A"},{"name":"B"}],"albums":[{"id":77,"title":"Album"}],"durationMs":123456}},{"track":{"id":56,"title":"Two","artists":[{"name":"C"}]}},{"track":{"id":"55","title":"One","artists":[{"name":"A"},{"name":"B"}]}}]}}}"""
        val playlist = parse(ImportProvider.YANDEX, "playlist.json", json).single()
        assertEquals("List", playlist.name)
        assertEquals(listOf("One", "Two", "One"), playlist.songs.map { it.title })
        assertEquals("A, B", playlist.songs.first().artist)
        assertEquals("Album", playlist.songs.first().album)
        assertEquals(123456L, playlist.songs.first().durationMs)
        assertEquals("https://music.yandex.ru/album/77/track/55", playlist.songs.first().originalUrl(ImportProvider.YANDEX))
    }

    @Test fun soundCloudMetadataUsesArtistAndRemovesSecrets() {
        val json = """{"collection":[{"track":{"title":"Song","metadata_artist":"Real Artist","user":{"username":"Uploader"},"duration":201000,"permalink_url":"https://soundcloud.com/uploader/song?secret_token=private","stream_url":"https://cdn.example/stream?token=secret"}}]}"""
        val song = parse(ImportProvider.SOUNDCLOUD, "likes.json", json).single().songs.single()
        assertEquals("Real Artist", song.artist)
        assertEquals(201000L, song.durationMs)
        assertEquals("https://soundcloud.com/uploader/song", song.originalUrl(ImportProvider.SOUNDCLOUD))
        assertNull(PersonalPlaylistParser.sourceLink(ImportProvider.SOUNDCLOUD,"https://soundcloud.com/uploader/song/s-private"))
        assertNull(PersonalPlaylistParser.sourceLink(ImportProvider.SOUNDCLOUD,"https://soundcloud.com.evil.example/uploader/song"))
        assertNull(PersonalPlaylistParser.sourceLink(ImportProvider.SOUNDCLOUD,"https://person:token@soundcloud.com/uploader/song"))
        assertNull(PersonalPlaylistParser.sourceLink(ImportProvider.YANDEX,"http://music.yandex.ru/album/77/track/55"))
        assertNull(PersonalPlaylistParser.sourceLink(ImportProvider.VK,"https://vk.com/audio-1_2/unsafe"))
    }

    @Test fun allThreeAcceptLocalTextAndCsvWithOriginalLinks() {
        for (provider in listOf(ImportProvider.VK, ImportProvider.YANDEX, ImportProvider.SOUNDCLOUD)) {
            val parsed = ImportedLibraryParser.parsePasted(provider,"List","Artist - Track\nArtist - Track")
            assertEquals(2, parsed.single().songs.size)
            assertEquals("Artist", parsed.single().songs.first().artist)
            assertEquals("Track", parsed.single().songs.first().title)
        }
        val csv = "Title,Artist,URL\nSong,Uploader,https://soundcloud.com/uploader/song?secret_token=secret"
        val song = parse(ImportProvider.SOUNDCLOUD,"playlist.csv",csv).single().songs.single()
        assertEquals("https://soundcloud.com/uploader/song", song.originalUrl(ImportProvider.SOUNDCLOUD))
        val txt = parse(ImportProvider.YANDEX,"playlist.txt","Artist \u2014 Song").single().songs.single()
        assertEquals("Song", txt.title)
    }

    @Test fun zipReadsOnlyMusicListsAndNeverPrivateHistory() {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            fun add(name: String, value: String) { zip.putNextEntry(ZipEntry(name)); zip.write(value.toByteArray()); zip.closeEntry() }
            add("playlists/party.json", """[{"title":"Party","artist":"A"}]""")
            add("music/listening_history.json", """[{"title":"Private","artist":"B"}]""")
            add("account.json", """[{"title":"Private account","artist":"C"}]""")
            add("messages/audio.json", """[{"title":"Private message","artist":"D"}]""")
        }
        val all = ImportedLibraryParser.parse(ImportProvider.YANDEX,"export.zip",bytes.toByteArray().inputStream())
        assertEquals(listOf("Party"), all.flatMap { it.songs }.map { it.title })
    }
}
