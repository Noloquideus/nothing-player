package dev.noloquideus.nothingplayer.download

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioImportUrlTest {
    @Test fun recognizesExistingProvidersAndSoundCloudBrowserHandoff() {
        listOf(
            "https://www.youtube.com/watch?v=abcdefghijk",
            " https://mp3party.net/music/123 ",
            "https://muzofond.fm/track/123",
            "https://music.hitmo.net/track/123",
            "https://soundcloud.com/example-artist/example-track",
            "https://on.soundcloud.com/example123",
        ).forEach { assertTrue(it, AudioImportUrl.supports(it)) }
    }

    @Test fun rejectsUnsupportedHostsAndNonPublicSoundCloudLinks() {
        listOf(
            "",
            "https://www.example.org/example.mp3",
            "https://soundcloud.com/example/track?secret_token=s-example",
            "https://soundcloud.com/example/sets/playlist",
            "https://on.soundcloud.com.bad.example/example",
        ).forEach { assertFalse(it, AudioImportUrl.supports(it)) }
    }
}
