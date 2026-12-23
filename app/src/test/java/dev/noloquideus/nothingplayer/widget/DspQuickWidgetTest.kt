package dev.noloquideus.nothingplayer.widget

import android.media.AudioDeviceInfo
import dev.noloquideus.nothingplayer.equalizer.AudioDeviceProfile
import dev.noloquideus.nothingplayer.equalizer.AudioOutputIdentity
import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import org.junit.Assert.*
import org.junit.Test

class DspQuickWidgetTest {
    @Test fun choicesRoundTripAndDoNotPretendCustomCurveIsSavedIndependently() {
        EqualizerPreset.entries.filter { it != EqualizerPreset.CUSTOM }.forEach { preset ->
            val choice = DspQuickChoice.Preset(preset)
            assertEquals(choice, DspQuickChoice.decode(choice.encode()))
        }
        val profile = DspQuickChoice.Profile("profile-id")
        assertEquals(profile, DspQuickChoice.decode(profile.encode()))
        assertNull(DspQuickChoice.decode("eq:CUSTOM"))
        assertNull(DspQuickChoice.decode("profile:"))
        assertNull(DspQuickChoice.decode("bad"))
        assertEquals(DspQuickChoice.Preset(EqualizerPreset.WIRED_HEADPHONES), DspQuickChoice.default(0))
        assertEquals(DspQuickChoice.Preset(EqualizerPreset.SPEAKER), DspQuickChoice.default(1))
    }

    @Test fun savedPhysicalProfileRequiresCorrectRouteAndAddress() {
        val profile = AudioDeviceProfile("a", "Wired", "wired", "a1", settings = EqualizerSettings())
        assertTrue(profile.allowedOn(AudioOutputIdentity(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, "Headphones", "a1")))
        assertFalse(profile.allowedOn(AudioOutputIdentity(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, "Headphones", "a2")))
        assertFalse(profile.allowedOn(AudioOutputIdentity(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "Phone")))
        assertFalse(profile.allowedOn(AudioOutputIdentity(AudioDeviceInfo.TYPE_UNKNOWN, "Unknown")))
        assertTrue(profile.copy(isVirtual = true).allowedOn(AudioOutputIdentity(AudioDeviceInfo.TYPE_UNKNOWN, "Unknown")))
        assertTrue(profile.copy(deviceKind = "headphones", deviceAddress = "").allowedOn(AudioOutputIdentity(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "Bluetooth")))
    }
}