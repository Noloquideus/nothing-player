package dev.noloquideus.nothingplayer.lyrics

import android.content.Context

enum class LyricsSource(
    val title: String,
    val subtitle: String,
    val glyph: String,
    val implemented: Boolean = false,
) {
    AUTO("Авто", "Nothing Player попробует сам найти лучшие тексты песен", "ϟ", true),
    VK("VK", "Официальные синхронизированные тексты от лейблов", "VK"),
    GENIUS("Genius", "Обычный текст (доступность зависит от Genius)", "◎", true),
    LRCLIB("LrcLib", "Синхронизированные тексты из базы данных сообщества", "+", true),
    LRC_RED("lrc.red", "Синхронизированные тексты сообщества", "Tt", true),
    NETEASE("NetEase Cloud Music", "Тексты с временными метками", "▶", true),
    MUSIXMATCH("Musixmatch", "Официальный API · личный ключ · доступ зависит от тарифа", "Tt", true),
    TXTSONG("TxtSong", "Обычные тексты песен", "Tt", true),
    LYRICSTRANSLATE("LyricsTranslate", "Оригинальные тексты и переводы", "文", true),
}

enum class LrcGenerationMethod(val title: String, val subtitle: String) {
    GROQ("Groq", "Облако · ваш API key · точные сегменты"),
    WHISPER_CPP("Whisper.cpp", "Офлайн · модель хранится на телефоне"),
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
