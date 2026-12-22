package dev.noloquideus.nothingplayer.equalizer

import android.content.Context
import android.util.AtomicFile
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.abs

data class StudioImpulse(val name: String, val response: ConvolutionImpulseResponse, val enabled: Boolean)
data class ConvolutionStudioState(val loaded: Boolean = false, val impulse: StudioImpulse? = null, val error: String? = null)

/** Runtime-only settings projection; the existing track/profile codec is intentionally unchanged. */
fun EqualizerSettings.withStudioImpulse(impulse: StudioImpulse? = ConvolutionStudio.state.value.impulse): EqualizerSettings {
    val external = impulse?.takeIf { enabled && engine == AudioEngineType.FIR_CONVOLUTION_ENGINE && it.enabled }?.response
    return if (external === externalImpulse) this else copy(externalImpulse = external)
}

/** The only stored data is a validated bounded copy of the user's chosen taps. */
object ConvolutionStudio {
    private val lock = Mutex()
    private val _state = MutableStateFlow(ConvolutionStudioState())
    val state = _state.asStateFlow()
    private fun storage(context: Context) = AtomicFile(File(context.noBackupFilesDir, "convolution-impulse-v1.bin"))

    suspend fun initialize(context: Context) = withContext(Dispatchers.IO) {
        lock.withLock {
            if (_state.value.loaded) return@withLock
            val file = storage(context)
            val result = runCatching {
                if (file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()) file.openRead().use(ConvolutionStudioCodec::read)
                else null
            }
            _state.value = ConvolutionStudioState(loaded = true, impulse = result.getOrNull(), error = result.exceptionOrNull()?.let { "Stored impulse could not be read" })
        }
    }

    suspend fun save(context: Context, impulse: StudioImpulse) = withContext(Dispatchers.IO) {
        lock.withLock { persist(context, impulse) }
    }

    suspend fun setEnabled(context: Context, enabled: Boolean) = withContext(Dispatchers.IO) {
        lock.withLock {
            val current = _state.value.impulse ?: return@withLock
            persist(context, current.copy(enabled = enabled))
        }
    }

    suspend fun remove(context: Context) = withContext(Dispatchers.IO) {
        lock.withLock {
            val file = storage(context)
            file.delete()
            check(!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists() && !File(file.baseFile.path + ".new").exists()) { "Could not remove saved impulse" }
            _state.value = ConvolutionStudioState(loaded = true)
        }
    }

    private fun persist(context: Context, impulse: StudioImpulse) {
        val file = storage(context)
        val stream = file.startWrite()
        try {
            ConvolutionStudioCodec.write(stream, impulse)
            file.finishWrite(stream)
        } catch (error: Throwable) {
            file.failWrite(stream)
            throw error
        }
        _state.value = ConvolutionStudioState(loaded = true, impulse = impulse)
    }
}

internal object ConvolutionStudioCodec {
    private const val MAGIC = 0x4e504952 // NPIR

    fun safeName(value: String): String = value.filterNot(Char::isISOControl).trim().take(120).ifBlank { "Imported impulse" }

    fun write(stream: OutputStream, impulse: StudioImpulse) {
        val out = DataOutputStream(stream)
        out.writeInt(MAGIC)
        out.writeUTF(safeName(impulse.name))
        out.writeBoolean(impulse.enabled)
        out.writeInt(impulse.response.sampleRate)
        out.writeInt(impulse.response.channels.size)
        impulse.response.channels.forEach { taps ->
            out.writeInt(taps.size)
            taps.forEach(out::writeFloat)
        }
        out.flush()
    }

    fun read(stream: InputStream): StudioImpulse {
        val input = DataInputStream(stream)
        require(input.readInt() == MAGIC)
        val name = safeName(input.readUTF())
        val enabled = input.readBoolean()
        val rate = input.readInt()
        require(rate in ConvolutionWav.MIN_RATE..ConvolutionWav.MAX_RATE)
        val channels = input.readInt()
        require(channels in 1..2)
        val taps = List(channels) {
            val count = input.readInt()
            require(count in 1..ConvolutionWav.MAX_SOURCE_TAPS)
            FloatArray(count) { input.readFloat().also { require(it.isFinite() && abs(it) <= 16f) } }
        }
        require(taps.any { row -> row.any { abs(it) > 1e-10f } })
        require(taps.map { it.size }.distinct().size == 1)
        require(input.read() == -1)
        return StudioImpulse(name, ConvolutionImpulseResponse.perChannel(rate, taps), enabled)
    }
}
