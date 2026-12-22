package dev.noloquideus.nothingplayer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.settings.ColorPaletteRepository
import dev.noloquideus.nothingplayer.settings.RgbColors
import dev.noloquideus.nothingplayer.settings.tr
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val rgbPresets = listOf(
    0xFFFF101B.toInt(), 0xFFFFA52F.toInt(), 0xFFFFE34F.toInt(), 0xFF34D99A.toInt(),
    0xFF3998FF.toInt(), 0xFFB974FF.toInt(), 0xFFF4F3EF.toInt(), 0xFF171717.toInt(),
)

@Composable
internal fun RgbColorField(
    label: String, color: Int, modifier: Modifier = Modifier,
    onReset: (() -> Unit)? = null,
    preview: (@Composable (Int) -> Unit)? = null, onApply: (Int) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.weight(1f).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .35f))
                .border(1.dp, MaterialTheme.colorScheme.outline, shape)
                .clickable(role = Role.Button) { open = true }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(Color(color)).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
            Column(Modifier.weight(1f)) {
                Text(tr(label), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(RgbColors.hex(color), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Choose color"), tint = MaterialTheme.colorScheme.primary)
        }
        if (onReset != null) TextButton(onClick = onReset) { Text(tr("Inherit")) }
    }
    if (open) RgbColorDialog(label, color, preview = preview, onDismiss = { open = false }, onApply = { onApply(it); open = false })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RgbColorDialog(label: String, initial: Int, preview: (@Composable (Int) -> Unit)?, onDismiss: () -> Unit, onApply: (Int) -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { ColorPaletteRepository(context) }
    val saved by repository.colors.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var color by rememberSaveable(initial) { mutableIntStateOf(RgbColors.opaque(initial)) }
    var hue by rememberSaveable(initial) { mutableFloatStateOf(rgbToHsv(initial)[0]) }
    val hsv = remember(color) { rgbToHsv(color) }
    val choose: (Int) -> Unit = { newColor ->
        color = RgbColors.opaque(newColor)
        val mapped = rgbToHsv(color)
        if (mapped[1] > .001f && mapped[2] > .001f) hue = mapped[0]
    }
    var showPalette by rememberSaveable { mutableStateOf(false) }
    var hex by remember(color) { mutableStateOf(RgbColors.hex(color)) }
    val parsed = RgbColors.parse(hex)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(label)) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 530.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp)).background(Color(color)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)))
                    Text(RgbColors.hex(color), style = MaterialTheme.typography.labelLarge)
                }
                preview?.invoke(color)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(!showPalette, { showPalette = false }, label = { Text("RGB") })
                    FilterChip(showPalette, { showPalette = true }, label = { Text(tr("Palette")) })
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { val selected = color; scope.launch { repository.save(selected) } }, enabled = parsed != null && color !in saved && saved.size < RgbColors.MAX_SAVED) { Text(tr(if (color in saved) "Color saved" else "Save color")) }
                }
                if (!showPalette) {
                SaturationValuePad(hue, hsv[1], hsv[2]) { saturation, value ->
                    color = Color.hsv(hue.coerceAtMost(359.999f), saturation, value).toArgb()
                }
                HueSpectrum(hue) { h -> hue = h; color = Color.hsv(h.coerceAtMost(359.999f), hsv[1], hsv[2]).toArgb() }
                Text(tr("RGB channels"), style = MaterialTheme.typography.titleSmall)
                RgbChannel("R", RgbColors.channel(color, 16), Color(0xFFFF4444)) { choose(RgbColors.withChannel(color, 16, it)) }
                RgbChannel("G", RgbColors.channel(color, 8), Color(0xFF30C879)) { choose(RgbColors.withChannel(color, 8, it)) }
                RgbChannel("B", RgbColors.channel(color, 0), Color(0xFF398DFF)) { choose(RgbColors.withChannel(color, 0, it)) }
                OutlinedTextField(
                    value = hex, onValueChange = { text -> hex = text.take(7); RgbColors.parse(hex)?.let(choose) },
                    label = { Text("HEX") }, singleLine = true, isError = parsed == null, modifier = Modifier.fillMaxWidth(),
                )
                } else {
                Text(tr("Color presets"), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    rgbPresets.forEach { swatch -> RgbSwatch(swatch, color == swatch) { choose(swatch) } }
                }
                HorizontalDivider()
                Text(tr("Saved colors"), style = MaterialTheme.typography.titleMedium)
                Text(tr("Saved colors are shared across all color settings."), style = MaterialTheme.typography.bodySmall)
                if (saved.isEmpty()) Text(tr("No saved colors yet."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    saved.forEach { swatch -> RgbSwatch(swatch, color == swatch) { choose(swatch) } }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(
                        onClick = { val selected = color; scope.launch { repository.save(selected) } },
                        enabled = parsed != null && color !in saved && saved.size < RgbColors.MAX_SAVED,
                        modifier = Modifier.weight(1f),
                    ) { Text(tr(if (color in saved) "Color saved" else "Save color")) }
                    if (color in saved) TextButton(onClick = { val selected = color; scope.launch { repository.remove(selected) } }) { Text(tr("Remove color")) }
                }
                if (saved.size >= RgbColors.MAX_SAVED) Text(tr("Palette is full. Remove a saved color to add another."), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { Button(onClick = { onApply(color) }, enabled = parsed != null) { Text(tr("Apply")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("CANCEL")) } },
    )
}

@Composable
private fun HueSpectrum(hue: Float, change: (Float) -> Unit) {
    val latest by rememberUpdatedState(change)
    val gradient = remember { Brush.horizontalGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)) }
    Canvas(
        Modifier.fillMaxWidth().height(36.dp)
            .semantics {
                contentDescription = "Hue"
                progressBarRangeInfo = ProgressBarRangeInfo(hue, 0f..360f)
                setProgress { latest(it.coerceIn(0f, 360f)); true }
            }
            .pointerInput(Unit) { detectTapGestures { point -> latest((point.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) * 360f) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { point -> latest((point.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) * 360f) },
                    onHorizontalDrag = { pointer, _ -> pointer.consume(); latest((pointer.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) * 360f) },
                )
            },
    ) {
        val trackHeight = 16.dp.toPx()
        drawRoundRect(gradient, Offset(0f, (size.height - trackHeight) / 2f), Size(size.width, trackHeight), CornerRadius(trackHeight / 2f))
        val r = 9.dp.toPx()
        val point = Offset((size.width * hue / 360f).coerceIn(r, size.width - r), size.height / 2f)
        drawCircle(Color.hsv(hue.coerceAtMost(359.999f), 1f, 1f), r, point)
        drawCircle(Color.Black, r, point, style = Stroke(3.dp.toPx()))
        drawCircle(Color.White, r, point, style = Stroke(1.7.dp.toPx()))
    }
}

@Composable
private fun SaturationValuePad(hue: Float, saturation: Float, value: Float, change: (Float, Float) -> Unit) {
    val latest by rememberUpdatedState(change)
    val color = Color.hsv(hue.coerceAtMost(359.999f), 1f, 1f)
    val horizontal = remember(color) { Brush.horizontalGradient(listOf(Color.White, color)) }
    val vertical = remember { Brush.verticalGradient(listOf(Color.Transparent, Color.Black)) }
    Canvas(
        Modifier.fillMaxWidth().height(116.dp).clip(RoundedCornerShape(12.dp))
            .semantics { contentDescription = "Saturation and brightness" }
            .pointerInput(Unit) {
                detectTapGestures { point ->
                    latest((point.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f), (1f - point.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { point -> latest((point.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f), (1f - point.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)) },
                    onDrag = { pointer, _ ->
                        pointer.consume()
                        latest((pointer.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f), (1f - pointer.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f))
                    },
                )
            }
    ) {
        drawRect(horizontal)
        drawRect(vertical)
        val radius = 7.dp.toPx()
        val point = Offset((saturation * size.width).coerceIn(radius, size.width - radius), ((1f - value) * size.height).coerceIn(radius, size.height - radius))
        drawCircle(Color.Black, radius, point, style = Stroke(3.dp.toPx()))
        drawCircle(Color.White, radius, point, style = Stroke(1.7.dp.toPx()))
    }
}

@Composable
private fun RgbChannel(label: String, value: Int, tint: Color, change: (Int) -> Unit) {
    var draft by remember(value) { mutableStateOf(value.toString()) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = tint, style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(20.dp))
        Slider(
            value = value.toFloat(), onValueChange = { change(it.roundToInt()) }, valueRange = 0f..255f,
            colors = SliderDefaults.colors(thumbColor = tint, activeTrackColor = tint),
            modifier = Modifier.weight(1f).semantics { contentDescription = "RGB $label" },
        )
        OutlinedTextField(
            draft, { input ->
                if (input.length <= 3 && input.all { it.isDigit() } && (input.toIntOrNull() ?: 0) <= 255) {
                    draft = input
                    input.toIntOrNull()?.let(change)
                }
            }, singleLine = true, label = { Text(label) }, modifier = Modifier.width(80.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}

@Composable
private fun RgbSwatch(color: Int, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val brightness = .299f * RgbColors.channel(color, 16) + .587f * RgbColors.channel(color, 8) + .114f * RgbColors.channel(color, 0)
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(Color(color))
            .border(if (selected) 2.dp else 1.dp, if (selected) scheme.onSurface else scheme.outline, CircleShape)
            .semantics { contentDescription = RgbColors.hex(color) }.selectable(selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp), tint = if (brightness > 128f) Color.Black else Color.White)
    }
}

private fun rgbToHsv(color: Int): FloatArray = FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) }
