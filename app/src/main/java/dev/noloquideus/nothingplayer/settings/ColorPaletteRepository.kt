package dev.noloquideus.nothingplayer.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

internal object RgbColors {
    const val MAX_SAVED = 64
    fun opaque(color: Int): Int = color or 0xFF000000.toInt()
    fun channel(color: Int, shift: Int): Int = (color ushr shift) and 0xFF
    fun withChannel(color: Int, shift: Int, value: Int): Int =
        opaque((color and (0xFF shl shift).inv()) or (value.coerceIn(0, 255) shl shift))

    fun hex(color: Int): String = String.format(Locale.ROOT, "#%06X", color and 0xFFFFFF)

    fun parse(text: String): Int? {
        val digits = text.trim().removePrefix("#")
        if (digits.length != 6 || !digits.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        return digits.toIntOrNull(16)?.let(::opaque)
    }

    fun decode(encoded: String): List<Int> = encoded.split(',').mapNotNull(::parse).distinct().take(MAX_SAVED)
    fun encode(colors: List<Int>): String = colors.map(::opaque).distinct().take(MAX_SAVED).joinToString(",") { hex(it) }
    fun add(colors: List<Int>, color: Int): List<Int> =
        if (opaque(color) in colors || colors.size >= MAX_SAVED) colors else colors + opaque(color)
    fun remove(colors: List<Int>, color: Int): List<Int> = colors.filterNot { it == opaque(color) }
}

private val Context.paletteDataStore by preferencesDataStore("custom_color_palette")

internal class ColorPaletteRepository(context: Context) {
    private val store = context.applicationContext.paletteDataStore
    private val key = stringPreferencesKey("saved_rgb_colors")
    val colors: Flow<List<Int>> = store.data.map { RgbColors.decode(it[key].orEmpty()) }
    suspend fun save(color: Int) = store.edit { it[key] = RgbColors.encode(RgbColors.add(RgbColors.decode(it[key].orEmpty()), color)) }
    suspend fun remove(color: Int) = store.edit { it[key] = RgbColors.encode(RgbColors.remove(RgbColors.decode(it[key].orEmpty()), color)) }
}
