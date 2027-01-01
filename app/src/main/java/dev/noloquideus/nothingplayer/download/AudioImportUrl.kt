package dev.noloquideus.nothingplayer.download

/** Supported import inputs, including SoundCloud's manual browser handoff. */
object AudioImportUrl {
    fun supports(value: String): Boolean =
        YoutubeUrl.parse(value).isSuccess ||
            PublicAudioPageProvider.sourceFor(value.trim()) != null ||
            SoundCloudImportUrl.parse(value) != null
}
