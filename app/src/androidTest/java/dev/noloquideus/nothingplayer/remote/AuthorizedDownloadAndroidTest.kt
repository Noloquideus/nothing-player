package dev.noloquideus.nothingplayer.remote

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AuthorizedDownloadAndroidTest {
    @Test fun liveAuthorizedAudiusDownloadWhenRequested() = kotlinx.coroutines.runBlocking {
        org.junit.Assume.assumeTrue(androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("liveAudio") == "true")
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val directory = java.io.File(context.cacheDir, "authorized-audio-qa").apply { mkdirs() }
        try {
            val allowed = RemoteMusicRepository(context).authorizedDownload("audius", "qz2yr7Y")
            val file = dev.noloquideus.nothingplayer.download.AuthorizedAudioDownloader().download(allowed.downloadUrl, directory) {}
            assertTrue(file.length() > 1024)
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                assertTrue((retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0) > 0)
            } finally { retriever.release() }
        } finally { directory.deleteRecursively() }
    }

    @Test fun liveLyricsLookupWhenRequested() = kotlinx.coroutines.runBlocking {
        org.junit.Assume.assumeTrue(androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("liveMetadata") == "true")
        val lyrics = dev.noloquideus.nothingplayer.data.DefaultTrackLyricsRepository().lookup("Rick Astley", "Never Gonna Give You Up", 213_000)
        assertTrue("Expected at least one lyrics format", lyrics.first.isNotBlank() || lyrics.second.isNotBlank())
    }

    @Test fun requiresExplicitCreatorPermissionAndNoGate() {
        val allowed = JSONObject("""{"is_downloadable":true,"is_download_gated":false,"access":{"download":true},"download_conditions":null}""")
        assertTrue(audiusDownloadAllowed(allowed))
        allowed.put("is_download_gated", true)
        assertFalse(audiusDownloadAllowed(allowed))
        allowed.put("is_download_gated", false).put("download_conditions", JSONObject().put("type","nft"))
        assertFalse(audiusDownloadAllowed(allowed))
        assertFalse(audiusDownloadAllowed(JSONObject("""{"is_downloadable":true}""")))
        assertFalse(jamendoDownloadAllowed(JSONObject("""{"audiodownload":"https://example.com/song.mp3"}""")))
        assertTrue(jamendoDownloadAllowed(JSONObject("""{"audiodownload_allowed":true,"audiodownload":"https://example.com/song.mp3"}""")))
    }
}
