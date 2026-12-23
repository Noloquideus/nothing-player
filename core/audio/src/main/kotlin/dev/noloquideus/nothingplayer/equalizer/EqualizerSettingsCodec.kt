package dev.noloquideus.nothingplayer.equalizer

/** Stable, backward-compatible representation for per-track and per-playlist EQ. */
object EqualizerSettingsCodec {
    private const val VERSION = "v3"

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
        val isVersioned = raw.startsWith("v2|") || raw.startsWith("v3|")
        if (!isVersioned) {
            return EqualizerSettings(gains = raw.split(',').mapNotNull { it.toFloatOrNull() }
                .map { it.coerceIn(-1f, 1f) }.takeIf { it.isNotEmpty() } ?: List(10) { 0f })
        }
        val p = raw.split('|')
        val preserveVariableBands = p.firstOrNull() == VERSION
        fun b(i: Int, fallback: Boolean) = p.getOrNull(i)?.toBooleanStrictOrNull() ?: fallback
        fun f(i: Int, fallback: Float) = p.getOrNull(i)?.toFloatOrNull() ?: fallback
        fun floats(i: Int, fallback: List<Float>) = p.getOrNull(i)?.split(',')?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { if (preserveVariableBands) it.isNotEmpty() else it.size == 10 } ?: fallback
        val defaults = EqualizerSettings()
        val gains = floats(5, defaults.gains).map { it.coerceIn(-1f, 1f) }
        val bandCount = gains.size.coerceAtLeast(1)
        fun <T> normalize(values: List<T>, fallback: T): List<T> = List(bandCount) { values.getOrElse(it) { values.lastOrNull() ?: fallback } }
        val frequencies = normalize(floats(6, defaults.frequenciesHz).map { it.coerceIn(20f, 20_000f) }, DEFAULT_FREQUENCIES_HZ.first())
        val q = normalize(floats(7, defaults.q).map { it.coerceIn(.1f, 10f) }, 1f)
        val types = normalize(p.getOrNull(8)?.split(',')?.mapNotNull { runCatching { ParametricFilterType.valueOf(it) }.getOrNull() }.orEmpty(), ParametricFilterType.BELL)
        val enabled = normalize(p.getOrNull(9)?.split(',')?.map { it.toBooleanStrictOrNull() ?: true }.orEmpty(), true)
        return defaults.copy(
            enabled = b(1, defaults.enabled), androidAudioFx = b(2, defaults.androidAudioFx),
            parametric = b(3, defaults.parametric), preset = p.getOrNull(4)?.let { runCatching { EqualizerPreset.valueOf(it) }.getOrNull() } ?: defaults.preset,
            gains = gains, frequenciesHz = frequencies, q = q, filterTypes = types, bandEnabled = enabled,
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
