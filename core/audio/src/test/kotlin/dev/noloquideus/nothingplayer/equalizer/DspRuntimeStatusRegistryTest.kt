package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.*
import org.junit.Test

class DspRuntimeStatusRegistryTest {
    @Test fun delegateStatusRemainsVisibleThroughLifetimeWrapperAndReplacement() {
        val type = AudioEngineType.FAUST_DSP_ENGINE
        fun instance() = object : RealtimeDspEngine {
            override val name = "test"
            override fun configure(sampleRate: Int, channels: Int) = Unit
            override fun setSettings(settings: EqualizerSettings) = Unit
            override fun process(input: FloatArray) = input
            override fun reset() = Unit
        }
        val old = instance()
        val replacement = instance()
        val oldWrapper = ExclusiveEngine(old)
        val newWrapper = ExclusiveEngine(replacement)
        fun status() = DspRuntimeStatusRegistry.statuses.value.getValue(type)
        try {
            DspRuntimeStatusRegistry.update(type, DspRuntimeState.ACTIVE, "first", old)
            DspRuntimeStatusRegistry.activate(type, oldWrapper)
            DspRuntimeStatusRegistry.update(type, DspRuntimeState.FALLBACK, "real fallback", old)
            assertEquals("real fallback", status().message)
            DspRuntimeStatusRegistry.update(type, DspRuntimeState.ACTIVE, "replacement ready", replacement)
            assertEquals("real fallback", status().message)
            DspRuntimeStatusRegistry.activate(type, newWrapper)
            assertEquals("replacement ready", status().message)
            assertEquals("real fallback", DspRuntimeStatusRegistry.instanceStatus(oldWrapper)?.message)
            assertEquals("replacement ready", DspRuntimeStatusRegistry.instanceStatus(newWrapper)?.message)
            DspRuntimeStatusRegistry.update(type, DspRuntimeState.IDLE, "old released", old)
            assertNull(DspRuntimeStatusRegistry.instanceStatus(oldWrapper))
            assertEquals("replacement ready", status().message)
            DspRuntimeStatusRegistry.update(type, DspRuntimeState.IDLE, "released", replacement)
            assertEquals(DspRuntimeState.IDLE, status().state)
        } finally {
            DspRuntimeStatusRegistry.update(type, DspRuntimeState.IDLE, "released", old)
            DspRuntimeStatusRegistry.update(type, DspRuntimeState.IDLE, "released", replacement)
        }
    }

    @Test fun diagnosticEngineDoesNotReplacePlaybackState() {
        val type = AudioEngineType.NOTHING_DSP
        val before = DspRuntimeStatusRegistry.statuses.value
        val observed = mutableListOf<DspRuntimeStatus>()
        DspRuntimeStatusRegistry.offlineDiagnostics({ observed.add(it) }) {
            assertTrue(DspRuntimeStatusRegistry.isOfflineDiagnostic())
            DspRuntimeStatusRegistry.update(type, DspRuntimeState.FALLBACK, "preview error", Any())
        }
        assertFalse(DspRuntimeStatusRegistry.isOfflineDiagnostic())
        assertEquals(before, DspRuntimeStatusRegistry.statuses.value)
        assertEquals(DspRuntimeStatus(DspRuntimeState.FALLBACK, "preview error"), observed.single())
    }

}
