package dev.noloquideus.nothingplayer.glyph

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

/** The official SDK device identifier is deliberately separate from the UI name. */
enum class GlyphPhoneProfile(val title: String, val sdkDevice: String?, val matrixSide: Int, val zoneCount: Int) {
    PHONE_4A_PRO("Phone (4a) Pro", "A069P", 13, 0),
    PHONE_3("Phone (3)", "A024", 25, 0),
    PHONE_1("Phone (1)", "A063", 0, 15),
    PHONE_2("Phone (2)", "A065", 0, 33),
    PHONE_2A("Phone (2a)", "A142", 0, 26),
    PHONE_2A_PLUS("Phone (2a) Plus", "A142P", 0, 26),
    PHONE_3A("Phone (3a)", "A059", 0, 36),
    PHONE_3A_PRO("Phone (3a) Pro", "A059", 0, 36),
    PHONE_4A("Phone (4a)", "A069", 0, 6),
    PHONE_4B("Phone (4b)", "A009P", 0, 4),
    // The phone has a single Glyph Light, but the current public SDK has no
    // registration or channel mapping for it. Its preview is not hardware support.
    PHONE_3A_LITE("Phone (3a) Lite", null, 0, 1);

    val hasHardwareSdk: Boolean get() = sdkDevice != null
    val isMatrix: Boolean get() = matrixSide > 0
    val isBar: Boolean get() = this == PHONE_4A || this == PHONE_4B
    val cellCount: Int get() = if (isMatrix) matrixSide * matrixSide else zoneCount

    fun matchesDevice(detected: GlyphPhoneProfile?): Boolean =
        sdkDevice != null && sdkDevice == detected?.sdkDevice

    companion object {
        val DEFAULT = PHONE_4A_PRO
        fun fromStored(value: String?): GlyphPhoneProfile = entries.firstOrNull { it.name == value } ?: DEFAULT
    }
}

/** Normalized illustrative positions; list index is the official SDK channel.
 * The patterns remain authored in the portable 13x13 canvas. */
data class GlyphZone(val x: Float, val y: Float)

object GlyphDeviceRenderer {
    private fun arc(count: Int, cx: Float, cy: Float, rx: Float, ry: Float, from: Float, to: Float): List<GlyphZone> =
        List(count) { i ->
            val angle = Math.toRadians((from + (to - from) * i / (count - 1).coerceAtLeast(1)).toDouble())
            GlyphZone(cx + rx * cos(angle).toFloat(), cy + ry * sin(angle).toFloat())
        }

    private fun vertical(count: Int, x: Float, start: Float, end: Float): List<GlyphZone> =
        List(count) { GlyphZone(x, start + (end - start) * it / (count - 1).coerceAtLeast(1)) }

    private val phone1 = listOf(GlyphZone(.20f, .20f), GlyphZone(.78f, .17f)) +
        arc(4, .5f, .49f, .32f, .26f, 20f, 290f) + listOf(GlyphZone(.78f, .78f)) + vertical(8, .5f, .94f, .69f)
    private val phone2 = listOf(GlyphZone(.15f, .16f), GlyphZone(.30f, .16f), GlyphZone(.79f, .17f)) +
        arc(16, .5f, .48f, .32f, .26f, 45f, 225f) + arc(5, .5f, .48f, .32f, .26f, 240f, 390f) +
        listOf(GlyphZone(.80f, .78f)) + vertical(8, .5f, .94f, .69f)
    private val phone2a = arc(24, .5f, .45f, .34f, .26f, 145f, 350f) +
        listOf(GlyphZone(.78f, .16f), GlyphZone(.22f, .16f))
    private val phone3a = arc(20, .5f, .40f, .33f, .27f, 145f, 350f) +
        vertical(11, .16f, .16f, .73f) + arc(5, .68f, .36f, .25f, .22f, 45f, 225f)
    private val phone4a = vertical(6, .5f, .12f, .88f)
    private val phone4b = vertical(4, .5f, .12f, .88f)

    fun zones(profile: GlyphPhoneProfile): List<GlyphZone> = when (profile) {
        GlyphPhoneProfile.PHONE_1 -> phone1
        GlyphPhoneProfile.PHONE_2 -> phone2
        GlyphPhoneProfile.PHONE_2A, GlyphPhoneProfile.PHONE_2A_PLUS -> phone2a
        GlyphPhoneProfile.PHONE_3A, GlyphPhoneProfile.PHONE_3A_PRO -> phone3a
        GlyphPhoneProfile.PHONE_4A -> phone4a
        GlyphPhoneProfile.PHONE_4B -> phone4b
        GlyphPhoneProfile.PHONE_3A_LITE -> listOf(GlyphZone(.5f, .3f))
        else -> emptyList()
    }

    private fun clean(value: Float) = if (value.isFinite()) value.coerceIn(0f, 1f) else 0f

    /** Bilinear resampling keeps the default 4a Pro frame unchanged. */
    private fun sample(frame: GlyphFrame, x: Float, y: Float): Float {
        val fx = x.coerceIn(0f, 1f) * (frame.width - 1)
        val fy = y.coerceIn(0f, 1f) * (frame.height - 1)
        val x0 = fx.toInt(); val y0 = fy.toInt()
        val x1 = (x0 + 1).coerceAtMost(frame.width - 1); val y1 = (y0 + 1).coerceAtMost(frame.height - 1)
        fun at(xx: Int, yy: Int) = clean(frame.brightness[yy * frame.width + xx])
        val top = at(x0, y0) * (1f - (fx - x0)) + at(x1, y0) * (fx - x0)
        val bottom = at(x0, y1) * (1f - (fx - x0)) + at(x1, y1) * (fx - x0)
        return top * (1f - (fy - y0)) + bottom * (fy - y0)
    }

    fun matrix(frame: GlyphFrame, profile: GlyphPhoneProfile): GlyphFrame {
        val side = profile.matrixSide
        require(side > 0)
        if (frame.nativeProfile != null && frame.nativeProfile != profile) return GlyphFrame.blank(side)
        if (frame.width == side && frame.height == side) return frame
        return GlyphFrame(side, side, List(side * side) { index -> sample(frame, (index % side).toFloat() / (side - 1), (index / side).toFloat() / (side - 1)) })
    }

    fun zoneLevels(frame: GlyphFrame, profile: GlyphPhoneProfile): List<Float> {
        frame.nativeProfile?.let { native ->
            return if (native == profile && frame.brightness.size == profile.zoneCount) frame.brightness.map(::clean)
            else List(profile.zoneCount) { 0f }
        }
        return zones(profile).map { zone ->
        when {
            profile.zoneCount == 1 -> frame.brightness.maxOf(::clean)
            profile.isBar -> (0 until frame.width).maxOf { x -> sample(frame, x.toFloat() / (frame.width - 1).coerceAtLeast(1), zone.y) }
            else -> maxOf(sample(frame, zone.x, zone.y), sample(frame, zone.x - .06f, zone.y),
                sample(frame, zone.x + .06f, zone.y), sample(frame, zone.x, zone.y - .06f), sample(frame, zone.x, zone.y + .06f))
        }
        }
    }

    // The legacy SDK's own default channel brightness is 4000; the matrix API
    // takes 0..255. Never send matrix dimensions or brightness to a legacy device.
    fun hardwareValues(frame: GlyphFrame, profile: GlyphPhoneProfile, intensity: Float): IntArray =
        if (profile.isMatrix) matrix(frame, profile).asBrightnessArray(clean(intensity))
        else zoneLevels(frame, profile).map { (it * clean(intensity) * 4000f).roundToInt().coerceIn(0, 4000) }.toIntArray()
}
