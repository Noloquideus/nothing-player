package dev.noloquideus.nothingplayer.desktop

import dev.noloquideus.nothingplayer.equalizer.NativeLibraryLoader
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.math.pow

object DesktopRuntime {
    val directory: File by lazy {
        val packaged = System.getProperty("compose.application.resources.dir")?.let(::File)
        val development = System.getProperty("nothing.desktop.devResources")?.let(::File)
        val manual = File("desktop/build/runtime/windows-x64")
        listOfNotNull(packaged, development, manual, File("build/runtime/windows-x64")).firstOrNull { File(it, "ffmpeg.exe").isFile }
            ?: throw IOException("Windows runtime not prepared. Run scripts/prepare-desktop.ps1")
    }
    fun initialize() { System.setProperty("nothing.native.dir", directory.absolutePath) }
    fun tool(name: String): String = File(directory, name + ".exe").absolutePath
    fun run(tool: String, args: List<String>, timeoutSeconds: Long = 30, limit: Int = 2_000_000): String {
        val process = ProcessBuilder(listOf(DesktopRuntime.tool(tool)) + args).redirectErrorStream(true).start()
        var bytes = ByteArray(0)
        var problem: Throwable? = null
        val reader = thread(isDaemon = true, name = "desktop-tool-output") {
            try { bytes = process.inputStream.use { it.readNBytes(limit + 1) } } catch (e: Throwable) { problem = e }
        }
        try {
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) throw IOException(tool + " timed out")
            reader.join(3000)
            problem?.let { throw IOException(tool + " output failed", it) }
            require(bytes.size <= limit) { tool + " output exceeds limit" }
            val result = bytes.toString(Charsets.UTF_8)
            if (process.exitValue() != 0) throw IOException(tool + " failed: " + result.takeLast(600))
            return result
        } finally { if (process.isAlive) process.destroyForcibly(); reader.join(1000) }
    }
}

data class AudioEndpoint(val id: String, val name: String)
object WindowsAudio {
    private val loaded by lazy { DesktopRuntime.initialize(); NativeLibraryLoader.load("nothing_windows_audio"); true }
    fun devices(): List<AudioEndpoint> {
        check(loaded)
        return listOf(AudioEndpoint("", "System default")) + nativeDevices().mapNotNull { row ->
            val split = row.split('\t', limit = 2)
            if (split.size == 2) AudioEndpoint(split[0], split[1]) else null
        }
    }
    fun open(endpoint: String, rate: Int = 48_000,channels:Int=2,exclusive:Boolean=false): Sink {
        check(loaded)
        return Sink(nativeOpen(endpoint, rate, channels,exclusive).also { require(it != 0L) })
    }
    class Sink internal constructor(private var handle: Long) : AutoCloseable {
        fun write(pcm: FloatArray, samples: Int = pcm.size): Int = nativeWrite(handle, pcm, samples)
        fun padding(): Int = nativePadding(handle)
        fun pause(paused: Boolean) = nativePause(handle, paused)
        override fun close() { val h=handle; handle=0; if (h!=0L) nativeClose(h) }
    }
    fun exclusiveSupported(endpoint:String,rate:Int,channels:Int):Boolean{check(loaded);return nativeExclusiveSupported(endpoint,rate,channels)}
    private external fun nativeExclusiveSupported(endpoint:String,rate:Int,channels:Int):Boolean
    private external fun nativeDevices(): Array<String>
    private external fun nativeOpen(endpoint: String, sampleRate: Int, channels: Int,exclusive:Boolean): Long
    private external fun nativeWrite(handle: Long, pcm: FloatArray, sampleCount: Int): Int
    private external fun nativePadding(handle: Long): Int
    private external fun nativePause(handle: Long, paused: Boolean)
    private external fun nativeClose(handle: Long)
}

internal class PcmDecoder(private val address: String, positionMs: Long, rate: Int = 48_000, private val resource: AutoCloseable? = null, speed: Float = 1f, pitch: Float = 0f, private val channels:Int=2,private val pcm16:Boolean=false) : AutoCloseable {
    private val command = buildList {
        add(DesktopRuntime.tool("ffmpeg")); addAll(listOf("-nostdin","-hide_banner","-loglevel","error"))
        if(positionMs > 0) addAll(listOf("-ss", (positionMs/1000.0).toString()))
        addAll(listOf("-i",address,"-vn","-sn","-dn"))
        if(speed!=1f || pitch!=0f) {
            val factor=2.0.pow(pitch/12.0)
            var tempo=speed/factor
            val filters=mutableListOf("aresample="+rate,"asetrate="+(rate*factor).toInt(),"aresample="+rate)
            while(tempo<.5){filters+="atempo=0.5";tempo/=.5}
            while(tempo>2){filters+="atempo=2.0";tempo/=2}
            filters+="atempo="+tempo
            addAll(listOf("-af",filters.joinToString(",")))
        }
        addAll(listOf("-ac",channels.toString(),"-ar",rate.toString(),"-f",if(pcm16)"s16le" else "f32le","pipe:1"))
    }
    private val process = try { ProcessBuilder(command).start() } catch (e: Exception) { resource?.close(); throw e }
    private val errors = StringBuilder()
    private val errorReader = thread(isDaemon=true,name="decoder-errors") {
        runCatching { process.errorStream.bufferedReader().useLines { lines -> lines.forEach { if(errors.length<4000) errors.appendLine(it.take(500)) } } }
    }
    fun read(frames: Int = 1024): FloatArray? {
        val width=if(pcm16)2 else 4
        val bytes = process.inputStream.readNBytes(frames*channels*width)
        if(bytes.isEmpty()) {
            process.waitFor(3,TimeUnit.SECONDS)
            errorReader.join(100)
            if(!process.isAlive && process.exitValue()!=0) throw IOException("Audio decode: "+errors.toString().takeLast(500))
            return null
        }
        if(bytes.size%(channels*width)!=0) throw IOException("Incomplete PCM frame")
        val data=FloatArray(bytes.size/width)
        val buffer=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if(pcm16){for(i in data.indices)data[i]=buffer.short/32768f}else buffer.asFloatBuffer().get(data)
        return data
    }
    override fun close() {
        process.destroyForcibly()
        runCatching { process.inputStream.close() }; runCatching { process.errorStream.close() };runCatching { resource?.close() }
    }
}
