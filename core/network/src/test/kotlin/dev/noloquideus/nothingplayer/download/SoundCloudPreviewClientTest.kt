package dev.noloquideus.nothingplayer.download

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class SoundCloudPreviewClientTest {
    private val page = "https://soundcloud.com/example-artist/example-track"
    private val thumbnail = "https://i1.sndcdn.com/artworks-example-t500x500.jpg"
    private fun body(url: String = thumbnail) = """{"provider_name":"SoundCloud","title":"Example song","author_name":"Example uploader","thumbnail_url":"$url","html":"<iframe src='https://example.invalid/stream'></iframe>","stream_url":"https://example.invalid/stream"}"""

    @Test fun onlyOfficialMetadataAndArtworkAreRequested() = runBlocking {
        val calls = mutableListOf<String>()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            calls += req.url.host
            if (req.url.host == "soundcloud.com") {
                assertEquals("/oembed", req.url.encodedPath)
                assertEquals(page, req.url.queryParameter("url"))
                Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                    .body(body().toResponseBody("application/json".toMediaType())).build()
            } else {
                assertEquals(thumbnail, req.url.toString())
                Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                    .body(byteArrayOf(1,2,3).toResponseBody("image/jpeg".toMediaType())).build()
            }
        }.build()
        val preview = SoundCloudPreviewClient(http).load("$page?utm_source=share")
        assertEquals("Example song", preview.title)
        assertEquals("Example uploader", preview.author)
        assertArrayEquals(byteArrayOf(1,2,3), preview.artwork)
        assertEquals(listOf("soundcloud.com", "i1.sndcdn.com"), calls)
    }

    @Test fun unsafeOrNonImageThumbnailUrlsAreIgnored() {
        listOf("https://example.invalid/art.jpg", "https://i1.sndcdn.com.bad.invalid/art.jpg",
            "https://i1.sndcdn.com/stream.mp3", "http://i1.sndcdn.com/art.jpg",
            "https://i1.sndcdn.com/art.jpg?token=secret", "https://user@i1.sndcdn.com/art.jpg")
            .forEach { assertNull(it, SoundCloudPreviewClient.parseMetadata(body(it)).artworkUrl) }
    }

    @Test fun missingArtworkDoesNotPreventMetadata() {
        val result = SoundCloudPreviewClient.parseMetadata("""{"provider_name":"SoundCloud","title":"Example"}""")
        assertEquals("Example", result.title)
        assertNull(result.author)
        assertNull(result.artworkUrl)
    }

    @Test fun artworkHttpFailureKeepsTitle() = runBlocking {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            val metadata = req.url.host == "soundcloud.com"
            Response.Builder().request(req).protocol(Protocol.HTTP_1_1)
                .code(if (metadata) 200 else 404).message("response")
                .body((if (metadata) body() else "").toResponseBody("application/json".toMediaType())).build()
        }.build()
        val result = SoundCloudPreviewClient(http).load(page)
        assertEquals("Example song", result.title)
        assertNull(result.artwork)
    }

    @Test fun rejectsOversizedOrNonJsonResponses() = runBlocking {
        for ((content, type) in listOf("x".repeat(132 * 1024) to "application/json", body() to "audio/mpeg")) {
            val http = OkHttpClient.Builder().addInterceptor { chain ->
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                    .body(content.toResponseBody(type.toMediaType())).build()
            }.build()
            assertTrue(runCatching { SoundCloudPreviewClient(http).load(page) }.isFailure)
        }
    }
}
