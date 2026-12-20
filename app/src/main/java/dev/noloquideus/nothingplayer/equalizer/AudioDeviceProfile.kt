package dev.noloquideus.nothingplayer.equalizer

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.pow

enum class DeviceProfileSource { BUILTIN, AUTO_EQ, OPRA, SPINORAMA, USER }

data class AudioOutputIdentity(
    val type: Int,
    val name: String,
    val address: String = "",
) {
    val kind: String
        get() = when (type) {
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "speaker"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET -> "bluetooth"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "wired"
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "usb"
            else -> "other"
        }
    val category: String
        get() = when (kind) {
            "bluetooth", "wired" -> "headphones"
            "speaker" -> "speaker"
            "usb" -> "usb"
            else -> "other"
        }
}

data class AudioDeviceProfile(
    val id: String,
    val name: String,
    val deviceKind: String,
    val deviceAddress: String = "",
    val source: DeviceProfileSource = DeviceProfileSource.USER,
    val settings: EqualizerSettings,
    val autoApply: Boolean = true,
    /** 0 disables the imported correction, 1 applies it at full strength. */
    val correctionStrength: Float = 1f,
)

data class AcousticMeasurement(
    val id: String,
    val name: String,
    val sourceFormat: String,
    val frequenciesHz: List<Float>,
    val responseDb: List<Float>,
    val createdAt: Long = System.currentTimeMillis(),
    val generatorOptions: AutoEqRustNative.Options? = null,
    val generatedProfileId: String? = null,
)

val AudioDeviceProfile.effectiveSettings: EqualizerSettings
    get() {
        val strength = correctionStrength.coerceIn(0f, 1f)
        return settings.copy(
            gains = settings.gains.map { it * strength },
            preampDb = settings.preampDb * strength,
            bassBoostDb = settings.bassBoostDb * strength,
        )
    }

/** Applies only the device correction layer over the selected track/global DSP profile. */
fun AudioDeviceProfile.applyCorrectionTo(base: EqualizerSettings): EqualizerSettings {
    val correction = effectiveSettings
    // Device correction is an independent DSP layer.  Do not merge bands by
    // their position: a track/global 31 Hz band and a device 80 Hz band are
    // different filters and must both survive with their own Q/type/enabled
    // values.
    return base.copy(
        gains = (base.gains + correction.gains).map { it.coerceIn(-1f, 1f) },
        frequenciesHz = base.frequenciesHz + correction.frequenciesHz,
        q = base.q + correction.q,
        filterTypes = base.filterTypes + correction.filterTypes,
        bandEnabled = base.bandEnabled + correction.bandEnabled,
        preampDb = (base.preampDb + correction.preampDb).coerceIn(-12f, 6f),
        bassBoostDb = (base.bassBoostDb + correction.bassBoostDb).coerceIn(0f, 6f),
    )
}

private val Context.deviceProfileStore by preferencesDataStore("audio_device_profiles")

class AudioDeviceProfileRepository(private val context: Context) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val output = MutableStateFlow(readOutput())
    private val handler = Handler(Looper.getMainLooper())
    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) { output.value = readOutput() }
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) { output.value = readOutput() }
    }

    init { audioManager?.registerAudioDeviceCallback(callback, handler) }

    val profiles: Flow<List<AudioDeviceProfile>> = context.deviceProfileStore.data.map { preferences ->
        decodeProfiles(preferences[PROFILES]).ifEmpty { builtins() }
    }
    val measurements: Flow<List<AcousticMeasurement>> = context.deviceProfileStore.data.map { decodeMeasurements(it[MEASUREMENTS]) }
    val generatorOptions: Flow<AutoEqRustNative.Options> = context.deviceProfileStore.data.map { preferences ->
        runCatching { decodeGeneratorOptions(JSONObject(preferences[GENERATOR_OPTIONS] ?: "{}")) }.getOrDefault(AutoEqRustNative.Options())
    }
    val selectedProfileId: Flow<String?> = context.deviceProfileStore.data.map { it[SELECTED_ID] }
    val currentOutput: Flow<AudioOutputIdentity> = output
    val activeProfile: StateFlow<AudioDeviceProfile?> = combine(profiles, selectedProfileId, currentOutput) { all, selected, current ->
        selected?.let { id -> all.firstOrNull { it.id == id } }
            ?: all.firstOrNull { it.autoApply && (it.deviceKind == current.kind || it.deviceKind == current.category) &&
                (it.deviceAddress.isBlank() || it.deviceAddress == current.address) }
            ?: all.firstOrNull { it.id == BUILTIN_SPEAKER_ID }
    }.stateIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default), SharingStarted.Eagerly, null)

    suspend fun selectProfile(id: String?) { context.deviceProfileStore.edit { preferences -> if (id == null) preferences.remove(SELECTED_ID) else preferences[SELECTED_ID] = id } }

    suspend fun saveGeneratorOptions(options: AutoEqRustNative.Options) {
        context.deviceProfileStore.edit { it[GENERATOR_OPTIONS] = encodeGeneratorOptions(options).toString() }
    }

    suspend fun importProfile(
        displayName: String,
        raw: String,
        deviceKind: String = "bluetooth",
        autoApply: Boolean = false,
        autoEqOptions: AutoEqRustNative.Options = AutoEqRustNative.Options(),
    ): AudioDeviceProfile {
        val parsed = withContext(Dispatchers.Default) { DeviceProfileImporter.parse(displayName, raw, autoEqOptions) }
        val profile = AudioDeviceProfile(
            id = UUID.randomUUID().toString(), name = parsed.name,
            deviceKind = deviceKind.ifBlank { parsed.deviceKind }, deviceAddress = parsed.deviceAddress,
            source = parsed.source, settings = parsed.settings,
            autoApply = autoApply,
        )
        context.deviceProfileStore.edit { preferences ->
            val current = decodeProfiles(preferences[PROFILES]).ifEmpty { builtins() }
            preferences[PROFILES] = encodeProfiles(current.filterNot { it.id == profile.id } + profile)
        }
        return profile
    }

    suspend fun importMeasurement(
        displayName: String,
        raw: String,
        deviceKind: String = "bluetooth",
        autoApply: Boolean = false,
        autoEqOptions: AutoEqRustNative.Options = AutoEqRustNative.Options(),
    ): AudioDeviceProfile {
        val parsedData = withContext(Dispatchers.Default) { DeviceProfileImporter.parseMeasurementData(displayName, raw, autoEqOptions) }
        return saveGeneratedMeasurement(parsedData, deviceKind, autoApply, autoEqOptions)
    }

    suspend fun saveGeneratedMeasurement(
        parsedData: DeviceProfileImporter.MeasurementData,
        deviceKind: String = "bluetooth",
        autoApply: Boolean = false,
        autoEqOptions: AutoEqRustNative.Options = AutoEqRustNative.Options(),
    ): AudioDeviceProfile {
        val parsed = parsedData.profile
        val profile = AudioDeviceProfile(UUID.randomUUID().toString(), parsed.name, deviceKind, source = DeviceProfileSource.USER, settings = parsed.settings, autoApply = autoApply)
        context.deviceProfileStore.edit { preferences ->
            val current = decodeProfiles(preferences[PROFILES]).ifEmpty { builtins() }
            preferences[PROFILES] = encodeProfiles(current + profile)
            val measurement = AcousticMeasurement(
                id = UUID.randomUUID().toString(), name = parsedData.name, sourceFormat = parsedData.sourceFormat,
                frequenciesHz = parsedData.pairs.map { it.first }, responseDb = parsedData.pairs.map { it.second },
                generatorOptions = autoEqOptions, generatedProfileId = profile.id,
            )
            preferences[MEASUREMENTS] = encodeMeasurements(decodeMeasurements(preferences[MEASUREMENTS]) + measurement)
        }
        return profile
    }

    suspend fun createVirtualProfile(name: String, deviceKind: String): AudioDeviceProfile {
        val profile = AudioDeviceProfile(
            id = UUID.randomUUID().toString(), name = name.trim().ifBlank { "Virtual device" },
            deviceKind = deviceKind, source = DeviceProfileSource.USER,
            settings = EqualizerSettings(), autoApply = false,
        )
        context.deviceProfileStore.edit { preferences ->
            val current = decodeProfiles(preferences[PROFILES]).ifEmpty { builtins() }
            preferences[PROFILES] = encodeProfiles(current + profile)
        }
        return profile
    }

    suspend fun setAutoApply(id: String, enabled: Boolean) {
        context.deviceProfileStore.edit { preferences ->
            val current = decodeProfiles(preferences[PROFILES]).ifEmpty { builtins() }
            preferences[PROFILES] = encodeProfiles(current.map { if (it.id == id) it.copy(autoApply = enabled) else it })
            if (!enabled && preferences[SELECTED_ID] == id) preferences.remove(SELECTED_ID)
        }
    }

    suspend fun updateProfile(id: String, name: String, deviceKind: String, correctionStrength: Float) {
        context.deviceProfileStore.edit { preferences ->
            val current = decodeProfiles(preferences[PROFILES]).ifEmpty { builtins() }
            preferences[PROFILES] = encodeProfiles(current.map {
                if (it.id == id) it.copy(
                    name = name.trim().ifBlank { it.name },
                    deviceKind = deviceKind,
                    correctionStrength = correctionStrength.coerceIn(0f, 1f),
                ) else it
            })
        }
    }

    suspend fun deleteProfile(id: String) {
        if (id in setOf(BUILTIN_SPEAKER_ID, BUILTIN_BLUETOOTH_ID, BUILTIN_WIRED_ID, BUILTIN_USB_ID)) return
        context.deviceProfileStore.edit { preferences ->
            preferences[PROFILES] = encodeProfiles(decodeProfiles(preferences[PROFILES]).filterNot { it.id == id })
            if (preferences[SELECTED_ID] == id) preferences.remove(SELECTED_ID)
        }
    }

    private fun readOutput(): AudioOutputIdentity {
        val devices = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
        val preferred = devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET }
            ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET }
            ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET }
            ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        return preferred?.let { AudioOutputIdentity(it.type, it.productName?.toString().orEmpty().ifBlank { "Audio output" }, it.address) }
            ?: AudioOutputIdentity(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "Phone speaker")
    }

    private fun builtins() = listOf(
        AudioDeviceProfile(BUILTIN_SPEAKER_ID, "Phone speaker", "speaker", source = DeviceProfileSource.BUILTIN, settings = EqualizerSettings(preset = EqualizerPreset.SPEAKER)),
        AudioDeviceProfile(BUILTIN_BLUETOOTH_ID, "Bluetooth headphones", "bluetooth", source = DeviceProfileSource.BUILTIN, settings = EqualizerSettings(preset = EqualizerPreset.BLUETOOTH)),
        AudioDeviceProfile(BUILTIN_WIRED_ID, "Wired headphones", "wired", source = DeviceProfileSource.BUILTIN, settings = EqualizerSettings(preset = EqualizerPreset.WIRED_HEADPHONES)),
        AudioDeviceProfile(BUILTIN_USB_ID, "USB DAC", "usb", source = DeviceProfileSource.BUILTIN, settings = EqualizerSettings(preset = EqualizerPreset.USB_DAC)),
    )

    private fun encodeProfiles(profiles: List<AudioDeviceProfile>): String = JSONArray().apply {
        profiles.forEach { profile -> put(JSONObject().apply {
            put("id", profile.id); put("name", profile.name); put("kind", profile.deviceKind)
            put("address", profile.deviceAddress); put("source", profile.source.name); put("auto", profile.autoApply)
            put("settings", EqualizerSettingsCodec.encode(profile.settings))
            put("correctionStrength", profile.correctionStrength)
        }) }
    }.toString()

    private fun decodeProfiles(raw: String?): List<AudioDeviceProfile> = runCatching {
        val array = JSONArray(raw ?: return emptyList())
        List(array.length()) { index -> array.getJSONObject(index).let { json ->
            AudioDeviceProfile(json.getString("id"), json.getString("name"), json.optString("kind", "other"), json.optString("address"),
                runCatching { DeviceProfileSource.valueOf(json.optString("source")) }.getOrDefault(DeviceProfileSource.USER),
                EqualizerSettingsCodec.decode(json.optString("settings")), json.optBoolean("auto", true),
                json.optDouble("correctionStrength", 1.0).toFloat().coerceIn(0f, 1f))
        } }
    }.getOrDefault(emptyList())

    private fun encodeMeasurements(measurements: List<AcousticMeasurement>): String = JSONArray().apply {
        measurements.forEach { measurement -> put(JSONObject().apply {
            put("id", measurement.id); put("name", measurement.name); put("format", measurement.sourceFormat); put("createdAt", measurement.createdAt)
            put("frequencies", JSONArray(measurement.frequenciesHz)); put("response", JSONArray(measurement.responseDb))
            measurement.generatedProfileId?.let { put("profileId", it) }
            measurement.generatorOptions?.let { put("generator", encodeGeneratorOptions(it)) }
        }) }
    }.toString()

    private fun decodeMeasurements(raw: String?): List<AcousticMeasurement> = runCatching {
        val array = JSONArray(raw ?: return emptyList())
        List(array.length()) { index -> array.getJSONObject(index).let { json ->
            val frequencies = json.optJSONArray("frequencies") ?: JSONArray()
            val response = json.optJSONArray("response") ?: JSONArray()
            val count = minOf(frequencies.length(), response.length())
            AcousticMeasurement(
                id = json.optString("id", UUID.randomUUID().toString()), name = json.optString("name", "Measurement"),
                sourceFormat = json.optString("format", "TEXT"), frequenciesHz = List(count) { frequencies.optDouble(it).toFloat() },
                responseDb = List(count) { response.optDouble(it).toFloat() }, createdAt = json.optLong("createdAt", 0L),
                generatorOptions = json.optJSONObject("generator")?.let(::decodeGeneratorOptions),
                generatedProfileId = json.optString("profileId").ifBlank { null },
            )
        } }
    }.getOrDefault(emptyList())

    private fun encodeGeneratorOptions(options: AutoEqRustNative.Options) = JSONObject().apply {
        put("filters", options.filterCount); put("boost", options.maxBoostDb); put("rate", options.sampleRate)
        put("target", options.target.name); put("evaluations", options.maxEvaluations)
    }

    private fun decodeGeneratorOptions(options: JSONObject) = AutoEqRustNative.Options(
        filterCount = options.optInt("filters", 10).coerceIn(1, 16),
        maxBoostDb = options.optDouble("boost", 12.0).toFloat().coerceIn(1f, 12f),
        sampleRate = options.optInt("rate", 48_000).coerceIn(8_000, 192_000),
        target = runCatching { AutoEqRustNative.Target.valueOf(options.optString("target")) }.getOrDefault(AutoEqRustNative.Target.SPEAKER),
        maxEvaluations = options.optInt("evaluations", 1_000).coerceIn(100, 10_000),
    )

    private companion object {
        val PROFILES = stringPreferencesKey("profiles_json")
        val MEASUREMENTS = stringPreferencesKey("acoustic_measurements_json")
        val SELECTED_ID = stringPreferencesKey("selected_profile_id")
        val GENERATOR_OPTIONS = stringPreferencesKey("generator_options_json")
        const val BUILTIN_SPEAKER_ID = "builtin-speaker"
        const val BUILTIN_BLUETOOTH_ID = "builtin-bluetooth"
        const val BUILTIN_WIRED_ID = "builtin-wired"
        const val BUILTIN_USB_ID = "builtin-usb"
    }
}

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
        val settings = if (source == DeviceProfileSource.AUTO_EQ || source == DeviceProfileSource.OPRA) parseAutoEq(raw) else parseMeasurement(raw, autoEqOptions)
        return ImportedDeviceProfile(name, "bluetooth", source = source, settings = settings.copy(enabled = true, parametric = true, selectedEngine = AudioEngineType.NOTHING_DSP))
    }

    private fun parseAutoEq(raw: String): EqualizerSettings {
        if (raw.trimStart().startsWith("{")) {
            val bandsText = Regex("\\\"bands\\\"\\s*:\\s*\\[(.*?)]", RegexOption.DOT_MATCHES_ALL).find(raw)?.groupValues?.get(1).orEmpty()
            val parsed = Regex("\\{([^{}]*)}").findAll(bandsText).mapNotNull { match ->
                val band = match.groupValues[1]
                fun number(key: String) = Regex("\\\"$key\\\"\\s*:\\s*(-?[0-9.]+)").find(band)?.groupValues?.get(1)?.toFloatOrNull()
                val frequency = number("frequency") ?: return@mapNotNull null
                val gain = number("gain_db") ?: return@mapNotNull null
                val q = number("q") ?: 1f
                if (frequency !in 20f..20_000f || !gain.isFinite() || q <= 0f) return@mapNotNull null
                Triple(frequency, gain, q) to when (Regex("\\\"type\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"").find(band)?.groupValues?.get(1)?.lowercase()) {
                    "low_shelf", "lowshelf" -> ParametricFilterType.LOW_SHELF
                    "high_shelf", "highshelf" -> ParametricFilterType.HIGH_SHELF
                    else -> ParametricFilterType.BELL
                }
            }.toList()
            require(parsed.isNotEmpty()) { "No valid parametric filters in preset" }
            require(parsed.size <= 32) { "Preset contains too many filters" }
            val preamp = Regex("\\\"gain_db\\\"\\s*:\\s*(-?[0-9.]+)").find(raw.substringBefore("\"bands\""))?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
            validateImportedPeq(preamp, parsed.map { it.first })
            return EqualizerSettings(preampDb = preamp.coerceIn(-12f, 6f), gains = parsed.map { (band, _) -> (band.second / 12f).coerceIn(-1f, 1f) }, frequenciesHz = parsed.map { it.first.first }, q = parsed.map { it.first.third.coerceIn(.1f, 10f) }, filterTypes = parsed.map { it.second }, bandEnabled = List(parsed.size) { true }, preset = EqualizerPreset.CUSTOM)
        }
        val json = if (raw.trimStart().startsWith("{")) runCatching { JSONObject(raw) }.getOrNull() else null
        if (json != null) {
            val parameters = json.optJSONObject("parameters") ?: json
            val bands = parameters.optJSONArray("bands") ?: JSONArray()
            val parsed = (0 until bands.length()).mapNotNull { index ->
                val band = bands.optJSONObject(index) ?: return@mapNotNull null
                val frequency = band.optDouble("frequency", Double.NaN).toFloat()
                val gain = band.optDouble("gain_db", Double.NaN).toFloat()
                val q = band.optDouble("q", 1.0).toFloat()
                if (!frequency.isFinite() || frequency !in 20f..20_000f || !gain.isFinite() || !q.isFinite()) return@mapNotNull null
                Triple(frequency, gain, q) to when (band.optString("type").lowercase()) {
                    "low_shelf", "lowshelf" -> ParametricFilterType.LOW_SHELF
                    "high_shelf", "highshelf" -> ParametricFilterType.HIGH_SHELF
                    else -> ParametricFilterType.BELL
                }
            }
            require(parsed.isNotEmpty()) { "No valid parametric filters in preset" }
            require(parsed.size <= 32) { "Preset contains too many filters" }
            return EqualizerSettings(
                preampDb = parameters.optDouble("gain_db", 0.0).toFloat().coerceIn(-12f, 6f),
                gains = parsed.map { (band, _) -> (band.second / 12f).coerceIn(-1f, 1f) },
                frequenciesHz = parsed.map { it.first.first }, q = parsed.map { it.first.third.coerceIn(.1f, 10f) },
                filterTypes = parsed.map { it.second }, bandEnabled = List(parsed.size) { true }, preset = EqualizerPreset.CUSTOM,
            )
        }
        if (raw.trimStart().startsWith("{")) {
            val gains = MutableList(10) { 0f }
            val frequencies = DEFAULT_FREQUENCIES_HZ.toMutableList()
            val qFactors = MutableList(10) { 1f }
            val filterTypes = MutableList(10) { ParametricFilterType.BELL }
            val parameters = Regex("\\\"parameters\\\"\\s*:\\s*\\{(.*)\\}\\s*}\\s*$", RegexOption.DOT_MATCHES_ALL)
                .find(raw)?.groupValues?.getOrNull(1).orEmpty()
            val preamp = Regex("\\\"gain_db\\\"\\s*:\\s*(-?[0-9.]+)").find(parameters)
                ?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
            val bands = Regex("\\{([^{}]*)}").findAll(
                Regex("\\\"bands\\\"\\s*:\\s*\\[(.*)]", RegexOption.DOT_MATCHES_ALL)
                    .find(parameters)?.groupValues?.getOrNull(1).orEmpty(),
            )
            for (match in bands) {
                val band = match.groupValues[1]
                val frequency = Regex("\\\"frequency\\\"\\s*:\\s*([0-9.]+)").find(band)
                    ?.groupValues?.get(1)?.toFloatOrNull()?.coerceIn(20f, 20_000f) ?: continue
                val target = DEFAULT_FREQUENCIES_HZ.indices.minByOrNull {
                    kotlin.math.abs(kotlin.math.ln(DEFAULT_FREQUENCIES_HZ[it] / frequency))
                } ?: continue
                frequencies[target] = frequency
                gains[target] = Regex("\\\"gain_db\\\"\\s*:\\s*(-?[0-9.]+)").find(band)
                    ?.groupValues?.get(1)?.toFloatOrNull()?.coerceIn(-12f, 12f) ?: 0f
                qFactors[target] = Regex("\\\"q\\\"\\s*:\\s*([0-9.]+)").find(band)
                    ?.groupValues?.get(1)?.toFloatOrNull()?.coerceIn(.1f, 10f) ?: 1f
                filterTypes[target] = when (Regex("\\\"type\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"").find(band)
                    ?.groupValues?.get(1)?.lowercase()) {
                    "low_shelf", "lowshelf" -> ParametricFilterType.LOW_SHELF
                    "high_shelf", "highshelf" -> ParametricFilterType.HIGH_SHELF
                    else -> ParametricFilterType.BELL
                }
            }
            return EqualizerSettings(
                preampDb = preamp.coerceIn(-12f, 6f),
                gains = gains.map { it / 12f },
                frequenciesHz = frequencies,
                q = qFactors,
                filterTypes = filterTypes,
                preset = EqualizerPreset.CUSTOM,
            )
        }
        val preamp = Regex("(?im)^preamp\\s*:\\s*(-?[0-9.]+)").find(raw)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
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
            val fitted = AutoEqRustNative.optimize(pairs.map { it.first }.toFloatArray(), pairs.map { it.second }.toFloatArray(), options)
            if (fitted != null && fitted.size == options.filterCount.coerceIn(1, 16) * 3) {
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
        }
        if (strict) error("AutoEQ optimization failed; measurement was not saved as a preset")
        val gains = MutableList(10) { 0f }
        pairs.forEach { (f, g) ->
            val index = DEFAULT_FREQUENCIES_HZ.indices.minByOrNull { kotlin.math.abs(kotlin.math.ln(DEFAULT_FREQUENCIES_HZ[it] / f)) } ?: return@forEach
            gains[index] = g.coerceIn(-12f, 12f)
        }
        return EqualizerSettings(gains = gains.map { it / 12f }, preset = EqualizerPreset.CUSTOM)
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
