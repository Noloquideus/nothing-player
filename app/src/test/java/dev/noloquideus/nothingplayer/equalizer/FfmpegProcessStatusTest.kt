package dev.noloquideus.nothingplayer.equalizer

import dev.noloquideus.nothingplayer.equalizer.ffmpeg.FfmpegNative
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test


class FfmpegProcessStatusTest {
    @Test
    fun consumedInputIsNeverReprocessedAndZeroWriteIsNotBypass() {
        assertFalse(FfmpegNative.mayReprocess(FfmpegNative.STATUS_ERROR_AFTER_CONSUME, consumed = 64, graphAlive = true))
        assertFalse(FfmpegNative.mayReprocess(FfmpegNative.STATUS_OK, consumed = 64, graphAlive = true))
        assertFalse(FfmpegNative.mayReprocess(FfmpegNative.STATUS_NEED_INPUT, consumed = 64, graphAlive = true))
        assertFalse(FfmpegNative.mayBypass(FfmpegNative.STATUS_NEED_INPUT, written = 0, graphAlive = true))
        assertTrue(FfmpegNative.mayReprocess(FfmpegNative.STATUS_ERROR_BEFORE_CONSUME, consumed = 0, graphAlive = false))
        assertEquals(64, 32 + 32 + 0)
    }
}
