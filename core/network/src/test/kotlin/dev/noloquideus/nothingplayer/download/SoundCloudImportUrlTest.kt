package dev.noloquideus.nothingplayer.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SoundCloudImportUrlTest {
    @Test fun canonicalizesOfficialPublicLinksWithoutTrackingParameters() {
        assertEquals(
            "https://soundcloud.com/example-artist/example-track",
            SoundCloudImportUrl.parse("https://www.soundcloud.com/example-artist/example-track/?utm_source=clipboard#share"),
        )
        assertEquals(
            "https://soundcloud.com/example-artist/example-track",
            SoundCloudImportUrl.parse(" https://m.soundcloud.com/example-artist/example-track "),
        )
        assertEquals(
            "https://on.soundcloud.com/example123",
            SoundCloudImportUrl.parse("https://on.soundcloud.com/example123?utm_medium=text"),
        )
    }

    @Test fun rejectsLookalikesPrivateLinksNonTrackPagesAndInsecureUrls() {
        listOf(
            "http://soundcloud.com/example/track",
            "https://soundcloud.com.bad.example/example/track",
            "https://soundcloud.com:1234/example/track",
            "https://someone@soundcloud.com/example/track",
            "https://@soundcloud.com/example/track",
            "https://soundcloud.com/example/track/s-private",
            "https://soundcloud.com/example/track?secret_token=s-private",
            "https://soundcloud.com/example/track?Secret_Token=s-private",
            "https://soundcloud.com/example",
            "https://soundcloud.com/example/sets/playlist",
            "https://soundcloud.com/example/likes",
            "https://soundcloud.com/discover/sets",
            "https://soundcloud.com/example/encoded%2Fslash",
            "https://soundcloud.com/example/../another/track",
            "https://soundcloud.com/example/%2e%2e/another/track",
            "https://soundcloud.com/example/track with spaces",
            "https://on.soundcloud.com/",
            "https://on.soundcloud.com/example/another",
            "https://api.soundcloud.com/tracks/1/download",
        ).forEach { assertNull(it, SoundCloudImportUrl.parse(it)) }
    }
}
