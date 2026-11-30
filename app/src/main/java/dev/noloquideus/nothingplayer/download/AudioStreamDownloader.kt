package dev.noloquideus.nothingplayer.download

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

class AudioStreamDownloader(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.MINUTES)
        .followRedirects(false)
        .build(),
) {
    suspend fun download(
        audio: ExtractedAudio,
        destination: File,
        availableBytes: Long,
        onProgress: (Int) -> Unit,
    ) = withContext(Dispatchers.IO) {
        validateMediaUrl(audio.streamUrl)
        val expected = audio.contentLength
        if (expected != null && (expected > MAX_AUDIO_BYTES || availableBytes < requiredSpace(expected))) {
            throw DownloadFailure.Storage()
        }
        var currentUrl = audio.streamUrl
        repeat(MAX_REDIRECTS + 1) { redirectCount ->
            coroutineContext.ensureActive()
            val request = Request.Builder().url(currentUrl).apply {
                audio.requestHeaders.forEach { (name, value) -> header(name, value) }
            }.build()
            try {
                client.newCall(request).execute().use { response ->
                    if (response.isRedirect) {
                        if (redirectCount == MAX_REDIRECTS) throw DownloadFailure.UnsafeResponse()
                        currentUrl = response.header("Location")?.let(currentUrl::resolve)
                            ?: throw DownloadFailure.UnsafeResponse()
                        validateMediaUrl(currentUrl)
                        return@use
                    }
                    if (!response.isSuccessful) throw DownloadFailure.Network()
                    validateMediaUrl(response.request.url)
                    val body = response.body ?: throw DownloadFailure.Network()
                    val declared = body.contentLength().takeIf { it >= 0 }
                    if (declared != null && (declared > MAX_AUDIO_BYTES || availableBytes < requiredSpace(declared))) {
                        throw DownloadFailure.Storage()
                    }
                    val total = declared ?: expected
                    destination.parentFile?.mkdirs()
                    var written = 0L
                    body.byteStream().use { input ->
                        FileOutputStream(destination).use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            while (true) {
                                coroutineContext.ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                written += count
                                if (written > MAX_AUDIO_BYTES) throw DownloadFailure.Storage()
                                output.write(buffer, 0, count)
                                total?.takeIf { it > 0 }?.let { onProgress(((written * 100) / it).toInt().coerceIn(0, 100)) }
                            }
                            output.fd.sync()
                        }
                    }
                    if (written == 0L) throw DownloadFailure.Network()
                    onProgress(100)
                    return@withContext
                }
            } catch (failure: DownloadFailure) {
                destination.delete()
                throw failure
            } catch (error: IOException) {
                destination.delete()
                throw DownloadFailure.Network(error)
            }
        }
        destination.delete()
        throw DownloadFailure.UnsafeResponse()
    }

    suspend fun downloadArtwork(url: HttpUrl?): ByteArray? = withContext(Dispatchers.IO) {
        if (url == null || !isSafeThumbnail(url)) return@withContext null
        val request = Request.Builder().url(url).build()
        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful || !isSafeThumbnail(response.request.url)) return@use null
                val body = response.body ?: return@use null
                if (body.contentLength() > MAX_ARTWORK_BYTES) return@use null
                body.source().readByteString(MAX_ARTWORK_BYTES + 1).toByteArray()
                    .takeIf { it.size <= MAX_ARTWORK_BYTES }
            }
        }.getOrNull()
    }

    private fun validateMediaUrl(url: HttpUrl) {
        if (url.scheme != "https" || !url.host.endsWith(".googlevideo.com")) {
            throw DownloadFailure.UnsafeResponse()
        }
    }

    private fun isSafeThumbnail(url: HttpUrl) = url.scheme == "https" &&
        (url.host == "i.ytimg.com" || url.host.endsWith(".ytimg.com") || url.host.endsWith(".ggpht.com"))

    private fun requiredSpace(downloadBytes: Long) = downloadBytes * 3 + MIN_FREE_BYTES

    private companion object {
        const val MAX_REDIRECTS = 3
        const val MAX_AUDIO_BYTES = 1024L * 1024 * 1024
        const val MAX_ARTWORK_BYTES = 2L * 1024 * 1024
        const val MIN_FREE_BYTES = 32L * 1024 * 1024
    }
}
