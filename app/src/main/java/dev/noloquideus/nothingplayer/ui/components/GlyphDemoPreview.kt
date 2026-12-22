package dev.noloquideus.nothingplayer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.noloquideus.nothingplayer.glyph.CustomGlyphPreset
import dev.noloquideus.nothingplayer.glyph.GlyphFrame
import dev.noloquideus.nothingplayer.glyph.GlyphFrameRenderer
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.glyph.GlyphReaction
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** Render a labelled synthetic audio preview with the same renderer as the real Glyph engine.
 * Never starts recording or writes to the physical Glyph Matrix. */
@Composable
internal fun rememberGlyphDemoFrame(mode: GlyphMode, preset: CustomGlyphPreset? = null, animate: Boolean = true): GlyphFrame {
    val motion = LocalMotionSettings.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var frame by remember(mode, preset) { mutableStateOf(renderGlyphDemo(mode, preset, .6f)) }
    val moving = animate && motion.enabled(MotionEffect.STUDIO_GLYPH) && preset?.reaction != GlyphReaction.STATIC
    val interval = (1000L / motion.visualizationFps.coerceIn(15, 30))
    if (moving) {
        LaunchedEffect(lifecycle, mode, preset, interval) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val started = android.os.SystemClock.elapsedRealtime()
                while (true) {
                    val time = (android.os.SystemClock.elapsedRealtime() - started) / 1000f
                    frame = renderGlyphDemo(mode, preset, time)
                    delay(interval)
                }
            }
        }
    }
    return frame
}

private fun renderGlyphDemo(mode: GlyphMode, preset: CustomGlyphPreset?, time: Float): GlyphFrame {
    val pulse = .38f + .62f * abs(sin(time * 3.2f))
    val waveform = ByteArray(128) { i ->
        (128f + 106f * pulse * sin(i * .15f + time * 4f)).roundToInt().coerceIn(0, 255).toByte()
    }
    val fft = ByteArray(128)
    for (bin in 1 until fft.size / 2) {
        val band = .35f + .65f * abs(sin(bin * .26f + time * 2.8f))
        val strength = (pulse * band * 120f).roundToInt().coerceIn(0, 127)
        fft[bin * 2] = strength.toByte()
    }
    return if (preset != null) GlyphFrameRenderer.custom(preset, waveform, fft)
    else GlyphFrameRenderer.render(mode, waveform, fft)
}
