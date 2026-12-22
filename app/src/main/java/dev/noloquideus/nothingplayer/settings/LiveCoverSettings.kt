package dev.noloquideus.nothingplayer.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

enum class LiveCoverStyle { OFF, PULSE, HALO, MATRIX }

const val LIVE_COVER_RED = 0xFFFF263D.toInt()

data class LiveCoverSettings(
    val style: LiveCoverStyle = LiveCoverStyle.PULSE,
    val sensitivity: Float = 1f,
    val color: Int = LIVE_COVER_RED,
)

private val Context.liveCoverStore by preferencesDataStore("live_cover")
class LiveCoverRepository(context: Context) {
    private val store = context.applicationContext.liveCoverStore
    val settings = store.data.map { p ->
        LiveCoverSettings(
            style = p[STYLE]?.let { runCatching { LiveCoverStyle.valueOf(it) }.getOrNull() } ?: LiveCoverStyle.PULSE,
            sensitivity = cleanSensitivity(p[SENSITIVITY] ?: 1f),
            color = (p[COLOR] ?: LIVE_COVER_RED) or 0xFF000000.toInt(),
        )
    }

    suspend fun setStyle(style: LiveCoverStyle) = store.edit { it[STYLE] = style.name }
    suspend fun setSensitivity(value: Float) = store.edit { it[SENSITIVITY] = cleanSensitivity(value) }
    suspend fun setColor(value: Int) = store.edit { it[COLOR] = value or 0xFF000000.toInt() }
    suspend fun reset() = store.edit { it.remove(STYLE); it.remove(SENSITIVITY); it.remove(COLOR) }

    private companion object {
        val STYLE = stringPreferencesKey("style")
        val SENSITIVITY = floatPreferencesKey("sensitivity")
        val COLOR = intPreferencesKey("color")
        fun cleanSensitivity(value: Float) = if (value.isFinite()) value.coerceIn(.25f, 2f) else 1f
    }
}
