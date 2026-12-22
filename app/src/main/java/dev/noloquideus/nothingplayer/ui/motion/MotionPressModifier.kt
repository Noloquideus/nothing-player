package dev.noloquideus.nothingplayer.ui.motion

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.flow.collect

/** Draw-phase microinteraction: does not affect hit targets or remeasure children. */
@Composable
fun Modifier.motionPress(interactionSource: MutableInteractionSource): Modifier {
    val motion = LocalMotionSettings.current
    val view = LocalView.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (motion.enabled && pressed) 0.975f else 1f,
        animationSpec = tween(motion.duration(if (pressed) 100 else 180)),
        label = "motion-press",
    )
    LaunchedEffect(interactionSource, motion.hapticFeedback, view) {
        if (motion.hapticFeedback) interactionSource.interactions.collect { event ->
            if (event is PressInteraction.Press) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }
    return graphicsLayer { scaleX = scale; scaleY = scale }
}
