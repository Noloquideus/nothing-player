package dev.noloquideus.nothingplayer.glyph

/** Published Android device catalogue IDs. SDK registration ID is a separate concern. */
object GlyphPhoneIdentity {
    private val byModel = mapOf(
        "A063" to GlyphPhoneProfile.PHONE_1,
        "A065" to GlyphPhoneProfile.PHONE_2, "AIN065" to GlyphPhoneProfile.PHONE_2,
        "A142" to GlyphPhoneProfile.PHONE_2A, "A142P" to GlyphPhoneProfile.PHONE_2A_PLUS,
        "A024" to GlyphPhoneProfile.PHONE_3,
        "A059" to GlyphPhoneProfile.PHONE_3A, "A059P" to GlyphPhoneProfile.PHONE_3A_PRO,
        "A001T" to GlyphPhoneProfile.PHONE_3A_LITE,
        "A069" to GlyphPhoneProfile.PHONE_4A, "A069P" to GlyphPhoneProfile.PHONE_4A_PRO,
        "A009P" to GlyphPhoneProfile.PHONE_4B,
    )
    fun fromModel(manufacturer: String, model: String): GlyphPhoneProfile? =
        if (manufacturer.trim().equals("Nothing", true)) byModel[model.trim().uppercase()] else null

    fun withoutGlyph(manufacturer: String, model: String): String? =
        if (manufacturer.trim().equals("Nothing", true) && model.trim().equals("A036", true)) "Phone (4c)" else null

    fun selected(stored: String?, detected: GlyphPhoneProfile?): GlyphPhoneProfile =
        GlyphPhoneProfile.entries.firstOrNull { it.name == stored } ?: detected ?: GlyphPhoneProfile.DEFAULT

    fun isAutomatic(stored: String?): Boolean = GlyphPhoneProfile.entries.none { it.name == stored }
}
