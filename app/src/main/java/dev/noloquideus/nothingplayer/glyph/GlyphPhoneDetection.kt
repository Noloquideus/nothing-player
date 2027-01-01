package dev.noloquideus.nothingplayer.glyph

import android.os.Build
import com.nothing.ketchum.Common

/** Model identity chooses the preview; only SDK-confirmed devices can receive hardware frames. */
internal object GlyphPhoneDetection {
    private val sdkProfile by lazy {
        runCatching {
            when {
                Common.is25111p() -> GlyphPhoneProfile.PHONE_4A_PRO
                Common.is23112() -> GlyphPhoneProfile.PHONE_3
                Common.is25131() -> GlyphPhoneProfile.PHONE_4B
                Common.is25111() -> GlyphPhoneProfile.PHONE_4A
                Common.is24111() -> GlyphPhoneProfile.PHONE_3A
                Common.is23113() -> GlyphPhoneProfile.PHONE_2A_PLUS
                Common.is23111() -> GlyphPhoneProfile.PHONE_2A
                Common.is22111() -> GlyphPhoneProfile.PHONE_2
                Common.is20111() -> GlyphPhoneProfile.PHONE_1
                else -> null
            }
        }.getOrNull()
    }
    val noGlyphModel: String? by lazy { GlyphPhoneIdentity.withoutGlyph(Build.MANUFACTURER, Build.MODEL) }
    val profile: GlyphPhoneProfile? by lazy {
        if (noGlyphModel != null) null
        else GlyphPhoneIdentity.fromModel(Build.MANUFACTURER, Build.MODEL) ?: sdkProfile
    }
    val hardwareProfile: GlyphPhoneProfile? by lazy { profile?.takeIf { it.matchesDevice(sdkProfile) } }
}
