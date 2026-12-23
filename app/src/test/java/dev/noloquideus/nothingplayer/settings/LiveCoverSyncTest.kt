package dev.noloquideus.nothingplayer.settings

import dev.noloquideus.nothingplayer.progress.ProgressBarSettings
import dev.noloquideus.nothingplayer.progress.ProgressBarStyle
import dev.noloquideus.nothingplayer.progress.ProgressReactionMode
import dev.noloquideus.nothingplayer.progress.PROGRESS_THEME_ACCENT
import dev.noloquideus.nothingplayer.glyph.LiveCoverBands
import dev.noloquideus.nothingplayer.ui.components.ProgressVisualFrame
import org.junit.Assert.*
import org.junit.Test

class LiveCoverSyncTest {
    @Test fun linkedSettingsInheritProgressWithoutOverwritingIndependentChoice() {
        val own = LiveCoverSettings(style = LiveCoverStyle.MATRIX, sensitivity = .25f, color = 0xff00ff00.toInt())
        val progress = ProgressBarSettings(intensity = 1.8f, colorArgb = 0xff123456.toInt())
        val linked = own.linkedTo(progress, 0)
        assertEquals(1.8f, linked.sensitivity, 0f)
        assertEquals(progress.colorArgb, linked.color)
        assertEquals(LiveCoverStyle.MATRIX, linked.style)
        assertEquals(own.copy(syncProgress = false), own.copy(syncProgress = false).linkedTo(progress, 0))
        assertEquals(.25f, own.sensitivity, 0f)
    }

    @Test fun linkedOffAndStaticProgressStayStatic() {
        val own = LiveCoverSettings()
        assertEquals(LiveCoverStyle.OFF, own.linkedTo(ProgressBarSettings(reactionMode = ProgressReactionMode.OFF), 0).style)
        assertEquals(LiveCoverStyle.OFF, own.linkedTo(ProgressBarSettings(barStyle = ProgressBarStyle.LINE), 0).style)
        assertEquals(LiveCoverStyle.OFF, own.copy(style = LiveCoverStyle.OFF).linkedTo(ProgressBarSettings(), 0).style)
        assertEquals(0xffabcdef.toInt(), own.linkedTo(ProgressBarSettings(colorArgb = PROGRESS_THEME_ACCENT), 0xffabcdef.toInt()).color)
    }

    @Test fun lightingChoiceRemainsIndependentOfProgressLink() {
        val noLighting = LiveCoverSettings(lightingEnabled = false)
        val linked = noLighting.linkedTo(ProgressBarSettings(intensity = 1.5f), 0xff123456.toInt())
        assertFalse(linked.lightingEnabled)
        assertEquals(LiveCoverStyle.PULSE, linked.style)
        assertEquals(1.5f, linked.sensitivity, 0f)
        assertTrue(LiveCoverSettings().lightingEnabled)
    }

    @Test fun sameProgressEnvelopeControlsCoverAndSilence() {
        val bands = LiveCoverBands(.9f, .4f, .2f)
        assertEquals(LiveCoverBands(), ProgressVisualFrame(FloatArray(48), bands).coverLevels(1f))
        val quiet = ProgressVisualFrame(FloatArray(48) { .1f }, bands).coverLevels(1f)
        val loud = ProgressVisualFrame(FloatArray(48) { .6f }, bands).coverLevels(1f)
        val amplified = ProgressVisualFrame(FloatArray(48) { .6f }, bands).coverLevels(2f)
        assertTrue(loud.bass > quiet.bass && loud.presence > quiet.presence && loud.percussion > quiet.percussion)
        assertTrue(loud.bass > loud.presence && loud.presence > loud.percussion)
        assertTrue(amplified.presence > loud.presence)
    }
}
