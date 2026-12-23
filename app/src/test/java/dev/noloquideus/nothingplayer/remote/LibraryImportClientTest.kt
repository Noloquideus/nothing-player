package dev.noloquideus.nothingplayer.remote

import org.junit.Assert.*
import org.junit.Test

class LibraryImportClientTest {
    @Test fun pkceAndYoutubePlaylistIdAreStrict() {
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", pkceChallenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
        assertEquals("PL1234567890", LibraryImportClient.parsePlaylistId("https://music.youtube.com/playlist?list=PL1234567890"))
        assertNull(LibraryImportClient.parsePlaylistId("https://example.com/playlist?list=PL1234567890"))
    }
}
