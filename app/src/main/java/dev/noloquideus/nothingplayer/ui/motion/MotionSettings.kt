package dev.noloquideus.nothingplayer.ui.motion

import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt

enum class MotionStyle(val label: String, val multiplier: Float) {
    DISABLED("Disabled", 0f),
    FAST("Fast", .8f),
    STANDARD("Standard", 1f),
    SMOOTH("Smooth", 1.25f),
    SYSTEM("System default", 1f),
}

data class MotionSettings(
    val style: MotionStyle = MotionStyle.STANDARD,
    val sharedTransitions: Boolean = true,
    val animatedArtwork: Boolean = true,
    val hapticFeedback: Boolean = true,
    val visualizationFps: Int = 30,
    val systemAllowsMotion: Boolean = true,
    val powerSaving: Boolean = false,
) {
    val enabled: Boolean get() = systemAllowsMotion && style != MotionStyle.DISABLED

    // Compose applies the system's animation duration scale independently.
    fun duration(baseMillis: Int): Int = if (enabled) {
        (baseMillis * style.multiplier).roundToInt().coerceAtLeast(0)
    } else 0
}

val LocalMotionSettings = staticCompositionLocalOf { MotionSettings() }
val LocalUpdateMotionSettings = staticCompositionLocalOf<(MotionSettings) -> Unit> { {} }

@Composable
fun MotionProvider(content: @Composable () -> Unit) {
    val app = LocalContext.current.applicationContext
    val prefs = remember(app) { app.getSharedPreferences("motion", Context.MODE_PRIVATE) }
    val power = remember(app) { app.getSystemService(PowerManager::class.java) }
    var allows by remember { mutableStateOf(ValueAnimator.areAnimatorsEnabled()) }
    var saving by remember(power) { mutableStateOf(power.isPowerSaveMode) }
    var choice by remember(prefs) {
        mutableStateOf(
            MotionSettings(
                style = MotionStyle.entries.firstOrNull { it.name == prefs.getString("style", null) }
                    ?: MotionStyle.STANDARD,
                sharedTransitions = prefs.getBoolean("shared", true),
                animatedArtwork = prefs.getBoolean("artwork", true),
                hapticFeedback = prefs.getBoolean("haptics", true),
                visualizationFps = prefs.getInt("fps", 30).takeIf { it == 15 || it == 30 || it == 60 } ?: 30,
            ),
        )
    }
    DisposableEffect(app, power) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                allows = ValueAnimator.areAnimatorsEnabled()
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                saving = power.isPowerSaveMode
                allows = ValueAnimator.areAnimatorsEnabled()
            }
        }
        app.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        app.registerReceiver(receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), Context.RECEIVER_NOT_EXPORTED)
        onDispose {
            app.contentResolver.unregisterContentObserver(observer)
            app.unregisterReceiver(receiver)
        }
    }
    val update = remember(prefs) {
        { next: MotionSettings ->
            choice = next
            prefs.edit()
                .putString("style", next.style.name)
                .putBoolean("shared", next.sharedTransitions)
                .putBoolean("artwork", next.animatedArtwork)
                .putBoolean("haptics", next.hapticFeedback)
                .putInt("fps", next.visualizationFps)
                .apply()
        }
    }
    CompositionLocalProvider(
        LocalMotionSettings provides choice.copy(systemAllowsMotion = allows, powerSaving = saving),
        LocalUpdateMotionSettings provides update,
        content = content,
    )
}
