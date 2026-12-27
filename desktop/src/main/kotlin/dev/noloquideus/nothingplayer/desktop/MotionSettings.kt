package dev.noloquideus.nothingplayer.desktop

import androidx.compose.animation.core.*
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
enum class MotionStyle(val label: String, val multiplier: Float) {
    DISABLED("Disabled", 0f),
    FAST("Fast", .8f),
    STANDARD("Standard", 1f),
    SMOOTH("Smooth", 1.25f),
    SYSTEM("System default", 1f),
}

/** Each effect is independently configurable; base durations preserve relative sub-phase timing. */
@Serializable
enum class MotionEffect(val title: String, val description: String, val group: String, val defaultMillis: Int, val maxMillis: Int) {
    NAV_TABS("Tab transition", "Short slide and fade between primary screens", "Navigation", 200, 1000),
    NAV_INDICATOR("Active tab indicator", "Red indicator travels to the selected tab", "Navigation", 200, 1000),
    NAV_ICON("Tab icon color", "Changes color as selection moves", "Navigation", 180, 1000),
    PAGE("Page transition", "Enter and exit a secondary screen", "Navigation", 250, 1200),
    DOCK("Bottom dock", "Reveal or hide the navigation dock", "Navigation", 260, 1200),
    MINI_PLAYER("Mini-player visibility", "Reveal or hide the compact player", "Player", 250, 1200),
    PLAYER_EXPAND("Player expansion", "Mini-player expands into full screen", "Player", 330, 1600),
    PLAYER_CONTROLS("Player controls reveal", "Transport controls appear on opening", "Player", 180, 1000),
    PLAYER_DRAG("Swipe return", "Full player settles when a swipe is cancelled", "Player", 180, 1000),
    ARTWORK("Artwork crossfade", "Placeholder and album artwork blend", "Player", 180, 1000),
    TRACK_METADATA("Track information", "Title and artist transition when track changes", "Player", 180, 1000),
    PLAYER_PROGRESS("Music visualization", "Smooth audio-reactive progress amplitudes without delaying seek", "Player", 65, 600),
    LIVE_COVER("Live cover reveal", "Audio-reactive cover lighting fades in and out", "Player", 180, 1000),
    TILE_PRESS("Tile and button press", "Scale down on press, return on release", "Interaction", 180, 900),
    TILE_COLOR("Tile surface and border", "Pressed tile highlights its surface and outline", "Interaction", 180, 900),
    SWITCH("Switch thumb", "Thumb and fill change when toggled", "Interaction", 180, 900),
    SETTINGS_PAGE("Settings page", "Crossfade between sections", "Settings", 240, 1200),
    SETTINGS_TITLE("Settings title", "Header changes with its page", "Settings", 180, 1000),
    LIST_INSERT("Item appearance", "New rows fade into a list", "Library", 160, 900),
    LIST_REMOVE("Item removal", "Removed rows fade away", "Library", 140, 900),
    LIST_MOVE("Item placement", "Rows glide to their new order", "Library", 210, 1200),
    QUEUE_DRAG("Drag settlement", "Dragged rows return to their resting position", "Library", 220, 1200),
    FAVORITE("Favorite feedback", "Heart grows briefly when toggled", "Library", 120, 800),
    ARTIST_ENTER("Artist artwork", "Artist image enters the details sheet", "Library", 250, 1200),
    PLAYING_ARTWORK("Playing artwork", "Animated marks show current playback", "Library", 420, 1800),
    LYRICS_SCROLL("Lyrics scrolling", "Moves the active lyric into view", "Player", 260, 1400),
    LYRICS_HIGHLIGHT("Lyrics highlight", "Active lyric changes color", "Player", 180, 1000),
    RECOGNITION_OVERLAY("Identify overlay", "Controls and listening panel fade and scale", "Identify", 350, 1600),
    RECOGNITION_BUTTON("Identify button", "Listening button grows and pulses", "Identify", 500, 2400),
    RECOGNITION_WAVE("Identify wave", "Rotating visual listening pattern", "Identify", 2600, 6000),
    RECOGNITION_RESULT("Identify results", "Results appear with a short stagger", "Identify", 350, 1600),
    RECOGNITION_PROGRESS("Identify progress", "Listening progress follows measured input", "Identify", 120, 1000),
    EXPERIMENTAL("Experimental shimmer", "One-shot decorative card effect", "Settings", 900, 2500),
    UPDATE_SCAN("Update scan", "Scanning pattern while checking for updates", "Settings", 1100, 3000),
    STUDIO_GLYPH("Glyph preview", "Matrix brightness follows audio visually", "Studio", 60, 1000),
    STUDIO_EQ("Equalizer curve", "Frequency-response curve morphs visually", "Studio", 75, 1000),
    STUDIO_METER("Signal monitor", "Fast attack and smooth decay of level", "Studio", 140, 1400),
    STUDIO_COMPRESSOR("Compressor meter", "Gain-reduction display smooths visually", "Studio", 150, 1400),
    STUDIO_NUMBERS("Speed and pitch", "Dial and numeric values transition", "Studio", 75, 1000),
    STUDIO_DSP_STATUS("DSP status", "Status tint follows engine state", "Studio", 75, 1000),
    STUDIO_CROSSFADE("Crossfade graph", "Gain curves and real overlap marker", "Studio", 75, 1400),
    STUDIO_ACOUSTIC("Acoustic correction", "Original and corrected response traces", "Studio", 75, 1000),
    STUDIO_DNA("DNA radar", "Radar shape changes with track data", "Studio", 75, 1000);
    // Keep the legacy key readable so old motion preferences still decode.
    companion object { val activeEntries get() = entries.filterNot { it == FAVORITE } }
}

@Serializable
enum class MotionCurve(val label: String) {
    DEFAULT("Default"), LINEAR("Linear"), EASE_IN_OUT("Ease in/out"), EASE_OUT("Ease out"), EASE_IN("Ease in");
    fun easing(fallback: Easing): Easing = when (this) {
        DEFAULT -> fallback
        LINEAR -> LinearEasing
        EASE_IN_OUT -> FastOutSlowInEasing
        EASE_OUT -> LinearOutSlowInEasing
        EASE_IN -> FastOutLinearInEasing
    }
}

@Serializable
data class MotionOverride(val enabled: Boolean = true, val durationMillis: Int? = null, val curve: MotionCurve = MotionCurve.DEFAULT)

@Serializable
data class MotionSettings(
    val style: MotionStyle = MotionStyle.STANDARD,
    val sharedTransitions: Boolean = true,
    val animatedArtwork: Boolean = true,
    val hapticFeedback: Boolean = true,
    val visualizationFps: Int = 30,
    val systemAllowsMotion: Boolean = true,
    val powerSaving: Boolean = false,
    val overrides: Map<MotionEffect, MotionOverride> = emptyMap(),
) {
    val enabled: Boolean get() = systemAllowsMotion && style != MotionStyle.DISABLED

    fun overrideFor(effect: MotionEffect): MotionOverride = overrides[effect] ?: MotionOverride()

    fun withOverride(effect: MotionEffect, override: MotionOverride): MotionSettings {
        val clean = override.copy(durationMillis = override.durationMillis?.coerceIn(40, effect.maxMillis))
        return copy(overrides = if (clean == MotionOverride()) overrides - effect else overrides + (effect to clean))
    }

    fun resetEffect(effect: MotionEffect): MotionSettings = copy(overrides = overrides - effect)

    /** Reset only Motion preferences, never external Android accessibility or power state. */
    fun resetAll(): MotionSettings = MotionSettings(systemAllowsMotion = systemAllowsMotion, powerSaving = powerSaving)

    fun enabled(effect: MotionEffect): Boolean = enabled && overrideFor(effect).enabled && when (effect) {
        MotionEffect.ARTWORK, MotionEffect.PLAYING_ARTWORK -> animatedArtwork
        MotionEffect.ARTIST_ENTER -> sharedTransitions
        else -> true
    }

    fun duration(effect: MotionEffect, baseMillis: Int = effect.defaultMillis): Int {
        if (!enabled(effect)) return 0
        val override = overrideFor(effect).durationMillis?.coerceIn(40, effect.maxMillis)
        // Explicit durations override the global speed; inherited phases use the global preset.
        val multiplier = override?.let { it.toFloat() / effect.defaultMillis } ?: style.multiplier
        return (baseMillis * multiplier).roundToInt().coerceAtLeast(0)
    }

    fun easing(effect: MotionEffect, fallback: Easing = FastOutSlowInEasing): Easing = overrideFor(effect).curve.easing(fallback)

    fun <T> tween(effect: MotionEffect, baseMillis: Int = effect.defaultMillis, defaultEasing: Easing = FastOutSlowInEasing, delayMillis: Int = 0): TweenSpec<T> =
        androidx.compose.animation.core.tween(durationMillis = duration(effect, baseMillis), delayMillis = duration(effect, delayMillis), easing = easing(effect, defaultEasing))

    // Compose applies the system's animation duration scale independently.
    fun duration(baseMillis: Int): Int = if (enabled) {
        (baseMillis * style.multiplier).roundToInt().coerceAtLeast(0)
    } else 0
}

val LocalMotionSettings = staticCompositionLocalOf { MotionSettings() }
val LocalUpdateMotionSettings = staticCompositionLocalOf<(MotionSettings) -> Unit> { {} }
