package dev.noloquideus.nothingplayer.equalizer

/** Stable, backward-compatible representation for per-track and per-playlist EQ. */
object EqualizerSettingsCodec {
    private const val VERSION = "v2"

    fun encode(value: EqualizerSettings): String = listOf(
        VERSION, value.enabled, value.androidAudioFx, value.parametric, value.preset.name,
        value.gains.joinToString(","), value.frequenciesHz.joinToString(","), value.q.joinToString(","),
        value.filterTypes.joinToString(",") { it.name }, value.bandEnabled.joinToString(","),
        value.preampDb, value.bassBoostDb, value.loudnessEnabled, value.dynamicBassEnabled,
        value.clarityEnabled, value.compressorEnabled, value.compressorThresholdDb,
        value.compressorRatio, value.stereoWidth, value.limiterEnabled,
        value.selectedEngine.storageKey,
    ).joinToString("|")

    fun decode(raw: String?): EqualizerSettings {
        if (raw.isNullOrBlank()) return EqualizerSettings()
        if (!raw.startsWith("$VERSION|")) {
            return EqualizerSettings(gains = raw.split(',').mapNotNull { it.toFloatOrNull() }
                .map { it.coerceIn(-1f, 1f) }.takeIf { it.size == 10 } ?: List(10) { 0f })
        }
        val p = raw.split('|')
        fun b(i: Int, fallback: Boolean) = p.getOrNull(i)?.toBooleanStrictOrNull() ?: fallback
        fun f(i: Int, fallback: Float) = p.getOrNull(i)?.toFloatOrNull() ?: fallback
        fun floats(i: Int, fallback: List<Float>) = p.getOrNull(i)?.split(',')?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 10 } ?: fallback
        val defaults = EqualizerSettings()
        val types = p.getOrNull(8)?.split(',')?.mapNotNull { runCatching { ParametricFilterType.valueOf(it) }.getOrNull() }
            ?.takeIf { it.size == 10 } ?: defaults.filterTypes
        val enabled = p.getOrNull(9)?.split(',')?.map { it.toBooleanStrictOrNull() ?: true }
            ?.takeIf { it.size == 10 } ?: defaults.bandEnabled
        return defaults.copy(
            enabled = b(1, defaults.enabled), androidAudioFx = b(2, defaults.androidAudioFx),
            parametric = b(3, defaults.parametric), preset = p.getOrNull(4)?.let { runCatching { EqualizerPreset.valueOf(it) }.getOrNull() } ?: defaults.preset,
            gains = floats(5, defaults.gains), frequenciesHz = floats(6, defaults.frequenciesHz).map { it.coerceIn(20f, 20_000f) },
            q = floats(7, defaults.q).map { it.coerceIn(.1f, 10f) }, filterTypes = types, bandEnabled = enabled,
            preampDb = f(10, defaults.preampDb).coerceIn(-12f, 6f), bassBoostDb = f(11, defaults.bassBoostDb).coerceIn(0f, 6f),
            loudnessEnabled = b(12, defaults.loudnessEnabled), dynamicBassEnabled = b(13, defaults.dynamicBassEnabled),
            clarityEnabled = b(14, defaults.clarityEnabled), compressorEnabled = b(15, defaults.compressorEnabled),
            compressorThresholdDb = f(16, defaults.compressorThresholdDb).coerceIn(-36f, 0f),
            compressorRatio = f(17, defaults.compressorRatio).coerceIn(1f, 6f), stereoWidth = f(18, defaults.stereoWidth).coerceIn(.8f, 1.2f),
            limiterEnabled = b(19, defaults.limiterEnabled),
            selectedEngine = AudioEngineType.fromStorageKey(p.getOrNull(20))
                ?: AudioEngineType.fromLegacy(b(2, defaults.androidAudioFx), b(3, defaults.parametric)),
        )
    }
}
