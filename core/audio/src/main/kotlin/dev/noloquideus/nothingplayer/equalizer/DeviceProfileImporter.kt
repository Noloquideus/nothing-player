package dev.noloquideus.nothingplayer.equalizer

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.pow

enum class DeviceProfileSource { BUILTIN, AUTO_EQ, OPRA, SPINORAMA, USER }

data class ImportedDeviceProfile(val name: String, val deviceKind: String, val deviceAddress: String = "", val source: DeviceProfileSource, val settings: EqualizerSettings)

object DeviceProfileImporter {
    data class MeasurementData(
        val name: String,
        val sourceFormat: String,
        val pairs: List<Pair<Float, Float>>,
        val profile: ImportedDeviceProfile,
    )

    fun parseMeasurementData(displayName: String, raw: String, options: AutoEqRustNative.Options = AutoEqRustNative.Options()): MeasurementData {
        val pairs = extractMeasurementPairs(raw)
        val profile = parseMeasurementProfile(displayName, raw, options)
        val format = if (raw.trimStart().startsWith("{")) "JSON" else displayName.substringAfterLast('.', "TEXT").uppercase()
        return MeasurementData(displayName.substringBeforeLast('.').ifBlank { "Measurement" }, format, pairs, profile)
    }

    fun parseMeasurementProfile(displayName: String, raw: String, options: AutoEqRustNative.Options = AutoEqRustNative.Options()): ImportedDeviceProfile {
        val name = displayName.substringBeforeLast('.').ifBlank { "Generated profile" }
        return ImportedDeviceProfile(name, "bluetooth", source = DeviceProfileSource.USER, settings = parseMeasurement(raw, options, strict = true).copy(enabled = true, parametric = true, selectedEngine = AudioEngineType.NOTHING_DSP))
    }

    fun parse(
        displayName: String,
        raw: String,
        autoEqOptions: AutoEqRustNative.Options = AutoEqRustNative.Options(),
    ): ImportedDeviceProfile {
        val lower = (displayName + " " + raw.take(500)).lowercase()
        val source = when {
            "opra" in lower -> DeviceProfileSource.OPRA
            "spinorama" in lower || "cea2034" in lower || "frd" in displayName.lowercase() -> DeviceProfileSource.SPINORAMA
            Regex("(?im)^\\s*(preamp|filter\\s+\\d+)\\s*:").containsMatchIn(raw) -> DeviceProfileSource.AUTO_EQ
            else -> DeviceProfileSource.USER
        }
        val name = Regex("(?im)^(?:name|model|headphone):\\s*(.+)$").find(raw)?.groupValues?.get(1)?.trim()
            ?: displayName.substringBeforeLast('.').ifBlank { "Imported device" }
        val settings = when (source) {
            DeviceProfileSource.AUTO_EQ, DeviceProfileSource.OPRA -> parseAutoEq(raw)
            DeviceProfileSource.SPINORAMA -> parseMeasurement(raw, autoEqOptions, strict = true)
            else -> error("Unsupported preset format. Import an AutoEQ preset or a measured frequency-response file.")
        }
        return ImportedDeviceProfile(name, "bluetooth", source = source, settings = settings.copy(enabled = true, parametric = true, selectedEngine = AudioEngineType.NOTHING_DSP))
    }

    private fun parseAutoEq(raw: String): EqualizerSettings {
        if (raw.trimStart().startsWith("{")) {
            // Keep this parser platform-neutral: importing a preset is also used
            // by local JVM tests, where Android's JSONObject methods are stubs.
            val bandsText = Regex("\\\"bands\\\"\\s*:\\s*\\[(.*?)]", RegexOption.DOT_MATCHES_ALL).find(raw)?.groupValues?.get(1)
                ?: error("JSON preset has no bands array")
            val bandObjects = Regex("\\{([^{}]*)}").findAll(bandsText).map { it.groupValues[1] }.toList()
            require(bandObjects.size in 1..64) { "Preset must contain between 1 and 64 filters" }
            val parsed = bandObjects.mapIndexed { index, band ->
                fun number(key: String) = Regex("\\\"$key\\\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)").find(band)?.groupValues?.get(1)?.toFloatOrNull()
                val frequency = number("frequency") ?: error("Filter ${index + 1} has no frequency")
                val gain = number("gain_db") ?: error("Filter ${index + 1} has no gain")
                val q = number("q") ?: 1f
                require(frequency in 20f..20_000f && gain.isFinite() && q.isFinite()) { "Filter ${index + 1} has invalid frequency, gain or Q" }
                val type = Regex("\\\"type\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"").find(band)?.groupValues?.get(1)
                    ?: error("Filter ${index + 1} has no type")
                Triple(frequency, gain, q) to parseFilterType(type, index + 1)
            }
            val preamp = Regex("\\\"(?:gain_db|preamp_db)\\\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)").find(raw.substringBefore("\"bands\""))?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
            validateImportedPeq(preamp, parsed.map { it.first })
            return EqualizerSettings(
                preampDb = preamp.coerceIn(-12f, 6f),
                gains = parsed.map { (band, _) -> (band.second / 12f).coerceIn(-1f, 1f) },
                frequenciesHz = parsed.map { it.first.first }, q = parsed.map { it.first.third.coerceIn(.1f, 10f) },
                filterTypes = parsed.map { it.second }, bandEnabled = List(parsed.size) { true }, preset = EqualizerPreset.CUSTOM,
            )
        }
        val preamp = Regex("(?im)^preamp\\s*:\\s*(-?[0-9.]+)").find(raw)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
        Regex("(?im)^filter\\s+\\d+\\s*:\\s*(?:on|off)\\s+([^\\s]+)").findAll(raw).forEach { match ->
            val type = match.groupValues[1].lowercase()
            require(type in setOf("pk", "peaking", "lsc", "hsc", "ls", "hs")) { "Unsupported AutoEQ filter type: ${match.groupValues[1]}" }
        }
        val peq = Regex("(?im)^filter\\s+\\d+\\s*:\\s*(on|off)\\s+(pk|peaking|lsc|hsc|ls|hs)\\s+fc\\s+([0-9.]+)\\s+hz\\s+gain\\s+(-?[0-9.]+)\\s+db\\s+q\\s+([0-9.]+)").findAll(raw).mapNotNull { match ->
            val frequency = match.groupValues[3].toFloatOrNull() ?: return@mapNotNull null
            val gain = match.groupValues[4].toFloatOrNull() ?: return@mapNotNull null
            val q = match.groupValues[5].toFloatOrNull() ?: return@mapNotNull null
            if (frequency !in 20f..20_000f || !gain.isFinite() || q <= 0f) return@mapNotNull null
            Triple(frequency, gain, q) to Pair(match.groupValues[1].equals("on", true), when (match.groupValues[2].lowercase()) {
                "lsc", "ls" -> ParametricFilterType.LOW_SHELF
                "hsc", "hs" -> ParametricFilterType.HIGH_SHELF
                else -> ParametricFilterType.BELL
            })
        }.toList()
        if (peq.isNotEmpty()) {
            validateImportedPeq(preamp, peq.map { it.first })
            return EqualizerSettings(
            preampDb = preamp.coerceIn(-12f, 6f), gains = peq.map { (band, _) -> (band.second / 12f).coerceIn(-1f, 1f) },
            frequenciesHz = peq.map { it.first.first }, q = peq.map { it.first.third.coerceIn(.1f, 10f) },
            filterTypes = peq.map { it.second.second }, bandEnabled = peq.map { it.second.first }, preset = EqualizerPreset.CUSTOM,
        )
        }
        val gains = MutableList(10) { 0f }
        val filters = Regex("(?im)^filter\\s+\\d+\\s*:\\s*(?:on\\s+)?(?:pk|peaking)\\s+fc\\s+([0-9.]+)\\s+hz\\s+gain\\s+(-?[0-9.]+)").findAll(raw)
        filters.forEach { match ->
            val frequency = match.groupValues[1].toFloatOrNull() ?: return@forEach
            val gain = match.groupValues[2].toFloatOrNull() ?: return@forEach
            val index = DEFAULT_FREQUENCIES_HZ.indices.minByOrNull { kotlin.math.abs(kotlin.math.ln(DEFAULT_FREQUENCIES_HZ[it] / frequency)) } ?: return@forEach
            gains[index] = (gains[index] + gain).coerceIn(-12f, 12f)
        }
        if (filters.count() == 0) {
            val values = Regex("(?m)^\\s*([0-9]+(?:\\.[0-9]+)?)\\s*[,;\\t ]+(-?[0-9]+(?:\\.[0-9]+)?)\\s*$").findAll(raw).toList()
            values.forEach { m ->
                val f = m.groupValues[1].toFloatOrNull() ?: return@forEach
                val g = m.groupValues[2].toFloatOrNull() ?: return@forEach
                val i = DEFAULT_FREQUENCIES_HZ.indices.minByOrNull { kotlin.math.abs(kotlin.math.ln(DEFAULT_FREQUENCIES_HZ[it] / f)) } ?: return@forEach
                gains[i] = g.coerceIn(-12f, 12f)
            }
        }
        return EqualizerSettings(preampDb = preamp.coerceIn(-12f, 6f), gains = gains.map { it / 12f }, preset = EqualizerPreset.CUSTOM)
    }

    private fun parseFilterType(raw: String, index: Int): ParametricFilterType = when (raw.trim().lowercase()) {
        "low_shelf", "lowshelf", "lsc", "ls" -> ParametricFilterType.LOW_SHELF
        "high_shelf", "highshelf", "hsc", "hs" -> ParametricFilterType.HIGH_SHELF
        "bell", "peak", "peaking", "pk", "peak_dip" -> ParametricFilterType.BELL
        else -> error("Unsupported filter type at position $index: $raw")
    }

    private fun validateImportedPeq(preamp: Float, bands: List<Triple<Float, Float, Float>>) {
        require(preamp.isFinite() && preamp in -12f..6f) { "Preset preamp is outside the supported -12 to +6 dB range" }
        require(bands.all { (_, gain, q) -> gain.isFinite() && gain in -12f..12f && q.isFinite() && q in .1f..10f }) {
            "Preset contains a filter outside the supported gain or Q range"
        }
    }

    private fun parseMeasurement(raw: String, options: AutoEqRustNative.Options, strict: Boolean = false): EqualizerSettings {
        val pairs = extractMeasurementPairs(raw)
        if (strict) require(pairs.size >= 10) { "Measurement needs at least 10 frequency points" }
        if (pairs.size >= 10) {
            return optimizeMeasurement(pairs.map { it.first }, pairs.map { it.second }, options)
        }
        if (strict) error("AutoEQ optimization failed; measurement was not saved as a preset")
        val gains = MutableList(10) { 0f }
        pairs.forEach { (f, g) ->
            val index = DEFAULT_FREQUENCIES_HZ.indices.minByOrNull { kotlin.math.abs(kotlin.math.ln(DEFAULT_FREQUENCIES_HZ[it] / f)) } ?: return@forEach
            gains[index] = g.coerceIn(-12f, 12f)
        }
        return EqualizerSettings(gains = gains.map { it / 12f }, preset = EqualizerPreset.CUSTOM)
    }

    fun optimizeMeasurement(frequenciesHz: List<Float>, responseDb: List<Float>, options: AutoEqRustNative.Options): EqualizerSettings {
        require(frequenciesHz.size == responseDb.size && frequenciesHz.size >= 10) { "Measurement needs at least 10 frequency points" }
        val fitted = AutoEqRustNative.optimize(frequenciesHz.toFloatArray(), responseDb.toFloatArray(), options)
            ?: error("AutoEQ optimization failed; no correction was generated")
        require(fitted.size == options.filterCount.coerceIn(1, 16) * 3) { "AutoEQ returned an invalid filter set" }
        val bands = fitted.toList().chunked(3)
        val fittedSettings = EqualizerSettings(
            gains = bands.map { (it[1] / 12f).coerceIn(-1f, 1f) },
            frequenciesHz = bands.map { it[0].coerceIn(20f, 20_000f) },
            q = bands.map { it[2].coerceIn(.1f, 10f) },
            filterTypes = List(bands.size) { ParametricFilterType.BELL },
            preset = EqualizerPreset.CUSTOM,
        )
        return fittedSettings.copy(preampDb = estimatedPreamp(fittedSettings))
    }

    fun extractMeasurementPairs(raw: String): List<Pair<Float, Float>> {
        val textPairs = Regex("(?m)^\\s*([0-9]+(?:\\.[0-9]+)?)\\s*[,;\\t ]+(-?[0-9]+(?:\\.[0-9]+)?)").findAll(raw).mapNotNull { m ->
            val hz = m.groupValues[1].toFloatOrNull() ?: return@mapNotNull null
            val db = m.groupValues[2].toFloatOrNull() ?: return@mapNotNull null
            if (hz in 20f..20_000f && db.isFinite()) hz to db else null
        }.toList()
        val jsonPairs = runCatching { extractJsonPairs(JSONObject(raw)) }.getOrDefault(emptyList())
        return (textPairs + jsonPairs).filter { it.first in 20f..20_000f && it.second.isFinite() }
            .distinctBy { it.first }.sortedBy { it.first }
    }

    private fun extractJsonPairs(value: Any?): List<Pair<Float, Float>> {
        if (value is JSONObject) {
            val frequencyArray = listOf("frequency", "frequencies", "freq", "hz")
                .firstNotNullOfOrNull { key -> value.optJSONArray(key) }
            val responseArray = listOf("CEA2034", "cea2034", "Listening Window", "listening_window", "spl", "response", "values")
                .firstNotNullOfOrNull { key -> value.optJSONArray(key) }
            if (frequencyArray != null && responseArray != null) {
                val count = minOf(frequencyArray.length(), responseArray.length())
                val pairs = buildList {
                    for (i in 0 until count) {
                        val f = frequencyArray.optDouble(i, Double.NaN).toFloat()
                        val d = responseArray.optDouble(i, Double.NaN).toFloat()
                        if (f.isFinite() && d.isFinite()) add(f to d)
                    }
                }
                if (pairs.isNotEmpty()) return pairs
            }
            val frequencyKey = listOf("frequency", "freq", "hz").firstOrNull { value.has(it) }
            val valueKey = listOf("value", "spl", "db", "level", "listening_window", "cea2034").firstOrNull { value.has(it) }
            if (frequencyKey != null && valueKey != null) {
                val f = value.optDouble(frequencyKey, Double.NaN).toFloat()
                val d = value.optDouble(valueKey, Double.NaN).toFloat()
                if (f.isFinite() && d.isFinite()) return listOf(f to d)
            }
            val result = mutableListOf<Pair<Float, Float>>()
            val keys = value.keys()
            while (keys.hasNext()) result += extractJsonPairs(value.opt(keys.next()))
            return result
        }
        if (value is JSONArray) {
            val result = mutableListOf<Pair<Float, Float>>()
            for (i in 0 until value.length()) result += extractJsonPairs(value.opt(i))
            return result
        }
        return emptyList()
    }

    private fun estimatedPreamp(settings: EqualizerSettings): Float {
        val peak = (0..2048).maxOf { index ->
            val hz = (20.0 * 1000.0.pow(index / 2048.0)).toFloat()
            FrequencyResponseCalculator.responseDb(settings.copy(preampDb = 0f), hz)
        }
        val required = -peak.coerceAtLeast(0f) - 1f
        require(required >= -12f) { "Correction needs more than 12 dB headroom; lower maximum boost" }
        return required.coerceAtMost(0f)
    }
}
