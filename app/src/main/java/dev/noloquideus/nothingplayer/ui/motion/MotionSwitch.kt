package dev.noloquideus.nothingplayer.ui.motion

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Standard switch interaction with the transition spec shared by Motion Lab. */
@Composable
fun MotionSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val motion = LocalMotionSettings.current
    val scheme = MaterialTheme.colorScheme
    val track by animateColorAsState(
        if (checked) scheme.primary else scheme.surfaceVariant,
        animationSpec = motion.tween(MotionEffect.SWITCH),
        label = "motion-switch-track",
    )
    val thumb by animateColorAsState(
        if (checked) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = motion.tween(MotionEffect.SWITCH),
        label = "motion-switch-thumb",
    )
    val outline by animateColorAsState(
        if (checked) scheme.primary else scheme.outline,
        animationSpec = motion.tween(MotionEffect.SWITCH),
        label = "motion-switch-outline",
    )
    val x by animateDpAsState(
        if (checked) 10.dp else -10.dp,
        animationSpec = motion.tween(MotionEffect.SWITCH),
        label = "motion-switch-position",
    )
    val interaction = if (onCheckedChange == null) Modifier else Modifier.clip(CircleShape).toggleable(
        value = checked,
        enabled = enabled,
        role = Role.Switch,
        onValueChange = onCheckedChange,
    )
    val alpha = if (enabled) 1f else .38f
    Box(modifier.size(width = 52.dp, height = 48.dp).then(interaction), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(width = 48.dp, height = 28.dp)
                .background(track.copy(alpha = alpha), CircleShape)
                .border(1.dp, outline.copy(alpha = alpha), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.offset(x = x).size(20.dp).background(thumb.copy(alpha = alpha), CircleShape))
        }
    }
}
