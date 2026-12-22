package dev.noloquideus.nothingplayer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.noloquideus.nothingplayer.ui.theme.LocalDesignState
import dev.noloquideus.nothingplayer.ui.theme.DesignFont
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.R

private val DotTitleStyle = TextStyle(
    fontFamily = FontFamily(Font(R.font.ndot55_regular)),
    fontWeight = FontWeight.Bold,
    fontSize = 26.sp,
    letterSpacing = 1.8.sp,
    color = Color.Unspecified,
)


@Composable
fun NothingDotTitle(text: String, modifier: Modifier = Modifier, compact: Boolean = false, color: Color = NothingWhite) {
    val design = LocalDesignState.current.active
    val value = text.uppercase().map { CyrillicDotMap[it] ?: it }.joinToString("")
    if (design.headingFont != DesignFont.NOTHING) {
        val family = when (design.headingFont) {
            DesignFont.MONO -> FontFamily.Monospace
            DesignFont.SERIF -> FontFamily.Serif
            else -> FontFamily.SansSerif
        }
        Text(text, modifier = modifier.semantics { contentDescription = text; heading() },
            color = color, fontFamily = family, fontWeight = FontWeight.Bold,
            fontSize = ((if (compact) 18f else 26f) * design.headingScale).sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    } else if (value.isNotEmpty() && value.all { it in DotGlyphs }) {
        BoxWithConstraints(modifier.fillMaxWidth().height(((if (compact) 24f else 32f) * design.headingScale).dp).semantics {
            contentDescription = text
            heading()
        }) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().fillMaxHeight()) {
                val rows = 7
                val columns = value.sumOf { DotGlyphs[it]!!.first().length + 1 } - 1
                val scale = minOf(size.width / columns, size.height / rows)
                val dot = (scale * 0.34f).coerceAtLeast(1.2f)
                val renderedWidth = columns * scale
                var cursor = (size.width - renderedWidth) / 2f
                value.forEach { char ->
                    val glyph = DotGlyphs[char]!!
                    glyph.forEachIndexed { row, bits ->
                        bits.forEachIndexed { column, on ->
                            if (on == '1') {
                                drawCircle(
                                    color = color,
                                    radius = dot,
                                    center = androidx.compose.ui.geometry.Offset(
                                        x = cursor + column * scale + scale / 2f,
                                        y = row * scale + scale / 2f,
                                    ),
                                    style = Fill,
                                )
                            }
                        }
                    }
                    cursor += (glyph.first().length + 1) * scale
                }
            }
        }
    } else {
        Text(value, modifier = modifier.semantics {
            contentDescription = text
            heading()
        }, color = color, style = DotTitleStyle.copy(fontSize = ((if (compact) 18f else 26f) * design.headingScale).sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val DotGlyphs: Map<Char, List<String>> = mapOf(
    ' ' to listOf("00000", "00000", "00000", "00000", "00000", "00000", "00000"),
    '/' to listOf("00001", "00010", "00100", "01000", "10000", "00000", "00000"),
    '&' to listOf("01100", "10010", "10100", "01000", "10101", "10010", "01101"),
    ',' to listOf("00000", "00000", "00000", "00000", "00100", "00100", "01000"),
    '.' to listOf("00000", "00000", "00000", "00000", "00000", "00100", "00100"),
    '-' to listOf("00000", "00000", "00000", "11111", "00000", "00000", "00000"),
    '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to listOf("01110", "10001", "00001", "00010", "00100", "01000", "11111"),
    '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to listOf("11111", "10000", "10000", "11110", "00001", "00001", "11110"),
    '6' to listOf("01110", "10000", "10000", "11110", "10001", "10001", "01110"),
    '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to listOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
).plus(
    ('A'..'Z').associateWith { char ->
        val glyphs = mapOf(
            'A' to listOf("01110", "10001", "10001", "11111", "10001", "10001", "10001"),
            'B' to listOf("11110", "10001", "10001", "11110", "10001", "10001", "11110"),
            'C' to listOf("01111", "10000", "10000", "10000", "10000", "10000", "01111"),
            'D' to listOf("11110", "10001", "10001", "10001", "10001", "10001", "11110"),
            'E' to listOf("11111", "10000", "10000", "11110", "10000", "10000", "11111"),
            'F' to listOf("11111", "10000", "10000", "11110", "10000", "10000", "10000"),
            'G' to listOf("01111", "10000", "10000", "10111", "10001", "10001", "01111"),
            'H' to listOf("10001", "10001", "10001", "11111", "10001", "10001", "10001"),
            'I' to listOf("11111", "00100", "00100", "00100", "00100", "00100", "11111"),
            'J' to listOf("00111", "00010", "00010", "00010", "00010", "10010", "01100"),
            'K' to listOf("10001", "10010", "10100", "11000", "10100", "10010", "10001"),
            'L' to listOf("10000", "10000", "10000", "10000", "10000", "10000", "11111"),
            'M' to listOf("10001", "11011", "10101", "10101", "10001", "10001", "10001"),
            'N' to listOf("10001", "11001", "10101", "10011", "10001", "10001", "10001"),
            'O' to listOf("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
            'P' to listOf("11110", "10001", "10001", "11110", "10000", "10000", "10000"),
            'Q' to listOf("01110", "10001", "10001", "10001", "10101", "10010", "01101"),
            'R' to listOf("11110", "10001", "10001", "11110", "10100", "10010", "10001"),
            'S' to listOf("01111", "10000", "10000", "01110", "00001", "00001", "11110"),
            'T' to listOf("11111", "00100", "00100", "00100", "00100", "00100", "00100"),
            'U' to listOf("10001", "10001", "10001", "10001", "10001", "10001", "01110"),
            'V' to listOf("10001", "10001", "10001", "10001", "10001", "01010", "00100"),
            'W' to listOf("10001", "10001", "10001", "10101", "10101", "11011", "10001"),
            'X' to listOf("10001", "10001", "01010", "00100", "01010", "10001", "10001"),
            'Y' to listOf("10001", "10001", "01010", "00100", "00100", "00100", "00100"),
            'Z' to listOf("11111", "00001", "00010", "00100", "01000", "10000", "11111"),
        )
        glyphs[char]!!
    },
)

private val CyrillicDotMap = mapOf(
    'А' to 'A', 'Б' to 'B', 'В' to 'B', 'Г' to 'G', 'Д' to 'D', 'Е' to 'E', 'Ё' to 'E',
    'Ж' to 'X', 'З' to '3', 'И' to 'N', 'Й' to 'N', 'К' to 'K', 'Л' to 'A', 'М' to 'M',
    'Н' to 'H', 'О' to 'O', 'П' to 'N', 'Р' to 'P', 'С' to 'C', 'Т' to 'T', 'У' to 'Y',
    'Ф' to 'O', 'Х' to 'X', 'Ц' to 'U', 'Ч' to '4', 'Ш' to 'W', 'Щ' to 'W', 'Ъ' to 'Ь',
    'Ы' to 'Y', 'Ь' to 'B', 'Э' to 'E', 'Ю' to 'U', 'Я' to 'R',
)

@Composable
fun NothingLabel(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.1.sp),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun NothingOutlineCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val design = LocalDesignState.current.active
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(design.tileRadius.dp),
        color = NothingSurface.copy(alpha = design.tileAlpha),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.72f)),
    ) { Column(Modifier.padding((design.tilePadding + 2f).dp), verticalArrangement = Arrangement.spacedBy(design.spacing.dp)) { content() } }
}

@Composable
fun NothingSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    dotText: Boolean = false,
    selectedColor: Color = NothingWhite,
    selectedContentColor: Color = Color.Black,
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(NothingSurfaceHigh, RoundedCornerShape(14.dp))
            .border(1.dp, NothingWhite.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            Surface(
                modifier = Modifier.weight(1f),
                onClick = { onSelected(index) },
                shape = RoundedCornerShape(11.dp),
                color = if (selected) selectedColor else Color.Transparent,
            ) {
                Box(Modifier.padding(vertical = if (dotText) 7.dp else 10.dp), contentAlignment = Alignment.Center) {
                    if (dotText) {
                        NothingDotTitle(
                            option,
                            compact = true,
                            color = if (selected) selectedContentColor else unselectedContentColor,
                        )
                    } else {
                        Text(
                            option.uppercase(),
                            color = if (selected) selectedContentColor else unselectedContentColor,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NothingPrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = NothingRed, contentColor = NothingWhite),
    ) { Text(text.uppercase(), style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun NothingSecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) { Text(text.uppercase(), style = MaterialTheme.typography.labelLarge) }
}
