package dev.noloquideus.nothingplayer.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.settings.AppLanguage
import dev.noloquideus.nothingplayer.settings.LocalAppLanguage
import dev.noloquideus.nothingplayer.ui.theme.NothingGray
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import kotlin.math.PI
import kotlin.math.abs
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.graphics.graphicsLayer
import dev.noloquideus.nothingplayer.ui.recognition.RecognitionButton
import dev.noloquideus.nothingplayer.ui.recognition.RecognitionStage
import dev.noloquideus.nothingplayer.ui.recognition.rememberRecognitionAppearance
import dev.noloquideus.nothingplayer.recognition.RecognitionButtonStyle
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun MotionLabPage() {
    val settings = LocalMotionSettings.current
    val update = LocalUpdateMotionSettings.current
    var search by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val query = search.trim()
    val russian = LocalAppLanguage.current == AppLanguage.RUSSIAN
    val shown = MotionEffect.activeEntries.filter {
        val translated = if (russian) it.russianText() else null
        query.isEmpty() || it.title.contains(query, ignoreCase = true) ||
            it.description.contains(query, ignoreCase = true) ||
            it.group.contains(query, ignoreCase = true) ||
            translated?.first?.contains(query, ignoreCase = true) == true ||
            translated?.second?.contains(query, ignoreCase = true) == true
    }
    Text(labLabel("Pick a motion to tune it and try a preview.", "Выбери анимацию, чтобы настроить и посмотреть её."), color = NothingGray)
    if (!settings.enabled) {
        Text(labLabel("Global or Android settings have disabled motion.", "Анимации отключены в приложении или Android."), color = NothingGray)
    }
    OutlinedTextField(
        value = search,
        onValueChange = { search = it },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(labLabel("Search animations", "Поиск анимаций")) },
    )
    MotionResetAllButton()
    if (shown.isEmpty()) Text(labLabel("No matching animations.", "Ничего не найдено."), color = NothingGray)
    shown.groupBy { it.group }.forEach { (group, effects) ->
        Text(if (russian) russianGroup(group) else group, color = NothingGray, fontSize = 12.sp)
        effects.forEach { effect ->
            val expanded = selected == effect.name
            val choice = settings.overrideFor(effect)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(NothingSurface)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).clickable(role = Role.Button) {
                            selected = if (expanded) null else effect.name
                        }.padding(start = 14.dp, end = 2.dp, top = 13.dp, bottom = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(if (russian) effect.russianText().first else effect.title, modifier = Modifier.weight(1f), color = NothingWhite)
                        Text(
                            if (choice.enabled) "${settings.duration(effect)} ms" else labLabel("Off", "\u0412\u044b\u043a\u043b."),
                            color = NothingGray,
                            fontSize = 12.sp,
                        )
                    }
                    IconButton(onClick = { update(settings.resetEffect(effect)) }, enabled = effect in settings.overrides) {
                        Icon(Icons.Default.Refresh, contentDescription = labLabel("Reset ${effect.title}", "\u0421\u0431\u0440\u043e\u0441: ${effect.russianText().first}"), tint = if (effect in settings.overrides) NothingRed else NothingGray.copy(alpha = .45f))
                    }
                }
                if (expanded) {
                    MotionEditor(effect, settings, choice) { changed -> update(changed) }
                }
            }
        }
    }
}

/** Global reset explicitly requires user confirmation; local resets never do. */
@Composable
internal fun MotionResetAllButton() {
    val settings = LocalMotionSettings.current
    val update = LocalUpdateMotionSettings.current
    var confirm by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Refresh, contentDescription = null, tint = NothingRed)
        Text(labLabel("Reset all animations", "\u0421\u0431\u0440\u043e\u0441\u0438\u0442\u044c \u0432\u0441\u0435 \u0430\u043d\u0438\u043c\u0430\u0446\u0438\u0438"), modifier = Modifier.padding(start = 8.dp), color = NothingRed)
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(labLabel("Reset all animations?", "\u0421\u0431\u0440\u043e\u0441\u0438\u0442\u044c \u0432\u0441\u0435 \u0430\u043d\u0438\u043c\u0430\u0446\u0438\u0438?")) },
            text = { Text(labLabel(
                "This removes every individual customization and restores Standard motion, 30 FPS and the default visual options. Your library and playback settings are unchanged.",
                "\u0412\u0441\u0435 \u0438\u043d\u0434\u0438\u0432\u0438\u0434\u0443\u0430\u043b\u044c\u043d\u044b\u0435 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 \u0430\u043d\u0438\u043c\u0430\u0446\u0438\u0439 \u0431\u0443\u0434\u0443\u0442 \u0441\u0431\u0440\u043e\u0448\u0435\u043d\u044b. \u0411\u0443\u0434\u0443\u0442 \u0432\u043e\u0441\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u044b \u0440\u0435\u0436\u0438\u043c Standard, 30 FPS \u0438 \u0432\u0438\u0437\u0443\u0430\u043b\u044c\u043d\u044b\u0435 \u044d\u0444\u0444\u0435\u043a\u0442\u044b \u043f\u043e \u0443\u043c\u043e\u043b\u0447\u0430\u043d\u0438\u044e. \u041c\u0443\u0437\u044b\u043a\u0430 \u0438 \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438 \u0432\u043e\u0441\u043f\u0440\u043e\u0438\u0437\u0432\u0435\u0434\u0435\u043d\u0438\u044f \u043d\u0435 \u0438\u0437\u043c\u0435\u043d\u044f\u0442\u0441\u044f."
            )) },
            confirmButton = {
                TextButton(onClick = { update(settings.resetAll()); confirm = false }) {
                    Text(labLabel("Reset all", "\u0421\u0431\u0440\u043e\u0441\u0438\u0442\u044c \u0432\u0441\u0451"), color = NothingRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text(labLabel("Cancel", "\u041e\u0442\u043c\u0435\u043d\u0430")) }
            },
        )
    }
}

@Composable
private fun MotionEditor(
    effect: MotionEffect,
    settings: MotionSettings,
    choice: MotionOverride,
    onChange: (MotionSettings) -> Unit,
) {
    var replay by remember(effect) { mutableIntStateOf(1) }
    var sliderValue by remember(effect, choice.durationMillis) {
        mutableStateOf((choice.durationMillis ?: effect.defaultMillis).toFloat())
    }
    val progress = remember(effect) { Animatable(0f) }
    LaunchedEffect(replay, choice, settings.style, settings.enabled(effect)) {
        if (replay > 0) {
            progress.snapTo(0f)
            if (settings.enabled(effect)) progress.animateTo(1f, settings.tween(effect, defaultEasing = effect.previewDefaultEasing()))
            else progress.snapTo(1f)
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(if (LocalAppLanguage.current == AppLanguage.RUSSIAN) effect.russianText().second else effect.description, color = NothingGray, fontSize = 13.sp)
        MotionPreview(effect, { progress.value })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { replay++ }) { Text(labLabel("Play preview", "Запустить предпросмотр")) }
            TextButton(onClick = { onChange(settings.resetEffect(effect)); replay++ }) { Text(labLabel("Reset animation", "Сбросить")) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(labLabel("Enabled", "Включено"), color = NothingWhite)
            MotionSwitch(choice.enabled, { onChange(settings.withOverride(effect, choice.copy(enabled = it))) })
        }
        Text(labLabel("Base duration: ", "Базовая длительность: ") + "${sliderValue.roundToInt()} ms", color = NothingWhite)
        Slider(
            value = sliderValue.coerceIn(40f, effect.maxMillis.toFloat()),
            onValueChange = { sliderValue = it },
            onValueChangeFinished = {
                onChange(settings.withOverride(effect, choice.copy(durationMillis = sliderValue.roundToInt())))
            },
            valueRange = 40f..effect.maxMillis.toFloat(),
        )
        Text(labLabel("Easing", "Кривая"), color = NothingGray, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MotionCurve.entries.forEach { curve ->
                FilterChip(
                    selected = choice.curve == curve,
                    onClick = { onChange(settings.withOverride(effect, choice.copy(curve = curve))) },
                    label = { Text(if (LocalAppLanguage.current == AppLanguage.RUSSIAN) curve.russianLabel() else curve.label) },
                )
            }
        }
    }
}

@Composable
internal fun MotionSettingsExample(effect: MotionEffect, title: String) {
    val settings = LocalMotionSettings.current
    var replay by remember { mutableIntStateOf(1) }
    val progress = remember(effect) { Animatable(0f) }
    val override = settings.overrideFor(effect)
    val enabled = settings.enabled(effect)
    LaunchedEffect(replay, override, settings.style, enabled) {
        progress.snapTo(0f)
        if (enabled) progress.animateTo(1f, settings.tween(effect, defaultEasing = effect.previewDefaultEasing())) else progress.snapTo(1f)
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = NothingWhite, fontSize = 13.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { replay++ }) { Text(dev.noloquideus.nothingplayer.settings.tr("Play preview")) }
        }
        MotionPreview(effect, { progress.value })
    }
}

@Composable
internal fun VisualizationFpsExample() {
    val fps = LocalMotionSettings.current.visualizationFps
    var replay by remember { mutableIntStateOf(1) }
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(fps, replay) {
        val pacer = dev.noloquideus.nothingplayer.progress.VisualizationFramePacer(fps)
        val started = androidx.compose.runtime.withFrameNanos { it }
        var age: Float
        do {
            val now = androidx.compose.runtime.withFrameNanos { it }
            age = (now - started) / 1_000_000f
            if (pacer.accepts(now)) phase = age / 220f
        } while (age < 3000f)
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${dev.noloquideus.nothingplayer.settings.tr("Visualization preview")} · $fps FPS", color = NothingWhite, fontSize = 13.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { replay++ }) { Text(dev.noloquideus.nothingplayer.settings.tr("Play preview")) }
        }
        Canvas(Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(12.dp)).background(NothingSurface)) {
            val count = 24
            val spacing = size.width / (count + 1)
            repeat(count) { i ->
                val height = size.height * (.10f + .78f * abs(sin(phase + i * .42f)))
                drawRoundRect(if (i % 5 == 0) NothingRed else NothingWhite.copy(alpha = .65f), Offset((i + 1) * spacing - spacing * .26f, (size.height - height) / 2f), Size(spacing * .52f, height), CornerRadius(spacing * .25f))
            }
        }
    }
}
@Composable
private fun MotionPreview(effect: MotionEffect, progress: () -> Float) {
    if (effect == MotionEffect.RECOGNITION_BUTTON || effect == MotionEffect.RECOGNITION_WAVE || effect == MotionEffect.RECOGNITION_PROGRESS) {
        val repository = rememberRecognitionAppearance()
        val style by repository.buttonStyle.collectAsStateWithLifecycle(initialValue = RecognitionButtonStyle.DEFAULT)
        Box(Modifier.fillMaxWidth().height(152.dp).clip(RoundedCornerShape(12.dp)).background(NothingSurface), contentAlignment = Alignment.Center) {
            RecognitionButton(style, RecognitionStage.LISTENING, Modifier.size(130.dp).graphicsLayer {
                if (effect == MotionEffect.RECOGNITION_BUTTON) { val value = .92f + .12f * progress(); scaleX = value; scaleY = value }
            }, demo = true, animate = false, previewPhase = { if (effect == MotionEffect.RECOGNITION_BUTTON) 1.4f else progress() * 2f * PI.toFloat() })
        }
        return
    }
    Canvas(Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(12.dp)).background(NothingSurface)) {
        val p = progress().coerceIn(0f, 1f)
        val dim = NothingWhite.copy(alpha = .16f)
        val mark = NothingWhite.copy(alpha = .82f)
        val cx = size.width / 2f
        val cy = size.height / 2f
        val unit = minOf(size.width / 16f, size.height / 6f)
        fun panel(x: Float, y: Float, w: Float, h: Float, color: Color) {
            drawRoundRect(color, Offset(cx + x * unit, cy + y * unit), Size(w * unit, h * unit), CornerRadius(unit * .30f))
        }
        fun dot(x: Float, y: Float, r: Float, color: Color) {
            drawCircle(color, unit * r, Offset(cx + x * unit, cy + y * unit))
        }
        when (effect) {
            MotionEffect.NAV_INDICATOR, MotionEffect.NAV_ICON, MotionEffect.NAV_TABS -> {
                panel(-6f, .9f, 12f, 1.4f, dim)
                if (effect == MotionEffect.NAV_INDICATOR) panel(-5.36f + 4.8f * p, 1.02f, 1.12f, 1.12f, NothingRed)
                repeat(5) { i -> dot(-4.8f + i * 2.4f, 1.58f, .18f, mark.copy(alpha = if (i == 0) 1f - .6f * p else if (i == 2) .4f + .6f * p else .4f)) }
                if (effect == MotionEffect.NAV_TABS) {
                    panel(-4.6f - p, -2f, 8.5f, 2.4f, mark.copy(alpha = .48f * (1f - p)))
                    panel(-3.9f + 1.2f * (1f - p), -2f, 8.5f, 2.4f, NothingRed.copy(alpha = .65f * p))
                }
            }
            MotionEffect.PAGE, MotionEffect.SETTINGS_PAGE, MotionEffect.SETTINGS_TITLE, MotionEffect.ARTIST_ENTER -> {
                panel(-5f, -2.35f, 10f, 4.7f, dim)
                panel(-4.2f, -1.65f - .45f * p, 4.2f, .52f, mark.copy(alpha = 1f - p))
                panel(-4.2f, -1.65f + .45f * (1f - p), 5f, .52f, NothingRed.copy(alpha = p))
                if (effect != MotionEffect.SETTINGS_TITLE) repeat(3) { i ->
                    panel(-4.2f + (1f - p), -.58f + i * .72f, 7.7f, .46f, mark.copy(alpha = p * (.78f - i * .15f)))
                }
            }
            MotionEffect.DOCK, MotionEffect.MINI_PLAYER, MotionEffect.PLAYER_EXPAND, MotionEffect.PLAYER_DRAG, MotionEffect.PLAYER_CONTROLS -> {
                val expand = if (effect == MotionEffect.PLAYER_DRAG) 1f - p else p
                if (effect == MotionEffect.MINI_PLAYER || effect == MotionEffect.DOCK) {
                    panel(-5.6f, 2.55f - 1.35f * p, 11.2f, 1.15f, mark.copy(alpha = p))
                    dot(4.5f, 3.13f - 1.35f * p, .26f, NothingRed.copy(alpha = p))
                } else {
                    panel(-5.6f, 1.2f - expand * 3.6f, 11.2f, 1.15f + expand * 3.6f, dim)
                    panel(-5f, 1.45f - expand * 3.2f, .68f + 2.15f * expand, .68f + 2.15f * expand, NothingRed)
                    panel(-3.8f + expand * .85f, 1.62f - expand * 2.25f, 3.8f, .28f, mark)
                    repeat(3) { i -> dot(-.8f + i * 1.2f, 1.45f, .22f, mark.copy(alpha = expand)) }
                }
            }
            MotionEffect.SWITCH -> {
                drawRoundRect(NothingRed.copy(alpha = .14f + p * .86f), Offset(cx - 2.2f * unit, cy - .8f * unit), Size(4.4f * unit, 1.6f * unit), CornerRadius(.8f * unit))
                dot(-1.25f + 2.5f * p, 0f, .52f, mark)
            }
            MotionEffect.TILE_PRESS, MotionEffect.TILE_COLOR, MotionEffect.FAVORITE -> {
                val bump = sin(PI * p).toFloat()
                val shrink = if (effect == MotionEffect.TILE_PRESS) .12f * bump else 0f
                panel(-4f + shrink, -1.7f + shrink, 8f - 2f * shrink, 3.4f - 2f * shrink, if (effect == MotionEffect.TILE_COLOR) NothingRed.copy(alpha = .12f + bump * .46f) else dim)
                if (effect == MotionEffect.FAVORITE) {
                    dot(0f, 0f, .36f + bump * .41f, NothingRed.copy(alpha = .45f + p * .55f))
                    repeat(5) { i -> dot(-1f + .5f * i, -1.08f * bump, .078f, mark.copy(alpha = bump)) }
                } else panel(-2.8f, -.3f, 4f, .35f, mark)
            }
            MotionEffect.LIST_INSERT, MotionEffect.LIST_REMOVE, MotionEffect.LIST_MOVE, MotionEffect.QUEUE_DRAG, MotionEffect.LYRICS_SCROLL, MotionEffect.LYRICS_HIGHLIGHT -> {
                val deleting = effect == MotionEffect.LIST_REMOVE
                val insert = if (deleting) 1f - p else p
                val rearranging = effect == MotionEffect.LIST_MOVE || effect == MotionEffect.QUEUE_DRAG
                val lyrics = effect == MotionEffect.LYRICS_SCROLL || effect == MotionEffect.LYRICS_HIGHLIGHT
                panel(-5f, -1.85f - if (lyrics) p * .5f else 0f, 9.5f, .52f, dim)
                panel(-5f + if (effect == MotionEffect.QUEUE_DRAG) p * .8f else 0f,
                    -1.08f + if (rearranging) 1.42f * p else 0f, 9f, .54f,
                    NothingRed.copy(alpha = if (rearranging || lyrics) .55f + .45f * p else insert))
                panel(-5f, -.38f + if (rearranging) -.65f * p else .66f * insert, 8.7f, .48f, mark)
                panel(-5f, .29f + if (rearranging) -.7f * p else .66f * insert, 9.7f, .5f, dim)
            }
            MotionEffect.ARTWORK, MotionEffect.TRACK_METADATA, MotionEffect.PLAYING_ARTWORK -> {
                if (effect == MotionEffect.TRACK_METADATA) {
                    panel(-5f, -.85f - p * .55f, 8f, .52f, mark.copy(alpha = 1f - p))
                    panel(-5f, -.85f + (1f - p) * .55f, 7f, .52f, NothingRed.copy(alpha = p))
                    panel(-5f, .25f, 4f, .27f, dim)
                } else {
                    panel(-1.9f, -1.9f, 3.8f, 3.8f, dim)
                    panel(-1.9f, -1.9f, 3.8f, 3.8f, NothingRed.copy(alpha = p * .85f))
                    val angle = p * PI * 2
                    dot(sin(angle).toFloat() * .8f, sin(angle + PI / 2).toFloat() * .8f, .22f, mark.copy(alpha = p))
                }
            }
            MotionEffect.RECOGNITION_OVERLAY, MotionEffect.RECOGNITION_BUTTON, MotionEffect.RECOGNITION_WAVE,
            MotionEffect.RECOGNITION_RESULT, MotionEffect.RECOGNITION_PROGRESS -> {
                when (effect) {
                    MotionEffect.RECOGNITION_OVERLAY -> {
                        panel(-5.4f, -2f, 10.8f, 4f, dim.copy(alpha = .25f + .30f * p))
                        dot(0f, 0f, .8f, NothingRed.copy(alpha = p))
                    }
                    MotionEffect.RECOGNITION_PROGRESS -> {
                        panel(-5f, -.2f, 10f, .4f, dim)
                        if (p > 0f) panel(-5f, -.2f, 10f * p, .4f, NothingRed)
                    }
                    MotionEffect.RECOGNITION_RESULT -> {
                        panel(-4f, .65f - 1.75f * p, 8f, 1.45f, mark.copy(alpha = .3f * p))
                        panel(-2.5f, 1.2f - 1.75f * p, 5f, .27f, NothingRed.copy(alpha = p))
                    }
                    else -> {
                        if (effect == MotionEffect.RECOGNITION_WAVE) {
                            drawCircle(NothingRed.copy(alpha = 1f - p), unit * (.75f + p * 1.8f), Offset(cx, cy), style = Stroke(unit * .10f))
                        }
                        dot(0f, 0f, .75f + .20f * sin(PI * p).toFloat(), NothingRed)
                    }
                }
            }
            MotionEffect.EXPERIMENTAL, MotionEffect.UPDATE_SCAN -> {
                repeat(13) { i ->
                    val lit = (1f - kotlin.math.abs(i / 12f - p) * 4f).coerceIn(.14f, 1f)
                    dot(-5.4f + i * .9f, 0f, if (effect == MotionEffect.UPDATE_SCAN) .22f else .31f, NothingRed.copy(alpha = lit))
                }
            }
            MotionEffect.STUDIO_GLYPH, MotionEffect.STUDIO_EQ, MotionEffect.STUDIO_METER, MotionEffect.STUDIO_COMPRESSOR, MotionEffect.STUDIO_NUMBERS,
            MotionEffect.STUDIO_DSP_STATUS, MotionEffect.STUDIO_CROSSFADE, MotionEffect.STUDIO_ACOUSTIC, MotionEffect.STUDIO_DNA -> {
                studioPreview(effect, p, cx, cy, unit, dim, mark)
            }
        }
    }
}

private fun DrawScope.studioPreview(effect: MotionEffect, p: Float, cx: Float, cy: Float, u: Float, dim: Color, mark: Color) {
    when (effect) {
        MotionEffect.STUDIO_GLYPH -> repeat(35) { i ->
            val x = i % 7 - 3
            val y = i / 7 - 2
            val alpha = (.10f + .8f * p * (1f - kotlin.math.abs(x - y) / 6f)).coerceIn(0f, 1f)
            drawCircle(NothingRed.copy(alpha = alpha), .10f * u, Offset(cx + x * .49f * u, cy + y * .49f * u))
        }
        MotionEffect.STUDIO_METER, MotionEffect.STUDIO_COMPRESSOR, MotionEffect.STUDIO_NUMBERS, MotionEffect.STUDIO_DSP_STATUS -> {
            val rows = if (effect == MotionEffect.STUDIO_METER) 2 else 1
            repeat(rows) { i ->
                repeat(16) { j ->
                    val on = j < (if (effect == MotionEffect.STUDIO_DSP_STATUS) 16f * p else if (effect == MotionEffect.STUDIO_COMPRESSOR) 15f - 9f * p else 3f + (10f - i) * p)
                    drawRoundRect(if (on) NothingRed else dim, Offset(cx + (-5f + j * .62f) * u, cy + (-.7f + i * .72f) * u), Size(.49f * u, .48f * u), CornerRadius(.10f * u))
                }
            }
        }
        MotionEffect.STUDIO_DNA -> {
            for (i in 0..5) {
                val a = i * PI / 3.0
                val b = (i + 1) * PI / 3.0
                fun point(angle: Double, radius: Float) = Offset(cx + sin(angle).toFloat() * radius * u, cy + kotlin.math.cos(angle).toFloat() * radius * u)
                drawLine(dim, Offset(cx, cy), point(a, 2.35f))
                drawLine(NothingRed, point(a, .8f + p * (i % 3 + 1) * .45f), point(b, .8f + p * ((i + 1) % 3 + 1) * .45f), strokeWidth = .12f * u)
            }
        }
        else -> {
            fun curve(at: Int, reverse: Boolean = false): Offset {
                val x = at / 20f
                val amount = if (effect == MotionEffect.STUDIO_CROSSFADE) {
                    if (reverse) -1.4f + 2.8f * x else 1.4f - 2.8f * x
                } else {
                    sin(x * PI * (if (reverse) 1.5 else 2.0)).toFloat() * (if (reverse) .6f else .26f + p)
                }
                return Offset(cx + (-5f + x * 10f) * u, cy + amount * u)
            }
            repeat(20) { i ->
                if (effect != MotionEffect.STUDIO_EQ) drawLine(mark.copy(alpha = .52f), curve(i, true), curve(i + 1, true), strokeWidth = .10f * u)
                drawLine(NothingRed, curve(i), curve(i + 1), strokeWidth = .12f * u)
            }
            if (effect == MotionEffect.STUDIO_CROSSFADE) drawCircle(NothingRed, .19f * u, curve((p * 20).roundToInt()))
        }
    }
}

@Composable
private fun labLabel(en: String, ru: String): String =
    if (LocalAppLanguage.current == AppLanguage.RUSSIAN) ru else en

private fun MotionEffect.previewDefaultEasing() = when (this) {
    MotionEffect.EXPERIMENTAL, MotionEffect.UPDATE_SCAN, MotionEffect.RECOGNITION_WAVE -> LinearEasing
    else -> FastOutSlowInEasing
}

private fun russianGroup(group: String): String = when (group) {
    "Navigation" -> "Навигация"
    "Player" -> "Плеер"
    "Interaction" -> "Элементы управления"
    "Settings" -> "Настройки"
    "Library" -> "Библиотека"
    "Identify" -> "Распознавание"
    else -> group
}

private fun MotionEffect.russianText(): Pair<String, String> = when (this) {
    MotionEffect.NAV_TABS -> "Переход между вкладками" to "Короткий сдвиг и затухание между основными экранами."
    MotionEffect.NAV_INDICATOR -> "Индикатор вкладки" to "Красная полоска перемещается к выбранной вкладке."
    MotionEffect.NAV_ICON -> "Цвет иконки вкладки" to "Иконка меняет цвет при выборе вкладки."
    MotionEffect.PAGE -> "Переход страницы" to "Появление и скрытие вложенного экрана."
    MotionEffect.DOCK -> "Нижняя панель" to "Появление и скрытие панели навигации."
    MotionEffect.MINI_PLAYER -> "Мини-плеер" to "Появление и скрытие компактного плеера."
    MotionEffect.PLAYER_EXPAND -> "Раскрытие плеера" to "Мини-плеер разворачивается в полноэкранный."
    MotionEffect.PLAYER_CONTROLS -> "Кнопки плеера" to "Кнопки появляются при раскрытии плеера."
    MotionEffect.PLAYER_DRAG -> "Возврат после свайпа" to "Плеер возвращается в исходное положение после отмены жеста."
    MotionEffect.ARTWORK -> "Смена обложки" to "Обложка плавно заменяет заглушку."
    MotionEffect.TRACK_METADATA -> "Сведения о треке" to "Название и исполнитель меняются при смене трека."
    MotionEffect.TILE_PRESS -> "Нажатие плитки" to "Плитка уменьшается при нажатии и восстанавливает размер."
    MotionEffect.TILE_COLOR -> "Поверхность плитки" to "Подсветка фона и границы при нажатии."
    MotionEffect.SWITCH -> "Переключатель" to "Положение ползунка и цвет при переключении."
    MotionEffect.SETTINGS_PAGE -> "Страница настроек" to "Плавная смена разделов настроек."
    MotionEffect.SETTINGS_TITLE -> "Заголовок настроек" to "Заголовок меняется при переходе между разделами."
    MotionEffect.LIST_INSERT -> "Добавление строки" to "Новые строки проявляются в списке."
    MotionEffect.LIST_REMOVE -> "Удаление строки" to "Удалённые строки плавно исчезают."
    MotionEffect.LIST_MOVE -> "Перемещение строки" to "Строки скользят на новое место."
    MotionEffect.QUEUE_DRAG -> "Отпускание строки очереди" to "Перетаскиваемая строка плавно встаёт на место."
    MotionEffect.FAVORITE -> "Избранное" to "Иконка кратко увеличивается при переключении."
    MotionEffect.ARTIST_ENTER -> "Обложка исполнителя" to "Обложка появляется в карточке исполнителя."
    MotionEffect.PLAYING_ARTWORK -> "Значок воспроизведения" to "Движение показывает, какой трек играет."
    MotionEffect.LYRICS_SCROLL -> "Прокрутка текста" to "Текущая строка песни перемещается в область просмотра."
    MotionEffect.LYRICS_HIGHLIGHT -> "Подсветка строки" to "Текущая строка песни меняет цвет."
    MotionEffect.RECOGNITION_OVERLAY -> "Панель распознавания" to "Элементы экрана меняют размер и прозрачность."
    MotionEffect.RECOGNITION_BUTTON -> "Кнопка распознавания" to "Кнопка увеличивается и пульсирует во время прослушивания."
    MotionEffect.RECOGNITION_WAVE -> "Волна распознавания" to "Рисунок вращается во время прослушивания."
    MotionEffect.RECOGNITION_RESULT -> "Результаты распознавания" to "Результаты проявляются с небольшим сдвигом по времени."
    MotionEffect.RECOGNITION_PROGRESS -> "Прогресс распознавания" to "Полоска следует за ходом прослушивания."
    MotionEffect.EXPERIMENTAL -> "Подсветка экспериментов" to "Однократная подсветка декоративной надписи."
    MotionEffect.UPDATE_SCAN -> "Проверка обновлений" to "Бегущий рисунок во время проверки."
    MotionEffect.STUDIO_GLYPH -> "Предпросмотр Glyph" to "Яркость матрицы следует за звуком."
    MotionEffect.STUDIO_EQ -> "Кривая эквалайзера" to "Кривая АЧХ плавно меняет форму."
    MotionEffect.STUDIO_METER -> "Индикатор сигнала" to "Уровень быстро поднимается и плавно опускается."
    MotionEffect.STUDIO_COMPRESSOR -> "Индикатор компрессора" to "Плавное отображение снижения усиления."
    MotionEffect.STUDIO_NUMBERS -> "Скорость и тон" to "Регулятор и числовое значение меняются плавно."
    MotionEffect.STUDIO_DSP_STATUS -> "Состояние DSP" to "Цвет отражает состояние движка."
    MotionEffect.STUDIO_CROSSFADE -> "График кроссфейда" to "Кривые усиления и маркер перекрытия треков."
    MotionEffect.STUDIO_ACOUSTIC -> "Акустическая коррекция" to "Сравнение исходной и скорректированной АЧХ."
    MotionEffect.STUDIO_DNA -> "Диаграмма Audio DNA" to "Форма диаграммы меняется вместе с данными трека."
}

private fun MotionCurve.russianLabel(): String = when (this) {
    MotionCurve.DEFAULT -> "По умолчанию"
    MotionCurve.LINEAR -> "Линейная"
    MotionCurve.EASE_IN_OUT -> "Старт и финиш"
    MotionCurve.EASE_IN -> "Мягкий старт"
    MotionCurve.EASE_OUT -> "Мягкий финиш"
}
