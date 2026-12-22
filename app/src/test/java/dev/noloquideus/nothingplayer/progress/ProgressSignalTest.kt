package dev.noloquideus.nothingplayer.progress

import dev.noloquideus.nothingplayer.glyph.AudioAnalysisFrame
import org.junit.Assert.*
import org.junit.Test

class ProgressSignalTest {
    @Test fun waveformUsesTimeDomainEvenWhenSpectrumIsUnchanged() {
        val common = List(48) { .1f }
        val quiet = ProgressSignal.levels(ProgressBarStyle.WAVEFORM, AudioAnalysisFrame(spectrum = common, waveform = List(96) { .04f }))
        val loud = ProgressSignal.levels(ProgressBarStyle.WAVEFORM, AudioAnalysisFrame(spectrum = common, waveform = List(96) { if (it % 2 == 0) .55f else -.55f }))
        assertTrue(loud.average() - quiet.average() > .50)
        assertTrue(loud.all { it in 0f..1f })
    }

    @Test fun waveformPreservesLocalPeaks() {
        val levels = ProgressSignal.levels(ProgressBarStyle.WAVEFORM, AudioAnalysisFrame(waveform = List(96) { if (it < 48) .55f else .015f }))
        assertTrue(levels.take(24).average() - levels.drop(24).average() > .35)
    }

    @Test fun allReactiveStylesRestInSilenceOrMissingCapture() {
        for (style in listOf(ProgressBarStyle.WAVEFORM, ProgressBarStyle.EQUALIZER, ProgressBarStyle.RADIAL)) {
            assertTrue(ProgressSignal.levels(style, AudioAnalysisFrame()).all { it == 0f })
            assertTrue(ProgressSignal.levels(style, AudioAnalysisFrame(spectrum = List(48) { 0f }, waveform = List(96) { 0f })).all { it == 0f })
        }
    }

    @Test fun equalizerAndRadialRespondToFrequencyAndLevel() {
        for (style in listOf(ProgressBarStyle.EQUALIZER, ProgressBarStyle.RADIAL)) {
            val quiet = ProgressSignal.levels(style, AudioAnalysisFrame(spectrum = List(48) { .025f }, rms = .02f))
            val bass = ProgressSignal.levels(style, AudioAnalysisFrame(spectrum = List(48) { if (it < 5) .7f else .025f }, rms = .3f))
            assertTrue(bass.take(12).average() - quiet.take(12).average() > .35)
            assertTrue(bass.take(12).average() - bass.takeLast(12).average() > .14)
        }
    }

    @Test fun allPlayedColumnsAndRadialSpokesReactEvenAtLowProgress() {
        for (style in listOf(ProgressBarStyle.WAVEFORM, ProgressBarStyle.EQUALIZER, ProgressBarStyle.RADIAL)) {
            val quiet = ProgressSignal.levels(style, AudioAnalysisFrame(spectrum = List(48) { .02f }, waveform = List(96) { .02f }, rms = .02f))
            val loud = ProgressSignal.levels(style, AudioAnalysisFrame(spectrum = List(48) { if (it < 6) .8f else .02f }, waveform = List(96) { .7f }, rms = .7f, beatDetected = true))
            for (played in listOf(1, 5, 24, 48)) {
                for (i in 0 until played) assertTrue(ProgressSignal.playedLevel(loud, i, played) > ProgressSignal.playedLevel(quiet, i, played) + .20f)
                assertEquals(0f, ProgressSignal.playedLevel(loud, played, played), 0f)
            }
        }
        val ramp = floatArrayOf(.1f, .4f, .9f)
        assertEquals(.9f, ProgressSignal.playedLevel(ramp, 4, 5), .0001f)
    }

    @Test fun sensitivityAndColorAreValidated() {
        assertTrue(ProgressSignal.adjustIntensity(.4f, 2f) > ProgressSignal.adjustIntensity(.4f, 1f))
        assertTrue(ProgressSignal.adjustIntensity(.4f, .5f) < ProgressSignal.adjustIntensity(.4f, 1f))
        assertEquals(0f, ProgressSignal.adjustIntensity(0f, 2f), 0f)
        assertEquals(1f, progressIntensity(Float.NaN), 0f)
        assertEquals(DEFAULT_PROGRESS_COLOR, parseProgressColor("#FF101B"))
        assertEquals(0xFF123456.toInt(), parseProgressColor("123456"))
        assertNull(parseProgressColor("#123"))
        assertNull(parseProgressColor("-00001"))
    }

    @Test fun reactionModesControlTheWholeTrackIndependentlyOfProgress() {
        val signal = floatArrayOf(.2f, .5f, .8f)
        for (index in 0 until 8) assertEquals(0f, ProgressSignal.levelAt(ProgressReactionMode.OFF, signal, index, 8, 3), 0f)
        assertEquals(.8f, ProgressSignal.levelAt(ProgressReactionMode.PLAYED, signal, 2, 8, 3), .001f)
        assertEquals(0f, ProgressSignal.levelAt(ProgressReactionMode.PLAYED, signal, 7, 8, 3), 0f)
        assertEquals(.8f, ProgressSignal.levelAt(ProgressReactionMode.ALL, signal, 7, 8, 3), .001f)
        assertEquals(.2f, ProgressSignal.levelAt(ProgressReactionMode.ALL, signal, 0, 8, 0), .001f)
    }

    @Test fun previewMovesAndInvalidSamplesAreBounded() {
        assertFalse(ProgressSignal.demo(ProgressBarStyle.WAVEFORM, .1f).contentEquals(ProgressSignal.demo(ProgressBarStyle.WAVEFORM, .4f)))
        val values = ProgressSignal.levels(ProgressBarStyle.WAVEFORM, AudioAnalysisFrame(waveform = listOf(Float.NaN, Float.POSITIVE_INFINITY, -2f)))
        assertEquals(ProgressSignal.COUNT, values.size)
        assertTrue(values.all { it.isFinite() && it in 0f..1f })
    }
}
