package dev.noloquideus.nothingplayer.download

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.job

class AudioStreamDownloader(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.MINUTES)
        .followRedirects(false)
        .build(),
) {
    suspend fun downloadDirect(url: String, destination: File, onProgress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Android; Nothing Player)").build()
        client.newCall(request).useCancellable { response ->
            if (!response.isSuccessful) throw DownloadFailure.Network(IOException("HTTP ${response.code}"))
            val body = response.body ?: throw DownloadFailure.Network()
            val total = body.contentLength().takeIf { it > 0 }
            var written = 0L
            destination.parentFile?.mkdirs()
            body.byteStream().use { input -> FileOutputStream(destination).use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    coroutineContext.ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    written += count
                    if (written > MAX_AUDIO_BYTES) throw DownloadFailure.Storage()
                    output.write(buffer, 0, count)
                    total?.let { onProgress((written * 100 / it).toInt().coerceIn(0, 100)) }
                }
                output.fd.sync()
            } }
            if (written < 1024) throw DownloadFailure.Network()
            onProgress(100)
        }
    }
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
                client.newCall(request).useCancellable { response ->
                    if (response.isRedirect) {
                        if (redirectCount == MAX_REDIRECTS) throw DownloadFailure.UnsafeResponse()
                        currentUrl = response.header("Location")?.let(currentUrl::resolve)
                            ?: throw DownloadFailure.UnsafeResponse()
                        validateMediaUrl(currentUrl)
                        return@useCancellable
                    }
                    if (!response.isSuccessful) {
                        if (response.code == 403) throw DownloadFailure.Verification()
                        throw DownloadFailure.Network(IOException("HTTP ${response.code} from ${response.request.url.host}"))
                    }
                    validateMediaUrl(response.request.url)
                    val body = response.body ?: throw DownloadFailure.Network()
                    val declared = body.contentLength().takeIf { it >= 0 }
                    if (declared != null && (declared > MAX_AUDIO_BYTES || availableBytes < requiredSpace(declared))) {
                        throw DownloadFailure.Storage()
                    }
                    val total = declared ?: expected
                    destination.parentFile?.mkdirs()
                    var written = 0L
                    var lastProgress = -1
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
                                total?.takeIf { it > 0 }?.let {
                                    val progress = ((written * 100) / it).toInt().coerceIn(0, 100)
                                    if (progress != lastProgress) {
                                        lastProgress = progress
                                        onProgress(progress)
                                    }
                                }
                            }
                            output.fd.sync()
                        }
                    }
                    if (written == 0L) throw DownloadFailure.Network()
                    if (expected != null && written != expected) throw DownloadFailure.Network()
                    onProgress(100)
                    return@withContext
                }
            } catch (failure: DownloadFailure) {
                destination.delete()
                throw failure
            } catch (error: IOException) {
                destination.delete()
                coroutineContext.ensureActive()
                throw DownloadFailure.Network(error)
            }
        }
        destination.delete()
        throw DownloadFailure.UnsafeResponse()
    }

    suspend fun downloadArtwork(url: HttpUrl?): ByteArray? = withContext(Dispatchers.IO) {
        if (url == null || !isSafeThumbnail(url)) return@withContext null
        val request = Request.Builder().url(url).build()
        try {
            client.newCall(request).useCancellable { response ->
                if (!response.isSuccessful || !isSafeThumbnail(response.request.url)) return@useCancellable null
                val body = response.body ?: return@useCancellable null
                if (body.contentLength() > MAX_ARTWORK_BYTES) return@useCancellable null
                val source = body.source()
                if (source.request(MAX_ARTWORK_BYTES + 1)) return@useCancellable null
                source.readByteString().toByteArray()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            coroutineContext.ensureActive()
            null
        }
    }

    private fun validateMediaUrl(url: HttpUrl) {
        if (url.scheme != "https" || !url.host.endsWith(".googlevideo.com")) {
            throw DownloadFailure.UnsafeResponse()
        }
    }

    private fun isSafeThumbnail(url: HttpUrl) = url.scheme == "https" &&
        listOf("ytimg.com", "ggpht.com", "mp3party.net", "muzofond.fm", "hitmo.net", "tunemir.com")
            .any { host -> url.host == host || url.host.endsWith(".$host") }

    private fun requiredSpace(downloadBytes: Long) = downloadBytes * 3 + MIN_FREE_BYTES

    private companion object {
        const val MAX_REDIRECTS = 3
        const val MAX_AUDIO_BYTES = 1024L * 1024 * 1024
        const val MAX_ARTWORK_BYTES = 2L * 1024 * 1024
        const val MIN_FREE_BYTES = 32L * 1024 * 1024
    }
}

private suspend inline fun <T> okhttp3.Call.useCancellable(block: (Response) -> T): T {
    val job = coroutineContext.job
    val cancellation = job.invokeOnCompletion { if (job.isCancelled) cancel() }
    return try {
        val response = execute()
        try {
            block(response)
        } finally {
            response.close()
        }
    } finally {
        cancellation.dispose()
    }
}
