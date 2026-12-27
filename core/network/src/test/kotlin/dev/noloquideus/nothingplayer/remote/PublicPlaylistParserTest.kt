package dev.noloquideus.nothingplayer.remote

import org.junit.Assert.*
import org.junit.Test

class PublicPlaylistParserTest {
    @Test fun canonicalLinksStripTrackingAndRejectOtherDestinations() {
        val spotify = "A".repeat(22)
        val youtube = "PL" + "x".repeat(32)
        assertEquals("https://open.spotify.com/playlist/$spotify",
            PublicPlaylistParser.pageUrl(ImportProvider.SPOTIFY, "https://open.spotify.com/intl-de/playlist/$spotify?si=secret").toString())
        assertEquals("https://www.youtube.com/playlist?list=$youtube",
            PublicPlaylistParser.pageUrl(ImportProvider.YOUTUBE, "https://music.youtube.com/playlist?list=$youtube&si=secret").toString())
        assertEquals("https://music.apple.com/us/playlist/test/pl.example",
            PublicPlaylistParser.pageUrl(ImportProvider.APPLE, "https://music.apple.com/us/playlist/test/pl.example?l=en#ignored").toString())
        listOf(
            ImportProvider.SPOTIFY to "http://open.spotify.com/playlist/$spotify",
            ImportProvider.SPOTIFY to "https://open.spotify.com.evil.example/playlist/$spotify",
            ImportProvider.SPOTIFY to "https://secret@open.spotify.com/playlist/$spotify",
            ImportProvider.SPOTIFY to "https://open.spotify.com:444/playlist/$spotify",
            ImportProvider.SPOTIFY to "https://open.spotify.com/track/$spotify",
            ImportProvider.YOUTUBE to "https://www.youtube.com/playlist?list=$youtube&list=$youtube",
            ImportProvider.APPLE to "https://music.apple.com/us/album/test/pl.example",
            ImportProvider.VK to "https://vk.com"
        ).forEach { (provider, link) ->
            assertThrows(IllegalArgumentException::class.java) { PublicPlaylistParser.pageUrl(provider, link) }
        }
    }

    @Test fun spotifyImportsOnlyPublicPlaylistRowsAndPreservesDuplicates() {
        val a = "A".repeat(22); val b = "B".repeat(22)
        val html = """
            <script type="application/ld+json">{"@type":"MusicPlaylist","name":"Fixture"}</script>
            <div data-testid="playlist-entity-view">
              <div data-testid="track-row"><a href="/track/$a">One &amp; two</a><a data-testid="internal-artist-link" href="/artist/A">Artist A</a></div>
              <div data-testid="track-row"><a href="/track/$b">Second</a><a href="/artist/B">Artist B</a></div>
              <div data-testid="track-row"><a href="/track/$a">One &amp; two</a><a href="/artist/A">Artist A</a></div>
              <div data-testid="track-row"><a href="/episode/$a">Podcast</a></div>
              <div data-testid="track-row"><a href="/track/$a?token=secret">Invalid</a></div>
            </div>
            <div data-testid="track-row"><a href="/track/$b">Unrelated recommendation</a></div>
        """.trimIndent()
        val playlist = PublicPlaylistParser.parse(ImportProvider.SPOTIFY, html)
        assertEquals("Fixture", playlist.name)
        assertEquals(listOf("One & two", "Second", "One & two"), playlist.songs.map { it.title })
        assertEquals(listOf("Artist A", "Artist B", "Artist A"), playlist.songs.map { it.artist })
        assertEquals("https://open.spotify.com/track/$a", playlist.songs.first().originalUrl(ImportProvider.SPOTIFY))
    }

    @Test fun appleImportsSchemaTracksAndPublicArtistMetadataOnly() {
        val html = """
          <script type="application/ld+json">{"@type":"MusicPlaylist","name":"Fixture","track":[
            {"@type":"MusicRecording","name":"One","url":"https://music.apple.com/us/song/one/123","duration":"PT3M14S","audio":{"contentUrl":"https://cdn.invalid/protected"}},
            {"@type":"MusicRecording","name":"Two","url":"https://music.apple.com/us/song/two/456","duration":"PT1M"},
            {"@type":"MusicRecording","name":"Wrong","url":"https://evil.example/123"}
          ]}</script>
          <script type="application/json" id="serialized-server-data">{"data":[{"id":"track-lockup - pl.example - 123","title":"One","trackNumber":null,"artistName":"Artist A","playAction":{"url":"https://cdn.invalid/protected"}},{"id":"456","title":"Two","trackNumber":2,"artistName":"Artist B"},{"id":"789","title":"Recommendation","trackNumber":3,"artistName":"Unrelated"}]}</script>
        """.trimIndent()
        val playlist = PublicPlaylistParser.parse(ImportProvider.APPLE, html)
        assertEquals(listOf("One","Two"), playlist.songs.map { it.title })
        assertEquals(listOf("Artist A","Artist B"), playlist.songs.map { it.artist })
        assertEquals(194000L, playlist.songs.first().durationMs)
        assertEquals("https://music.apple.com/song/123", playlist.songs.first().originalUrl(ImportProvider.APPLE))
        assertTrue(playlist.songs.all { it.assets == null && it.sourceLink == null && it.downloadMatch == null })
    }

    @Test fun youtubeReadsStructuredPlaylistAndIgnoresContinuationAndRecommendations() {
        val html = """
            <script>var ytInitialData = {
              "metadata":{"playlistMetadataRenderer":{"title":"Fixture"}},
              "contents":{"playlistVideoListRenderer":{"contents":[
                 {"playlistVideoRenderer":{"videoId":"AAAAAAAAAAA","title":{"runs":[{"text":"Track {One}"}]},"shortBylineText":{"runs":[{"text":"Artist - Topic"}]},"lengthSeconds":"123"}},
                 {"playlistVideoRenderer":{"videoId":"BBBBBBBBBBB","title":{"simpleText":"Private video"},"isPlayable":false}},
                 {"continuationItemRenderer":{"continuationEndpoint":{"token":"not requested"}}},
                 {"playlistVideoRenderer":{"videoId":"CCCCCCCCCCC","title":{"simpleText":"Third"},"shortBylineText":{"simpleText":"Artist"}}}
              ]}},
              "unrelated":{"playlistVideoRenderer":{"videoId":"DDDDDDDDDDD","title":{"simpleText":"Recommendation"}}}
            }; alert("script must not execute");</script>
        """.trimIndent()
        val playlist = PublicPlaylistParser.parse(ImportProvider.YOUTUBE, html)
        assertEquals("Fixture", playlist.name)
        assertEquals(listOf("Track {One}", "Third"),playlist.songs.map { it.title })
        assertEquals("Artist", playlist.songs.first().artist)
        assertEquals(123000L, playlist.songs.first().durationMs)
    }

    @Test fun unavailablePublicPageFailsInsteadOfImportingUnrelatedContent() {
        assertThrows(IllegalArgumentException::class.java) {
            PublicPlaylistParser.parse(ImportProvider.SPOTIFY, """<div data-testid="track-row"><a href="/track/AAAAAAAAAAAAAAAAAAAAAA">Recommendation</a></div>""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            PublicPlaylistParser.parse(ImportProvider.APPLE, "<html>Sign in</html>")
        }
        assertThrows(IllegalArgumentException::class.java) {
            PublicPlaylistParser.parse(ImportProvider.YOUTUBE, "<script>var ytInitialData = {invalid};</script>")
        }
    }

    @Test fun youtubeAlsoAcceptsLocalPastedMetadataWithoutAnApiKey() {
        val songs = ImportedLibraryParser.parsePasted(ImportProvider.YOUTUBE,"Fixture","Artist - First\nOther - Second").single().songs
        assertEquals(listOf("First","Second"),songs.map { it.title })
        assertEquals(listOf("Artist","Other"),songs.map { it.artist })
    }
}
