package dev.noloquideus.nothingplayer.download

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Recognizes public SoundCloud track and official short share links for opening in
 * the browser. Never resolves the URL or downloads audio via SoundCloud's API.
 */
object SoundCloudImportUrl {
    private val hosts = setOf("soundcloud.com", "www.soundcloud.com", "m.soundcloud.com")
    private val slug = Regex("[A-Za-z0-9_-]+")
    private val reservedAccounts = setOf(
        "discover", "search", "stream", "charts", "you", "settings", "upload",
        "pages", "terms-of-use", "privacy", "login", "signup", "groups", "stations", "connect",
    )
    private val reservedTracks = setOf(
        "sets", "likes", "tracks", "reposts", "albums", "popular-tracks", "followers", "following",
    )
    const val MANUAL_DOWNLOAD_MESSAGE =
        "Open SoundCloud and use the creator's Download file button, then import the downloaded file."

    fun parse(value: String): String? {
        val raw = value.trim()
        if (!raw.startsWith("https://", ignoreCase = true) || raw.any { it.isWhitespace() || it.isISOControl() || it == '\\' }) return null
        val url = raw.toHttpUrlOrNull() ?: return null
        if (!url.isHttps || url.port != 443 || url.username.isNotEmpty() || url.password.isNotEmpty()) return null
        val authorityAndPath = raw.substringAfter("://").substringBefore('?').substringBefore('#')
        if (authorityAndPath.substringBefore('/').contains('@')) return null
        // Reject normalization tricks, including dot segments and encoded separators.
        val rawPath = authorityAndPath.substringAfter('/', "")
        if ("/$rawPath" != url.encodedPath) return null
        if (url.queryParameterNames.any { it.equals("secret_token", ignoreCase = true) }) return null
        val parts = url.encodedPathSegments.let { if (it.lastOrNull() == "") it.dropLast(1) else it }
        if (parts.any { !slug.matches(it) }) return null
        return when {
            url.host == "on.soundcloud.com" && parts.size == 1 ->
                "https://on.soundcloud.com/${parts.single()}"
            url.host in hosts && parts.size == 2 &&
                parts[0].lowercase() !in reservedAccounts &&
                parts[1].lowercase() !in reservedTracks ->
                "https://soundcloud.com/${parts[0]}/${parts[1]}"
            else -> null
        }
    }
}
