package dev.noloquideus.nothingplayer.download

import java.io.Closeable

class LameEncoder(sampleRate: Int, val channels: Int, quality: Int = 0) : Closeable {
    private var handle = nativeInit(sampleRate, channels, quality)

    init {
        check(handle != 0L) { "Unable to initialize MP3 encoder" }
    }

    fun encode(pcm: ShortArray, samplesPerChannel: Int, output: ByteArray): Int {
        check(handle != 0L) { "MP3 encoder is closed" }
        require(samplesPerChannel >= 0 && samplesPerChannel * channels <= pcm.size)
        return nativeEncode(handle, pcm, samplesPerChannel, output)
    }

    fun flush(output: ByteArray): Int {
        check(handle != 0L) { "MP3 encoder is closed" }
        return nativeFlush(handle, output)
    }

    override fun close() {
        val owned = handle
        if (owned != 0L) {
            handle = 0L
            nativeClose(owned)
        }
    }

    private external fun nativeInit(sampleRate: Int, channels: Int, quality: Int): Long
    private external fun nativeEncode(handle: Long, pcm: ShortArray, samplesPerChannel: Int, output: ByteArray): Int
    private external fun nativeFlush(handle: Long, output: ByteArray): Int
    private external fun nativeClose(handle: Long)

    companion object {
        init {
            System.loadLibrary("nothing_lame")
        }
    }
}
