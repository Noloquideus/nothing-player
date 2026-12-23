package dev.noloquideus.nothingplayer.equalizer

import android.media.AudioDeviceInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class AudioRouteResolutionTest {
    private val speaker = RouteCandidate(1, AudioOutputIdentity(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "Phone"))
    private val usb = RouteCandidate(2, AudioOutputIdentity(AudioDeviceInfo.TYPE_USB_HEADSET, "USB DAC", "usb:2"))
    private val bluetooth = RouteCandidate(3, AudioOutputIdentity(AudioDeviceInfo.TYPE_BLE_SPEAKER, "BT speaker", "bt:3"))

    @Test fun `own active route takes precedence over anticipated route`() {
        assertEquals(usb.identity, resolveAudioOutput(listOf(usb), listOf(bluetooth), listOf(speaker, usb, bluetooth)))
    }

    @Test fun `unplug while paused never retains old correction`() {
        assertEquals(speaker.identity, resolveAudioOutput(listOf(usb), listOf(usb, speaker), listOf(speaker)))
        assertEquals(speaker.identity, resolveAudioOutput(emptyList(), listOf(usb), listOf(speaker)))
    }

    @Test fun `reconnected device with different id is not mistaken for old route`() {
        val replacement = usb.copy(id = 4)
        assertEquals(bluetooth.identity, resolveAudioOutput(listOf(usb), listOf(bluetooth), listOf(replacement, bluetooth)))
    }

    @Test fun `reused platform id for a different address does not match stale route`() {
        val replacement = usb.copy(identity = usb.identity.copy(address = "usb:new"))
        assertEquals(bluetooth.identity, resolveAudioOutput(listOf(usb), listOf(bluetooth), listOf(replacement, bluetooth)))
    }

    @Test fun `multiple actual routes disable automatic selection`() {
        assertEquals(AudioDeviceInfo.TYPE_UNKNOWN,
            resolveAudioOutput(listOf(usb, bluetooth), listOf(speaker), listOf(speaker, usb, bluetooth)).type)
    }

    @Test fun `duplicate reports are deduplicated and absent routes remain unknown`() {
        assertEquals(bluetooth.identity, resolveAudioOutput(listOf(bluetooth, bluetooth), emptyList(), listOf(speaker, bluetooth)))
        assertEquals(AudioDeviceInfo.TYPE_UNKNOWN, resolveAudioOutput(emptyList(), emptyList(), listOf(speaker, usb)).type)
        assertEquals(AudioDeviceInfo.TYPE_UNKNOWN, resolveAudioOutput(emptyList(), emptyList(), emptyList()).type)
    }

    @Test fun `LE speaker is recognized as bluetooth`() {
        assertEquals("bluetooth", bluetooth.identity.kind)
    }
}
