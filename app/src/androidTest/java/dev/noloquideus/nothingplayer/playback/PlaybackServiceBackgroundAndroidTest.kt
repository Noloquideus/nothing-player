package dev.noloquideus.nothingplayer.playback

import android.content.ComponentName
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.noloquideus.nothingplayer.NothingPlayerApplication
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Use only a temporary silent queue, without opening the player's activity. */
@RunWith(AndroidJUnit4::class)
class PlaybackServiceBackgroundAndroidTest {
    @Test fun serviceOwnsLoopAndCrossfadeWithoutActivityController() {
        val instr = InstrumentationRegistry.getInstrumentation()
        val app = instr.targetContext.applicationContext as NothingPlayerApplication
        val runtime = app.playbackRuntime
        val first = File.createTempFile("service-loop-first", ".wav", app.cacheDir)
        val second = File.createTempFile("service-loop-second", ".wav", app.cacheDir)
        writeSilence(first, 4); writeSilence(second, 5)
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        val controller = future.get(12, TimeUnit.SECONDS)
        val oldEnabled = runtime.crossfadeEnabled
        val oldDuration = runtime.crossfadeDurationMs
        val oldPreset = runtime.crossfadePreset
        val oldLoop = runtime.playLoop
        val oldEq = runtime.equalizerSettings.value
        val oldGlobal = runtime.globalEqualizerSettings.value
        val oldTrackEq = runtime.trackEqualizers
        val oldTrackFade = runtime.trackCrossfades
        val seeks = AtomicInteger()
        var ownQueue = false
        try {
            // Never replace an actual debug-session queue or interrupt existing listening.
            var safe = false
            instr.runOnMainSync { safe = !app.activityVisible && controller.mediaItemCount == 0 }
            assumeTrue("Debug session already has a queue or visible activity", safe)
            instr.runOnMainSync {
                runtime.crossfadeEnabled = true
                runtime.crossfadeDurationMs = 1_000
                runtime.crossfadePreset = CrossfadePreset.LINEAR
                runtime.trackCrossfades = emptyMap()
                runtime.trackEqualizers = emptyMap()
                runtime.setGlobalEqualizer(EqualizerSettings())
                runtime.applyEqualizer(EqualizerSettings())
                runtime.playLoop = TrackLoop().setStart("service-first", 300).setEnd("service-first", 1_200)
                ownQueue = true
                controller.addListener(object : Player.Listener {
                    override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                        if (reason == Player.DISCONTINUITY_REASON_SEEK && newPosition.positionMs in 250L..500L) seeks.incrementAndGet()
                    }
                })
                controller.setMediaItems(listOf(item(first, "service-first"), item(second, "service-second")))
                controller.prepare()
                controller.play()
            }
            assertTrue("Service never sought back to A twice", awaitCondition(10_000) { seeks.get() >= 2 })
            var stillFirst = false
            instr.runOnMainSync { stillFirst = controller.currentMediaItem?.mediaId == "service-first" && runtime.crossfadeProgress == null }
            assertTrue("Loop must keep playing the same item without overlap", stillFirst)
            instr.runOnMainSync { runtime.playLoop = TrackLoop() }
            assertTrue("Service never started crossfade without activity", awaitCondition(10_000) {
                var overlap = false
                instr.runOnMainSync { overlap = runtime.crossfadeProgress != null }
                overlap
            })
            assertTrue("Service stalled at automatic transition", awaitCondition(10_000) {
                var continuing = false
                instr.runOnMainSync {
                    continuing = controller.currentMediaItem?.mediaId == "service-second" && controller.isPlaying && controller.currentPosition > 200
                }
                continuing
            })

            // A missing file is a permanent failure. First verify normal skip,
            // then verify that a user's pause cancels the queued recovery action.
            val missing = File.createTempFile("service-missing", ".wav", app.cacheDir)
            assertTrue(missing.delete())
            instr.runOnMainSync {
                controller.pause()
                controller.setMediaItems(listOf(item(missing, "service-missing"), item(second, "service-recovery")))
                controller.prepare()
                controller.play()
            }
            assertTrue("Failed local item was not skipped", awaitCondition(10_000) {
                var continuing = false
                instr.runOnMainSync { continuing = controller.currentMediaItem?.mediaId == "service-recovery" && controller.isPlaying }
                continuing
            })
            val pausedAtError = AtomicInteger()
            instr.runOnMainSync {
                controller.pause()
                controller.addListener(object : Player.Listener {
                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        if (controller.currentMediaItem?.mediaId == "service-paused-error") {
                            controller.pause()
                            pausedAtError.incrementAndGet()
                        }
                    }
                })
                controller.setMediaItems(listOf(item(missing, "service-paused-error"), item(second, "service-must-not-start")))
                controller.prepare()
                controller.play()
            }
            assertTrue("Did not observe synthetic playback error", awaitCondition(10_000) { pausedAtError.get() > 0 })
            Thread.sleep(1_500)
            var stayedPaused = false
            instr.runOnMainSync {
                stayedPaused = controller.currentMediaItem?.mediaId == "service-paused-error" && !controller.playWhenReady && !controller.isPlaying
            }
            assertTrue("Delayed error recovery ignored pause", stayedPaused)
        } finally {
            instr.runOnMainSync {
                if (ownQueue) {
                    controller.pause()
                    controller.clearMediaItems()
                    runtime.crossfadeEnabled = oldEnabled
                    runtime.crossfadeDurationMs = oldDuration
                    runtime.crossfadePreset = oldPreset
                    runtime.trackEqualizers = oldTrackEq
                    runtime.trackCrossfades = oldTrackFade
                    runtime.playLoop = oldLoop
                    runtime.setGlobalEqualizer(oldGlobal)
                    runtime.applyEqualizer(oldEq)
                }
                controller.release()
            }
            first.delete(); second.delete()
        }
    }

    private fun awaitCondition(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val end = android.os.SystemClock.elapsedRealtime() + timeoutMs
        do { if (condition()) return true; Thread.sleep(35) } while (android.os.SystemClock.elapsedRealtime() < end)
        return false
    }

    private fun item(file: File, id: String) = MediaItem.Builder().setMediaId(id).setUri(Uri.fromFile(file)).build()

    private fun writeSilence(file: File, seconds: Int) {
        val rate = 44_100
        val size = rate * seconds * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray()).putInt(size + 36).put("WAVEfmt ".toByteArray()).putInt(16)
        header.putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
        header.put("data".toByteArray()).putInt(size)
        file.outputStream().use { out -> out.write(header.array()); out.write(ByteArray(size)) }
    }
}
