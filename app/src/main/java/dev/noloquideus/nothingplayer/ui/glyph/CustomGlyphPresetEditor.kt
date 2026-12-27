package dev.noloquideus.nothingplayer.ui.glyph

import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.ui.theme.NothingBlack
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.glyph.CustomGlyphPreset
import dev.noloquideus.nothingplayer.glyph.GlyphReaction
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.components.MatrixPreview
import dev.noloquideus.nothingplayer.ui.components.SectionCard
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.settings.tr

@Composable
fun CustomGlyphPresetEditor(
    initial: CustomGlyphPreset,
    isSaved: Boolean,
    onSave: (CustomGlyphPreset) -> Unit,
    onDelete: (() -> Unit)?,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var mask by remember(initial.id) { mutableStateOf(initial.mask) }
    var reaction by remember(initial.id) { mutableStateOf(initial.reaction) }
    var sensitivity by remember(initial.id) { mutableFloatStateOf(initial.sensitivity) }
    var smoothing by remember(initial.id) { mutableFloatStateOf(initial.smoothing) }
    var gridWidth by remember(initial.id) { mutableFloatStateOf(1f) }
    val scrollState = rememberScrollState()
    val profile = initial.editorProfile

    fun cellIndex(position: Offset): Int {
        val side = profile.matrixSide
        val cell = (gridWidth / side).coerceAtLeast(1f)
        val x = (position.x / cell).toInt().coerceIn(0, side - 1)
        val y = (position.y / cell).toInt().coerceIn(0, side - 1)
        return y * side + x
    }
    fun setCell(index: Int, value: Float) { if (mask[index] != value) mask = mask.toMutableList().also { it[index] = value } }
    fun toggle(index: Int) = setCell(index, if (mask[index] > .5f) 0f else 1f)

    Surface(color = NothingBlack) {
        ScreenChrome(tr("CUSTOM GLYPH."), tr("GLYPH STUDIO / EDITOR"), onBack) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(profile.title, color = NothingWhite)
                if (profile.isMatrix) {
                Text(tr("DRAW YOUR PATTERN") + " ${profile.matrixSide}×${profile.matrixSide}", color = NothingWhite)
                Canvas(
                    Modifier.fillMaxWidth()
                        .aspectRatio(1f)
                        .onSizeChanged { gridWidth = it.width.toFloat() }
                        .pointerInput(initial.id) {
                            detectTapGestures { toggle(cellIndex(it)) }
                        }
                        .pointerInput(initial.id) {
                            var brush = 1f
                            detectDragGestures(onDragStart = { position ->
                                val index = cellIndex(position)
                                brush = if (mask[index] > .5f) 0f else 1f
                                setCell(index, brush)
                            }) { change, _ ->
                                setCell(cellIndex(change.position), brush)
                            }
                        },
                ) {
                    val cell = size.width / profile.matrixSide
                    for (y in 0 until profile.matrixSide) for (x in 0 until profile.matrixSide) {
                        val lit = mask[y * profile.matrixSide + x] > 0.5f
                        drawCircle(
                            color = if (lit) NothingRed else Color(0xFF3A3A3A),
                            radius = cell * 0.27f,
                            center = Offset((x + 0.5f) * cell, (y + 0.5f) * cell),
                        )
                    }
                }
                } else {
                    Text(tr("SELECT GLYPH ZONES"), color = NothingWhite)
                    MatrixPreview(initial.copy(mask = mask).previewFrame(), Modifier.fillMaxWidth(), profile = profile)
                    (0 until profile.zoneCount).chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { index ->
                                FilterChip(selected = mask[index] > .5f, onClick = { toggle(index) },
                                    label = { Text("${index + 1}") }, modifier = Modifier.weight(1f))
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                Button(
                    onClick = { mask = List(profile.cellCount) { 0f } },
                    colors = ButtonDefaults.buttonColors(containerColor = NothingSurface),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(tr("CLEAR PATTERN")) }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(32) },
                    label = { Text(tr("Preset name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                SectionCard {
                    Text(tr("REACTION SOURCE"), color = NothingWhite)
                    GlyphReaction.entries.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { option ->
                                Surface(
                                    onClick = { reaction = option },
                                    modifier = Modifier.weight(1f),
                                    color = if (reaction == option) NothingRed else NothingSurface,
                                ) { Text(option.name, fontSize = 11.sp, color = NothingWhite, modifier = Modifier.padding(10.dp)) }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(tr("SENSITIVITY"), color = NothingWhite)
                        Text("${(sensitivity * 100).toInt()}%", color = NothingWhite)
                    }
                    Slider(value = sensitivity, onValueChange = { sensitivity = it }, valueRange = 0.05f..1f)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(tr("SMOOTHING"), color = NothingWhite)
                        Text("${(smoothing * 100).toInt()}%", color = NothingWhite)
                    }
                    Slider(value = smoothing, onValueChange = { smoothing = it }, valueRange = 0f..0.95f)
                }
                Button(
                    onClick = {
                        onSave(initial.copy(name = name, mask = mask, reaction = reaction, sensitivity = sensitivity, smoothing = smoothing))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NothingRed),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (isSaved) tr("SAVE CHANGES") else tr("SAVE PRESET")) }
                if (onDelete != null) {
                    Button(
                        onClick = onDelete,
                        colors = ButtonDefaults.buttonColors(containerColor = NothingSurface),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(tr("DELETE PRESET")) }
                }
            }
        }
    }
}
