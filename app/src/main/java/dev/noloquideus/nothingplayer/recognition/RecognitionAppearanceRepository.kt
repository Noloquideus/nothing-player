package dev.noloquideus.nothingplayer.recognition

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.PI
import kotlin.math.sin

enum class RecognitionButtonStyle(val title: String, val description: String) {
    MATRIX("Dot Matrix", "Dotted rings and a live sound waveform."),
    RADAR("Radar", "Scanning sweep and expanding signal echoes."),
    ORBIT("Orbit", "Rotating satellites and orbital paths."),
    PULSE("Pulse Orb", "An illuminated core with expanding pulse rings."),
    SIGNAL("Signal Pad", "A rounded-square sound meter with a scanning line."),
    PRISM("Prism", "Layered hexagons with rotating illuminated edges.");

    companion object {
        val DEFAULT = MATRIX
        fun fromStored(value: String?): RecognitionButtonStyle = entries.firstOrNull { it.name == value } ?: DEFAULT
    }
}

private val Context.recognitionAppearance by preferencesDataStore("recognition_appearance")

class RecognitionAppearanceRepository(context: Context) {
    private val appContext = context.applicationContext
    private val store = appContext.recognitionAppearance
    private val key = stringPreferencesKey("button_style")
    val buttonStyle: Flow<RecognitionButtonStyle> = store.data.map { RecognitionButtonStyle.fromStored(it[key]) }
    suspend fun setStyle(style: RecognitionButtonStyle) {
        store.edit { it[key] = style.name }
        dev.noloquideus.nothingplayer.widget.RecognitionWidgetProvider.refresh(appContext)
    }
}

internal object RecognitionVisualSignal {
    fun clean(value: Float): Float = if (value.isFinite()) value.coerceIn(0f, 1f) else 0f

    fun sample(levels: List<Float>, index: Int, count: Int): Float =
        if (levels.isEmpty() || count <= 0) 0f else clean(levels[(index.coerceIn(0, count - 1) * levels.size / count).coerceIn(0, levels.lastIndex)])

    fun energy(levels: List<Float>): Float =
        if (levels.isEmpty()) 0f else levels.takeLast(4).map(::clean).average().toFloat()

    // Settings demo only. Never used for actual capture.
    fun demo(phase: Float): List<Float> = List(13) { i ->
        (.22f + .70f * ((sin(phase * 2f + i * .73f) + 1f) * .5f) * ((sin(phase + i * .27f) + 1f) * .5f)).coerceIn(0f, 1f)
    }

    fun demoProgress(phase: Float): Float = (phase / (2f * PI.toFloat())).coerceIn(0f, 1f)
}
