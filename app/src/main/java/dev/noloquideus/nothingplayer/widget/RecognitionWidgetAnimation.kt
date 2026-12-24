package dev.noloquideus.nothingplayer.widget

import android.animation.ValueAnimator
import android.content.Context
import android.os.PowerManager
import android.widget.RemoteViews
import androidx.compose.animation.core.LinearEasing
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.recognition.RecognitionButtonStyle
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import dev.noloquideus.nothingplayer.ui.motion.MotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionStyle
import dev.noloquideus.nothingplayer.ui.motion.decodeOverride
import dev.noloquideus.nothingplayer.ui.theme.DesignTheme
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Fixed-size frame budget: the launcher owns the loop, there is no app-side animation ticker. */
internal data class RecognitionAnimationPlan(val frames: Int, val pixels: Int, val intervalMs: Int) {
    val bytes: Long get() = frames.toLong() * pixels * pixels * 4
    companion object {
        fun create(durationMs: Int, screenPixels: Long, fps: Int = 24): RecognitionAnimationPlan? {
            if (durationMs <= 0) return null
            val duration = durationMs.coerceIn(400, 8_000)
            val frames = (duration * fps.coerceIn(15, 24) / 1000f).roundToInt().coerceIn(6, 72)
            // Below half the platform widget bitmap budget (6 bytes per display pixel), max 7 MiB.
            val budget = minOf(7L * 1024 * 1024, 3 * screenPixels).coerceAtLeast(0)
            val pixels = sqrt(budget.toDouble() / (frames * 4)).toInt().coerceAtMost(176)
            if (pixels < 64) return null
            return RecognitionAnimationPlan(frames, pixels, (duration.toFloat() / frames).roundToInt().coerceAtLeast(33))
        }
    }
}

internal fun widgetMotionSettings(context: Context): MotionSettings {
    val prefs = context.getSharedPreferences("motion", Context.MODE_PRIVATE)
    val effect = MotionEffect.RECOGNITION_WAVE
    val override = decodeOverride(effect, prefs.getString("effect_${effect.name}", null))
    return MotionSettings(
        style = MotionStyle.entries.firstOrNull { it.name == prefs.getString("style", null) } ?: MotionStyle.STANDARD,
        systemAllowsMotion = ValueAnimator.areAnimatorsEnabled(),
        powerSaving = context.getSystemService(PowerManager::class.java).isPowerSaveMode,
        visualizationFps = prefs.getInt("fps", 30),
        overrides = if (override == null) emptyMap() else mapOf(effect to override),
    )
}

internal fun recognitionAnimationPlan(context: Context, style: RecognitionButtonStyle): RecognitionAnimationPlan? {
    val motion = widgetMotionSettings(context)
    val duration = motion.duration(MotionEffect.RECOGNITION_WAVE, if (style == RecognitionButtonStyle.RADAR) 2300 else 3000)
    val display = context.resources.displayMetrics
    return RecognitionAnimationPlan.create(duration, display.widthPixels.toLong() * display.heightPixels,
        if (motion.powerSaving || motion.visualizationFps == 15) 15 else 24)
}

internal fun animatedRecognitionViews(
    context: Context, style: RecognitionButtonStyle, theme: DesignTheme,
    state: WidgetRecognitionState, plan: RecognitionAnimationPlan,
): RemoteViews {
    require(state.busy)
    val motion = widgetMotionSettings(context)
    val easing = motion.easing(MotionEffect.RECOGNITION_WAVE, LinearEasing)
    return RemoteViews(context.packageName, R.layout.widget_recognition_animated).apply {
        setInt(R.id.recognition_widget_flipper, "setFlipInterval", plan.intervalMs)
        removeAllViews(R.id.recognition_widget_flipper)
        repeat(plan.frames) { index ->
            val phase = easing.transform(index.toFloat() / plan.frames) * (2f * PI.toFloat())
            val frame = RemoteViews(context.packageName, R.layout.widget_recognition_frame)
            frame.setImageViewBitmap(R.id.recognition_widget_frame, renderRecognitionWidget(style, theme, state, plan.pixels, phase))
            addView(R.id.recognition_widget_flipper, frame)
        }
        val status = context.getString(if (state.phase == WidgetRecognitionPhase.LISTENING) R.string.widget_recognition_listening else R.string.widget_recognition_matching)
        setContentDescription(R.id.recognition_widget_root, "$status. ${context.getString(R.string.widget_recognition_stop)}")
        setOnClickPendingIntent(R.id.recognition_widget_root, recognitionWidgetTap(context, state))
    }
}
