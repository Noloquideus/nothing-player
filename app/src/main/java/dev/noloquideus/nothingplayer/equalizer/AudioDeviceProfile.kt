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
    val count = maxOf(base.gains.size, correction.gains.size)
    fun List<Float>.at(index: Int) = getOrElse(index) { 0f }
    return base.copy(
        gains = List(count) { (base.gains.at(it) + correction.gains.at(it)).coerceIn(-1f, 1f) },
        frequenciesHz = List(count) { base.frequenciesHz.getOrElse(it) { correction.frequenciesHz.getOrElse(it) { DEFAULT_FREQUENCIES_HZ.last() } } },
        q = List(count) { base.q.getOrElse(it) { correction.q.getOrElse(it) { 1f } } },
        filterTypes = List(count) { base.filterTypes.getOrElse(it) { ParametricFilterType.BELL } },
        bandEnabled = List(count) { base.bandEnabled.getOrElse(it) { true } },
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
    val selectedProfileId: Flow<String?> = context.deviceProfileStore.data.map { it[SELECTED_ID] }
    val currentOutput: Flow<AudioOutputIdentity> = output
    val activeProfile: Flow<AudioDeviceProfile?> = combine(profiles, selectedProfileId, currentOutput) { all, selected, current ->
        selected?.let { id -> all.firstOrNull { it.id == id } }
            ?: all.firstOrNull { it.autoApply && (it.deviceKind == current.kind || it.deviceKind == current.category) &&
                (it.deviceAddress.isBlank() || it.deviceAddress == current.address) }
            ?: all.firstOrNull { it.id == BUILTIN_SPEAKER_ID }
    }.stateIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default), SharingStarted.Eagerly, null)

    suspend fun selectProfile(id: String?) { context.deviceProfileStore.edit { preferences -> if (id == null) preferences.remove(SELECTED_ID) else preferences[SELECTED_ID] = id } }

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
        val parsed = withContext(Dispatchers.Default) { DeviceProfileImporter.parseMeasurementProfile(displayName, raw, autoEqOptions) }
        val profile = AudioDeviceProfile(UUID.randomUUID().toString(), parsed.name, deviceKind, source = DeviceProfileSource.USER, settings = parsed.settings, autoApply = autoApply)
        context.deviceProfileStore.edit { preferences ->
            val current = decodeProfiles(preferences[PROFILES]).ifEmpty { builtins() }
            preferences[PROFILES] = encodeProfiles(current + profile)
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

    private companion object {
        val PROFILES = stringPreferencesKey("profiles_json")
        val SELECTED_ID = stringPreferencesKey("selected_profile_id")
        const val BUILTIN_SPEAKER_ID = "builtin-speaker"
        const val BUILTIN_BLUETOOTH_ID = "builtin-bluetooth"
        const val BUILTIN_WIRED_ID = "builtin-wired"
        const val BUILTIN_USB_ID = "builtin-usb"
    }
}

data class ImportedDeviceProfile(val name: String, val deviceKind: String, val deviceAddress: String = "", val source: DeviceProfileSource, val settings: EqualizerSettings)

object DeviceProfileImporter {
    fun parseMeasurementProfile(displayName: String, raw: String, options: AutoEqRustNative.Options = AutoEqRustNative.Options()): ImportedDeviceProfile {
        val name = displayName.substringBeforeLast('.').ifBlank { "Generated profile" }
        return ImportedDeviceProfile(name, "bluetooth", source = DeviceProfileSource.USER, settings = parseMeasurement(raw, options).copy(enabled = true, parametric = true, selectedEngine = AudioEngineType.NOTHING_DSP))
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
        var preamp = Regex("(?im)^preamp\\s*:\\s*(-?[0-9.]+)").find(raw)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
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

    private fun parseMeasurement(raw: String, options: AutoEqRustNative.Options): EqualizerSettings {
        val pairs = extractMeasurementPairs(raw)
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
        val gains = MutableList(10) { 0f }
        pairs.forEach { (f, g) ->
            val i = DEFAULT_FREQUENCIES_HZ.indices.minByOrNull { kotlin.math.abs(kotlin.math.ln(DEFAULT_FREQUENCIES_HZ[it] / f)) } ?: return@forEach
            gains[i] = g.coerceIn(-12f, 12f)
        }
        return EqualizerSettings(gains = gains.map { it / 12f }, preset = EqualizerPreset.CUSTOM)
    }

    private fun extractMeasurementPairs(raw: String): List<Pair<Float, Float>> {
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
        val peak = (0..160).maxOf { index ->
            val hz = (20.0 * 1000.0.pow(index / 160.0)).toFloat()
            FrequencyResponseCalculator.responseDb(settings.copy(preampDb = 0f), hz)
        }
        return (-peak).coerceIn(-12f, 0f)
    }
}
