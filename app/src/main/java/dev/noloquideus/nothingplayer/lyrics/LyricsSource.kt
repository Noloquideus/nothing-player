package dev.noloquideus.nothingplayer.lyrics

import android.content.Context

enum class LyricsSource(
    val title: String,
    val subtitle: String,
    val glyph: String,
    val implemented: Boolean = false,
) {
    AUTO("Auto", "Nothing Player will try to find the best lyrics on its own", "ϟ", true),
    VK("VK", "Official synced lyrics from labels", "VK"),
    GENIUS("Genius", "Plain lyrics (availability depends on Genius)", "◎", true),
    LRCLIB("LrcLib", "Synced lyrics from the community database", "+", true),
    LRC_RED("lrc.red", "Community synced lyrics", "Tt", true),
    NETEASE("NetEase Cloud Music", "Lyrics with timestamps", "▶", true),
    MUSIXMATCH("Musixmatch", "Official API · personal key · access depends on the plan", "Tt", true),
    TXTSONG("TxtSong", "Plain song lyrics", "Tt", true),
    LYRICSTRANSLATE("LyricsTranslate", "Original lyrics and translations", "文", true),
}

enum class LrcGenerationMethod(val title: String, val subtitle: String) {
    GROQ("Groq", "Cloud · your API key · precise segments"),
    WHISPER_CPP("Whisper.cpp", "Offline · the model stays on the phone"),
}

class LrcGenerationSettings(context: Context) {
    private val preferences = context.getSharedPreferences("lrc_generation", Context.MODE_PRIVATE)

    fun selected(): LrcGenerationMethod = preferences.getString(KEY_METHOD, LrcGenerationMethod.GROQ.name)
        ?.let { runCatching { LrcGenerationMethod.valueOf(it) }.getOrNull() } ?: LrcGenerationMethod.GROQ

    fun select(method: LrcGenerationMethod) { preferences.edit().putString(KEY_METHOD, method.name).apply() }

    private companion object { const val KEY_METHOD = "method" }
}

class LyricsSourceSettings(context: Context) {
    private val preferences = context.getSharedPreferences("lyrics_sources", Context.MODE_PRIVATE)

    fun selected(): LyricsSource = preferences.getString(KEY_SELECTED, LyricsSource.AUTO.name)
        ?.let { runCatching { LyricsSource.valueOf(it) }.getOrNull() } ?: LyricsSource.AUTO

    fun select(source: LyricsSource) {
        preferences.edit().putString(KEY_SELECTED, source.name).apply()
    }

    fun order(): List<LyricsSource> = preferences.getString(KEY_ORDER, null)
        ?.split(',')
        ?.mapNotNull { runCatching { LyricsSource.valueOf(it) }.getOrNull() }
        ?.let { saved -> saved + LyricsSource.entries.filterNot(saved::contains) }
        ?: LyricsSource.entries

    fun setOrder(order: List<LyricsSource>) {
        preferences.edit().putString(KEY_ORDER, order.joinToString(",") { it.name }).apply()
    }

    private companion object {
        const val KEY_SELECTED = "selected_source"
        const val KEY_ORDER = "source_order"
    }
}
