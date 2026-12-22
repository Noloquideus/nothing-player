package dev.noloquideus.nothingplayer.download

import java.io.File
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Only public HTTPS endpoints; content nodes may redirect to another public host. */
internal class AuthorizedAudioDownloader {
    private val client = OkHttpClient.Builder()
        .dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> =
                Dns.SYSTEM.lookup(hostname).filter(::isPublicAddress).ifEmpty { throw UnknownHostException("Non-public download host") }
        })
        .proxy(java.net.Proxy.NO_PROXY)
        .followRedirects(false).followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun artwork(url: String?): ByteArray? = withContext(Dispatchers.IO) {
        try {
            var next = url?.toHttpUrlOrNull() ?: return@withContext null
            repeat(6) {
                coroutineContext.ensureActive()
                if (!next.isHttps || next.port != 443 || next.username.isNotEmpty() || next.password.isNotEmpty()) return@withContext null
                client.newCall(Request.Builder().url(next).build()).execute().use { response ->
                    if (response.code in 300..399) next = response.header("Location")?.let(next::resolve) ?: return@withContext null
                    else {
                        val body = response.body ?: return@withContext null
                        if (!response.isSuccessful || body.contentType()?.type != "image" || body.contentLength() > 2_000_000) return@withContext null
                        val source = body.source()
                        val buffer = okio.Buffer()
                        while (true) {
                            coroutineContext.ensureActive()
                            val count = source.read(buffer, 8192L)
                            if (count == -1L) break
                            if (buffer.size > 2_000_000) return@withContext null
                        }
                        return@withContext buffer.readByteArray()
                    }
                }
            }
            null
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { null }
    }

    suspend fun download(url: String, directory: File, progress: (Int?) -> Unit): File = withContext(Dispatchers.IO) {
        var next = url.toHttpUrlOrNull() ?: error("Invalid download URL")
        repeat(6) {
            coroutineContext.ensureActive()
            require(next.isHttps && next.port == 443 && next.username.isEmpty() && next.password.isEmpty()) { "Invalid download destination" }
            val request = Request.Builder().url(next).build()
            client.newCall(request).execute().use { response ->
                if (response.code in 300..399) {
                    next = response.header("Location")?.let(next::resolve) ?: error("Invalid redirect")
                } else {
                    require(response.isSuccessful) { "Download source unavailable" }
                    val body = response.body ?: error("Empty download")
                    val length = body.contentLength()
                    require(length <= MAX_BYTES) { "Audio file is too large" }
                    val staged = File(directory, "source.audio")
                    body.byteStream().use { input ->
                        staged.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var total = 0L
                            while (true) {
                                coroutineContext.ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                require(total <= MAX_BYTES) { "Audio file is too large" }
                                output.write(buffer, 0, count)
                                progress(if (length > 0) (total * 100 / length).toInt().coerceIn(0, 100) else null)
                            }
                        }
                    }
                    val extension = audioExtension(staged) ?: error("Unsupported audio format")
                    val actual = File(directory, "source." + extension)
                    check(staged.renameTo(actual)) { "Could not stage audio" }
                    return@withContext actual
                }
            }
        }
        error("Too many download redirects")
    }
    private companion object { const val MAX_BYTES = 250L * 1024 * 1024 }
}

internal fun isPublicAddress(address: InetAddress): Boolean {
    if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
        address.isSiteLocalAddress || address.isMulticastAddress) return false
    val b = address.address.map { it.toInt() and 255 }
    return if (b.size == 4) {
        val a = b[0]; val second = b[1]
        a !in listOf(0, 10, 127) && a < 224 &&
            !(a == 192 && (second == 168 || second == 0)) && !(a == 198 && second in 18..19) &&
            !(a == 100 && second in 64..127) && !(a == 169 && second == 254) &&
            !(a == 172 && second in 16..31)
    } else b.size == 16 && (b[0] and 0xe0) == 0x20 && !(b[0] == 0x20 && b[1] == 0x01 && b[2] == 0x0d && b[3] == 0xb8)
}

internal fun audioExtension(file: File): String? {
    val h = ByteArray(16)
    val size = file.inputStream().use { it.read(h) }
    if (size < 12) return null
    fun at(offset: Int, signature: String) = h.copyOfRange(offset, offset + signature.length).toString(Charsets.US_ASCII) == signature
    return when {
        at(0, "ID3") -> "mp3"
        at(0, "fLaC") -> "flac"
        at(0, "OggS") -> "ogg"
        at(0, "RIFF") && at(8, "WAVE") -> "wav"
        at(0, "FORM") && (at(8, "AIFF") || at(8, "AIFC")) -> "aiff"
        at(4, "ftyp") -> "m4a"
        h[0].toInt() and 255 == 0xff && h[1].toInt() and 0xf6 == 0xf0 -> "aac"
        h[0].toInt() and 255 == 0xff && h[1].toInt() and 0xe0 == 0xe0 -> "mp3"
        else -> null
    }
}
