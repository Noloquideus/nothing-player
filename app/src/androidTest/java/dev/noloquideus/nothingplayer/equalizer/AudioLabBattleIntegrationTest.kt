package dev.noloquideus.nothingplayer.equalizer

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@RunWith(AndroidJUnit4::class)
class AudioLabBattleIntegrationTest {
    @Test fun decodedExcerptActuallyMatchesRealDspOutputs() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val wave = File.createTempFile("battle-fixture-", ".wav", context.cacheDir)
        try {
            val rate = 48_000
            val frames = rate * 3
            val audioBytes = frames * 2
            val buffer = ByteBuffer.allocate(44 + audioBytes).order(ByteOrder.LITTLE_ENDIAN)
            buffer.put("RIFF".toByteArray()).putInt(36 + audioBytes).put("WAVEfmt ".toByteArray())
                .putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2)
                .putShort(2).putShort(16).put("data".toByteArray()).putInt(audioBytes)
            repeat(frames) { i ->
                val t = i.toDouble() / rate
                val sample = .2 * sin(2 * PI * 75 * t) + .1 * sin(2 * PI * 1800 * t)
                buffer.putShort((sample * 32767).toInt().toShort())
            }
            wave.writeBytes(buffer.array())
            val reference = BattleChoice(AudioEngineType.NOTHING_DSP, EqualizerPreset.FLAT, enabled = false)
            for (engine in DspBattle.engines) {
                val compared = DspBattle.prepare(context, Uri.fromFile(wave), 0, reference, BattleChoice(engine, EqualizerPreset.BASS))
                assertTrue(engine.displayName, abs(compared.a.matched.lufs - compared.b.matched.lufs) <= .5f)
                assertTrue(engine.displayName, compared.a.matched.truePeak <= -2.9f && compared.b.matched.truePeak <= -2.9f)
                assertEquals(compared.a.pcm.samples.size, compared.b.pcm.samples.size)
                assertTrue(engine.displayName, compared.a.pcm.samples.indices.any { i ->
                    abs(compared.a.pcm.samples[i] - compared.b.pcm.samples[i]) > .001f
                })
            }
        } finally {
            wave.delete()
        }
    }
}
