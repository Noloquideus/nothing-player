package dev.noloquideus.nothingplayer.lyrics

import android.text.Html
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Exact LyricDown override for tracks whose LRCLIB metadata is ambiguous. */
class LyricDownLyricsRepository(
    private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build(),
) {
    suspend fun fetchKizaru99Problems(): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(KIZARU_99_PROBLEMS_URL)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("LyricDown unavailable (${response.code})")
            val html = response.body?.string().orEmpty()
            val encoded = LRC_BLOCK.find(html)?.groupValues?.getOrNull(1)
                ?: error("Kizaru LRC was not found")
            val rawLrc = Html.fromHtml(encoded, Html.FROM_HTML_MODE_LEGACY)
                .toString()
                .trim()
                .takeIf(String::isNotBlank)
                ?: error("Kizaru LRC was empty")
            val parsed = LrcParser.parse(rawLrc)
            if (parsed.isEmpty()) error("Kizaru LRC has no valid timestamps")
            LrcParser.toLrc(parsed)
        }
    }

    companion object {
        const val KIZARU_99_PROBLEMS_URL =
            "https://www.lyricdown.com/lrc/kizaru-99-problems-8023089"
        private const val USER_AGENT = "NothingPlayer/0.4 (Android)"
        private val LRC_BLOCK = Regex(
            "<pre\\s+class=[\"']lrc-box[\"']\\s*>(.*?)</pre>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )

        fun isKizaru99Problems(artist: String, title: String): Boolean {
            val normalizedArtist = artist.lowercase(Locale.ROOT).replace("ё", "е")
            val normalizedTitle = title.lowercase(Locale.ROOT).replace("ё", "е")
            return normalizedArtist.contains("kizaru") &&
                normalizedTitle.replace(Regex("[^a-z0-9а-я]+"), "") == "99problems"
        }
    }
}
