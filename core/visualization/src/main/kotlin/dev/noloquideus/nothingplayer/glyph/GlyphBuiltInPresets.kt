package dev.noloquideus.nothingplayer.glyph

import kotlin.math.abs
import kotlin.math.hypot

/** Stable IDs mean a built-in can be referenced by per-track settings without
 * copying or rewriting the user's existing presets. */
object GlyphBuiltInPresets {
    private val presets = GlyphPhoneProfile.entries.associateWith(::create)
    fun forProfile(profile: GlyphPhoneProfile): List<CustomGlyphPreset> = presets.getValue(profile)
    fun isBuiltIn(id: String): Boolean = id.startsWith("builtin-glyph:")

    private fun create(profile: GlyphPhoneProfile): List<CustomGlyphPreset> {
        if (profile == GlyphPhoneProfile.DEFAULT) return emptyList()
        return List(3) { variant ->
            val mask = if (profile.isMatrix) {
                val side = profile.matrixSide
                val center = (side - 1) / 2f
                List(side * side) { index ->
                    val x = index % side; val y = index / side
                    val dx = x - center; val dy = y - center
                    val radius = hypot(dx, dy)
                    when (variant) {
                        0 -> if (abs(radius - center * .68f) < 1.8f) 1f else 0f
                        1 -> if (radius < center && abs(dy - dx * .4f) < 1.7f) 1f else 0f
                        else -> if (radius < center && y >= side - 4 - (x / 3 % 4) * 3 && x % 3 < 2) 1f else 0f
                    }
                }
            } else {
                val zones = GlyphDeviceRenderer.zones(profile)
                zones.mapIndexed { index, zone -> when (variant) {
                    0 -> 1f
                    1 -> if (index % 2 == 0) 1f else 0f
                    else -> if (zone.y >= .48f || profile.zoneCount == 1) 1f else .15f
                } }
            }
            CustomGlyphPreset(
                id = "builtin-glyph:${profile.name}:$variant",
                name = listOf("Full pulse", "Alternating beat", "Spectrum rise")[variant],
                mask = mask,
                reaction = listOf(GlyphReaction.PULSE, GlyphReaction.BEAT, GlyphReaction.SPECTRUM)[variant],
                phoneProfile = profile,
            )
        }
    }
}
