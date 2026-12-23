package dev.noloquideus.nothingplayer.equalizer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.Looper
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.noloquideus.nothingplayer.playback.SignalPathTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.pow


data class AudioOutputIdentity(
    val type: Int,
    val name: String,
    val address: String = "",
) {
    val kind: String
        get() = when (type) {
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "speaker"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_BROADCAST, AudioDeviceInfo.TYPE_HEARING_AID -> "bluetooth"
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

/** Use platform device IDs to reject routes belonging to disconnected hardware. */
internal data class RouteCandidate(val id: Int, val identity: AudioOutputIdentity)

/** Actual app-owned route first, then Android's media routing prediction. Never guess a
 *  choice among multiple simultaneously active outputs or reuse a disconnected route. */
internal fun resolveAudioOutput(
    actual: List<RouteCandidate>,
    anticipated: List<RouteCandidate>,
    connected: List<RouteCandidate>,
): AudioOutputIdentity {
    val unknown = AudioOutputIdentity(AudioDeviceInfo.TYPE_UNKNOWN, "Unknown output")
    val attached = connected.associateBy { it.id }
    fun present(routes: List<RouteCandidate>) = routes.mapNotNull { route ->
        attached[route.id]?.takeIf { current ->
            current.identity.type == route.identity.type &&
                (route.identity.address.isBlank() || current.identity.address == route.identity.address)
        }
    }.distinctBy { it.id }
    val active = present(actual)
    if (active.isNotEmpty()) return active.singleOrNull()?.identity ?: unknown
    val expected = present(anticipated)
    if (expected.isNotEmpty()) return expected.singleOrNull()?.identity ?: unknown
    return attached.values.singleOrNull()?.identity ?: unknown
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
    /** Device correction is independent from the user's global EQ switch. */
    val correctionEnabled: Boolean = true,
    /** Virtual profiles are manually selectable and never auto-applied by route matching. */
    val isVirtual: Boolean = false,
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
    val deviceKind: String = "other",
)

val AudioDeviceProfile.effectiveSettings: EqualizerSettings
    get() {
        val strength = correctionStrength.coerceIn(0f, 1f)
        return settings.copy(
            gains = settings.gains.map { it * strength },
            preampDb = settings.preampDb * strength,
            bassBoostDb = settings.bassBoostDb * strength,
            bandEnabled = settings.bandEnabled.map { it && strength > 0f },
        )
    }

/** Applies only the device correction layer over the selected track/global DSP profile. */
fun AudioDeviceProfile.applyCorrectionTo(base: EqualizerSettings): EqualizerSettings {
    if (!correctionEnabled || correctionStrength <= 0f) return base
    val correction = effectiveSettings
    val activeBase = if (base.enabled) base else base.copy(
        gains = emptyList(), frequenciesHz = emptyList(), q = emptyList(),
        filterTypes = emptyList(), bandEnabled = emptyList(), preampDb = 0f,
        bassBoostDb = 0f, loudnessEnabled = false, dynamicBassEnabled = false,
        clarityEnabled = false, compressorEnabled = false, limiterEnabled = false,
        parametric = false,
    )
    // Device correction is an independent DSP layer.  Do not merge bands by
    // their position: a track/global 31 Hz band and a device 80 Hz band are
    // different filters and must both survive with their own Q/type/enabled
    // values.
    return activeBase.copy(
        enabled = base.enabled || correction.bandEnabled.any { it } || correction.preampDb != 0f || correction.bassBoostDb != 0f,
        gains = (activeBase.gains + correction.gains).map { it.coerceIn(-1f, 1f) },
        frequenciesHz = activeBase.frequenciesHz + correction.frequenciesHz,
        q = activeBase.q + correction.q,
        filterTypes = activeBase.filterTypes + correction.filterTypes,
        bandEnabled = activeBase.bandEnabled + correction.bandEnabled,
        preampDb = (activeBase.preampDb + correction.preampDb).coerceIn(-12f, 6f),
        bassBoostDb = activeBase.bassBoostDb,
        selectedEngine = base.selectedEngine,
        androidAudioFx = base.androidAudioFx,
        parametric = base.parametric,
        loudnessEnabled = base.loudnessEnabled,
        dynamicBassEnabled = base.dynamicBassEnabled,
        clarityEnabled = base.clarityEnabled,
        compressorEnabled = base.compressorEnabled,
        compressorThresholdDb = base.compressorThresholdDb,
        compressorRatio = base.compressorRatio,
        stereoWidth = base.stereoWidth,
        limiterEnabled = base.limiterEnabled,
        preset = base.preset,
    ).let { merged ->
        if (correction.bassBoostDb == 0f) merged
        else merged.copy(
            gains = merged.gains + (correction.bassBoostDb / 12f).coerceIn(-1f, 1f),
            frequenciesHz = merged.frequenciesHz + 100f,
            q = merged.q + .7f,
            filterTypes = merged.filterTypes + ParametricFilterType.LOW_SHELF,
            bandEnabled = merged.bandEnabled + true,
        )
    }.let { merged ->
        // The extra editor slots are neutral by default. Make room for the
        // correction layer without dropping any audible filter. If active
        // filters alone exceed capacity, let runtime validation report it.
        if (merged.gains.size <= merged.engine.maxFilters) merged else merged.withoutNeutralBands()
    }
}

private val Context.deviceProfileStore by preferencesDataStore("audio_device_profiles")

class AudioDeviceProfileRepository(private val context: Context) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val mediaAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val output = MutableStateFlow(readOutput())
    private val handler = Handler(Looper.getMainLooper())
    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) { output.value = readOutput() }
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            output.value = readOutput(removedDevices.map { it.id }.toSet())
        }
    }
    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) {
            // These are system-wide, anonymized playback configurations and may belong
            // to another app. Use the event only as a signal to re-read our own route.
            output.value = readOutput()
        }
    }

    init {
        audioManager?.registerAudioDeviceCallback(callback, handler)
        audioManager?.registerAudioPlaybackCallback(playbackCallback, handler)
        // The repository is app-scoped. The primary track also reports Bluetooth/USB
        // route switches which do not add or remove a physical device.
        CoroutineScope(Dispatchers.Main.immediate).launch {
            SignalPathTracker.routeChanges.collect { output.value = readOutput() }
        }
    }

    val profiles: Flow<List<AudioDeviceProfile>> = context.deviceProfileStore.data.map { preferences ->
        allProfiles(preferences[PROFILES])
    }
    val measurements: Flow<List<AcousticMeasurement>> = context.deviceProfileStore.data.map { decodeMeasurements(it[MEASUREMENTS]) }
    val generatorOptions: Flow<AutoEqRustNative.Options> = context.deviceProfileStore.data.map { preferences ->
        runCatching { decodeGeneratorOptions(JSONObject(preferences[GENERATOR_OPTIONS] ?: "{}")) }.getOrDefault(AutoEqRustNative.Options())
    }
    val selectedProfileId: Flow<String?> = context.deviceProfileStore.data.map { it[SELECTED_ID] }
    val currentOutput: Flow<AudioOutputIdentity> = output
    val activeProfile: StateFlow<AudioDeviceProfile?> = combine(profiles, selectedProfileId, currentOutput) { all, selected, current ->
        val selectedProfile = selected?.let { id -> all.firstOrNull { it.id == id } }
            ?.takeIf { it.isVirtual || it.matches(current) }
        selectedProfile
            ?: all.filter { it.autoApply && it.matches(current) }
                .maxByOrNull { it.matchScore(current) }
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
            val current = allProfiles(preferences[PROFILES])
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
            val current = allProfiles(preferences[PROFILES])
            preferences[PROFILES] = encodeProfiles(current + profile)
            val measurement = AcousticMeasurement(
                id = UUID.randomUUID().toString(), name = parsedData.name, sourceFormat = parsedData.sourceFormat,
                frequenciesHz = parsedData.pairs.map { it.first }, responseDb = parsedData.pairs.map { it.second },
                generatorOptions = autoEqOptions, generatedProfileId = profile.id,
                deviceKind = deviceKind.ifBlank { "other" },
            )
            preferences[MEASUREMENTS] = encodeMeasurements(decodeMeasurements(preferences[MEASUREMENTS]) + measurement)
        }
        return profile
    }

    suspend fun createVirtualProfile(name: String, deviceKind: String): AudioDeviceProfile {
        val profile = AudioDeviceProfile(
            id = UUID.randomUUID().toString(), name = name.trim().ifBlank { "Virtual device" },
            deviceKind = deviceKind.ifBlank { "other" }, source = DeviceProfileSource.USER,
            isVirtual = true,
            settings = EqualizerSettings(), autoApply = false,
        )
        context.deviceProfileStore.edit { preferences ->
            val current = allProfiles(preferences[PROFILES])
            preferences[PROFILES] = encodeProfiles(current + profile)
        }
        return profile
    }

    suspend fun setAutoApply(id: String, enabled: Boolean) {
        context.deviceProfileStore.edit { preferences ->
            val current = allProfiles(preferences[PROFILES])
            preferences[PROFILES] = encodeProfiles(current.map { if (it.id == id) it.copy(autoApply = enabled) else it })
            if (!enabled && preferences[SELECTED_ID] == id) preferences.remove(SELECTED_ID)
        }
    }

    suspend fun setCorrectionEnabled(id: String, enabled: Boolean) {
        context.deviceProfileStore.edit { preferences ->
            val current = allProfiles(preferences[PROFILES])
            preferences[PROFILES] = encodeProfiles(current.map { if (it.id == id) it.copy(correctionEnabled = enabled) else it })
        }
    }

    suspend fun updateProfile(id: String, name: String, deviceKind: String, correctionStrength: Float) {
        context.deviceProfileStore.edit { preferences ->
            val current = allProfiles(preferences[PROFILES])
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

    suspend fun deleteMeasurement(id: String, deleteGeneratedProfile: Boolean = false) {
        context.deviceProfileStore.edit { preferences ->
            val measurement = decodeMeasurements(preferences[MEASUREMENTS]).firstOrNull { it.id == id }
            preferences[MEASUREMENTS] = encodeMeasurements(decodeMeasurements(preferences[MEASUREMENTS]).filterNot { it.id == id })
            if (deleteGeneratedProfile && measurement?.generatedProfileId != null) {
                val profileId = measurement.generatedProfileId
                preferences[PROFILES] = encodeProfiles(decodeProfiles(preferences[PROFILES]).filterNot { it.id == profileId })
                if (preferences[SELECTED_ID] == profileId) preferences.remove(SELECTED_ID)
            }
        }
    }

    suspend fun renameMeasurement(id: String, name: String) {
        val safeName = name.trim().ifBlank { return }
        context.deviceProfileStore.edit { preferences ->
            preferences[MEASUREMENTS] = encodeMeasurements(decodeMeasurements(preferences[MEASUREMENTS]).map {
                if (it.id == id) it.copy(name = safeName) else it
            })
        }
    }

    suspend fun regenerateMeasurement(id: String): AudioDeviceProfile? {
        val snapshot = context.deviceProfileStore.data.first()
        val measurement = decodeMeasurements(snapshot[MEASUREMENTS]).firstOrNull { it.id == id } ?: return null
        val options = measurement.generatorOptions ?: AutoEqRustNative.Options()
        val settings = withContext(Dispatchers.Default) {
            DeviceProfileImporter.optimizeMeasurement(measurement.frequenciesHz, measurement.responseDb, options)
        }
        var result: AudioDeviceProfile? = null
        context.deviceProfileStore.edit { preferences ->
            val currentMeasurement = decodeMeasurements(preferences[MEASUREMENTS]).firstOrNull { it.id == id }
                ?: return@edit
            if (currentMeasurement.createdAt != measurement.createdAt ||
                currentMeasurement.frequenciesHz != measurement.frequenciesHz ||
                currentMeasurement.responseDb != measurement.responseDb ||
                currentMeasurement.generatorOptions != measurement.generatorOptions ||
                currentMeasurement.generatedProfileId != measurement.generatedProfileId) return@edit
            val profiles = allProfiles(preferences[PROFILES])
            val target = profiles.firstOrNull { it.id == currentMeasurement.generatedProfileId }
            result = if (target != null) target.copy(settings = settings) else AudioDeviceProfile(
                id = UUID.randomUUID().toString(), name = currentMeasurement.name,
                deviceKind = currentMeasurement.deviceKind.ifBlank { "other" }, source = DeviceProfileSource.USER,
                settings = settings, autoApply = false,
            )
            val savedProfiles = profiles.filterNot { it.id == result!!.id } + result!!
            preferences[PROFILES] = encodeProfiles(savedProfiles)
            preferences[MEASUREMENTS] = encodeMeasurements(decodeMeasurements(preferences[MEASUREMENTS]).map {
                if (it.id == id) it.copy(generatedProfileId = result!!.id) else it
            })
        }
        return result
    }

    private fun readOutput(excluded: Set<Int> = emptySet()): AudioOutputIdentity {
        fun AudioDeviceInfo.candidate() = RouteCandidate(id,
            AudioOutputIdentity(type, productName?.toString().orEmpty().ifBlank { "Audio output" }, address))
        val connected = runCatching { audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty() }
            .getOrDefault(emptyArray()).filter { it.isSink && it.id !in excluded }.map { it.candidate() }
        val actual = SignalPathTracker.currentOutputDevices().map { it.candidate() }
        // minSdk 33: this returns the system's anticipated media route even while paused.
        val expected = runCatching { audioManager?.getAudioDevicesForAttributes(mediaAttributes).orEmpty() }
            .getOrDefault(emptyList()).map { it.candidate() }
        return resolveAudioOutput(actual, expected, connected)
    }

    private fun builtins() = listOf(
        AudioDeviceProfile(BUILTIN_SPEAKER_ID, "Phone speaker", "speaker", source = DeviceProfileSource.BUILTIN, settings = EqualizerSettings(preset = EqualizerPreset.SPEAKER)),
        AudioDeviceProfile(BUILTIN_BLUETOOTH_ID, "Bluetooth headphones", "bluetooth", source = DeviceProfileSource.BUILTIN, settings = EqualizerSettings(preset = EqualizerPreset.BLUETOOTH)),
        AudioDeviceProfile(BUILTIN_WIRED_ID, "Wired headphones", "wired", source = DeviceProfileSource.BUILTIN, settings = EqualizerSettings(preset = EqualizerPreset.WIRED_HEADPHONES)),
        AudioDeviceProfile(BUILTIN_USB_ID, "USB DAC", "usb", source = DeviceProfileSource.BUILTIN, settings = EqualizerSettings(preset = EqualizerPreset.USB_DAC)),
    )

    private fun allProfiles(raw: String?): List<AudioDeviceProfile> {
        val defaults = builtins().associateBy { it.id }
        val saved = decodeProfiles(raw).associateBy { it.id }
        return (defaults + saved).values.toList()
    }

    private fun AudioDeviceProfile.matches(output: AudioOutputIdentity): Boolean =
        !isVirtual && output.type != AudioDeviceInfo.TYPE_UNKNOWN && (deviceKind == output.kind || deviceKind == output.category) &&
            (deviceAddress.isBlank() || deviceAddress == output.address)

    private fun AudioDeviceProfile.matchScore(output: AudioOutputIdentity): Int = when {
        id.startsWith("builtin-") && deviceKind == output.kind -> 10
        deviceAddress.isNotBlank() && deviceAddress == output.address -> 100
        deviceKind == output.kind -> 50
        deviceKind == output.category -> 40
        else -> 0
    }

    private fun encodeProfiles(profiles: List<AudioDeviceProfile>): String = JSONArray().apply {
        profiles.forEach { profile -> put(JSONObject().apply {
            put("id", profile.id); put("name", profile.name); put("kind", profile.deviceKind)
            put("address", profile.deviceAddress); put("source", profile.source.name); put("auto", profile.autoApply)
            put("settings", EqualizerSettingsCodec.encode(profile.settings))
            put("correctionStrength", profile.correctionStrength)
            put("correctionEnabled", profile.correctionEnabled)
            put("virtual", profile.isVirtual)
        }) }
    }.toString()

    private fun decodeProfiles(raw: String?): List<AudioDeviceProfile> = runCatching {
        val array = JSONArray(raw ?: return emptyList())
        List(array.length()) { index -> array.getJSONObject(index).let { json ->
            val legacyVirtual = json.optString("kind", "other") == "virtual"
            AudioDeviceProfile(json.getString("id"), json.getString("name"), if (legacyVirtual) "other" else json.optString("kind", "other"), json.optString("address"),
                runCatching { DeviceProfileSource.valueOf(json.optString("source")) }.getOrDefault(DeviceProfileSource.USER),
                EqualizerSettingsCodec.decode(json.optString("settings")), json.optBoolean("auto", true),
                json.optDouble("correctionStrength", 1.0).toFloat().coerceIn(0f, 1f),
                json.optBoolean("correctionEnabled", true), json.optBoolean("virtual", legacyVirtual))
        } }
    }.getOrDefault(emptyList())

    private fun encodeMeasurements(measurements: List<AcousticMeasurement>): String = JSONArray().apply {
        measurements.forEach { measurement -> put(JSONObject().apply {
            put("id", measurement.id); put("name", measurement.name); put("format", measurement.sourceFormat); put("createdAt", measurement.createdAt)
            put("frequencies", JSONArray(measurement.frequenciesHz)); put("response", JSONArray(measurement.responseDb)); put("deviceKind", measurement.deviceKind)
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
                deviceKind = json.optString("deviceKind", "other"),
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
