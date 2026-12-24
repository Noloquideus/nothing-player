package dev.noloquideus.nothingplayer.recognition

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import dev.noloquideus.nothingplayer.lyrics.WhisperAudioConverter
import dev.noloquideus.nothingplayer.settings.ApiKeyStore
import dev.noloquideus.nothingplayer.data.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sqrt
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import android.util.Base64
import com.mrsep.musicrecognizer.core.recognition.shazam.SongRecSignature
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID
import android.os.SystemClock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex

enum class RecognitionSource(val label: String) {
    LOCAL("Local library · exact file"),
    SHAZAM("Shazam · Audile/SongRec"),
    AUDD("AudD · trial/key"),
    ACRCLOUD("ACRCloud · key"),
    ACOUSTID("AcoustID · Chromaprint"),
}

enum class RecognitionProcessingStage { FINGERPRINTING, MATCHING, AGGREGATING }

data class RecognitionMatch(
    val title: String,
    val artist: String,
    val source: RecognitionSource,
    val score: Double? = null,
    val recordingId: String? = null,
    val album: String? = null,
)

/** Microphone and file recognition. Each provider is queried directly with the user's own credentials. */
private val microphoneSession = Mutex()

class RecognitionRepository(private val context: Context) {
    private val keys = ApiKeyStore(context)
    private val preferences = context.getSharedPreferences("recognition_settings", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder().callTimeout(35, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val activeCalls = ConcurrentHashMap.newKeySet<Call>()

    fun cancelCurrentRequest() { activeCalls.forEach(Call::cancel) }

    fun configured(source: RecognitionSource): Boolean = when (source) {
        RecognitionSource.LOCAL -> true
        RecognitionSource.SHAZAM -> true
        RecognitionSource.AUDD -> !keys.get(ApiKeyStore.Provider.AUDD).isNullOrBlank()
        RecognitionSource.ACRCLOUD -> listOf(ApiKeyStore.Provider.ACRCLOUD_HOST, ApiKeyStore.Provider.ACRCLOUD_KEY,
            ApiKeyStore.Provider.ACRCLOUD_SECRET).all { !keys.get(it).isNullOrBlank() }
        RecognitionSource.ACOUSTID -> !keys.get(ApiKeyStore.Provider.ACOUST_ID).isNullOrBlank()
    }

    fun setKey(provider: ApiKeyStore.Provider, value: String) = keys.set(provider, value)


    fun clearKey(provider: ApiKeyStore.Provider) = keys.clear(provider)


    fun hasKey(provider: ApiKeyStore.Provider): Boolean = !keys.get(provider).isNullOrBlank()

    fun selectedSources(): Set<RecognitionSource> = preferences.getStringSet("selected_sources", null)
        ?.mapNotNull { name -> runCatching { RecognitionSource.valueOf(name) }.getOrNull() }
        ?.toSet()
        ?.takeIf { it.isNotEmpty() }
        ?: setOf(RecognitionSource.SHAZAM)

    fun setSelectedSources(sources: Set<RecognitionSource>) {
        preferences.edit().putStringSet("selected_sources", sources.map { it.name }.toSet()).apply()
    }

    suspend fun recordMicrophone(onLevel: suspend (progress: Float, level: Float) -> Unit = { _, _ -> }): AudioSample {
        check(microphoneSession.tryLock()) { "Microphone recognition already in progress" }
        var temporary: File? = null
        try {
            return withContext(Dispatchers.IO) {
                val rate = 16_000
                val minimum = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                require(minimum > 0) { "Microphone is unavailable" }
                val recorder = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, minimum.coerceAtLeast(4096))
                val sample = ShortArray(rate * 12)
                try {
                    require(recorder.state == AudioRecord.STATE_INITIALIZED) { "Microphone could not start" }
                    recorder.startRecording()
                    require(recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "Microphone did not start" }
                    var offset = 0
                    val deadline = SystemClock.elapsedRealtime() + 16_000L
                    while (offset < sample.size) {
                        currentCoroutineContext().ensureActive()
                        check(SystemClock.elapsedRealtime() < deadline) { "Microphone timed out" }
                        val count = recorder.read(sample, offset, minOf(2048, sample.size - offset))
                        if (count < 0) error("Microphone recording failed ($count)")
                        if (count == 0) continue
                        var energy = 0.0
                        for (index in offset until offset + count) {
                            val normalized = sample[index].toDouble() / Short.MAX_VALUE
                            energy += normalized * normalized
                        }
                        offset += count
                        val level = (sqrt(energy / count) * 7.0).toFloat().coerceIn(0f, 1f)
                        onLevel(offset.toFloat() / sample.size, level)
                    }
                } finally {
                    if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) runCatching { recorder.stop() }
                    recorder.release()
                }
                val file = File.createTempFile("recognition-", ".wav", context.cacheDir).also { temporary = it }
                try { writeWav(file, sample, rate) }
                catch (error: Exception) { file.delete(); throw error }
                AudioSample(file, sample, sample.size / rate)
            }
        } catch (error: Throwable) {
            temporary?.delete()
            throw error
        } finally {
            microphoneSession.unlock()
        }
    }

    suspend fun fromFile(uri: Uri): AudioSample = withContext(Dispatchers.IO) {
        val source = File.createTempFile("recognition-source-", ".audio", context.cacheDir)
        val wav = File.createTempFile("recognition-file-", ".wav", context.cacheDir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            context.contentResolver.openInputStream(uri)?.use { input ->
                source.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        copied += read
                        require(copied <= 250L * 1024 * 1024) { "Audio file is larger than 250 MiB" }
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                    }
                }
            }
                ?: error("Audio file is unavailable")
            val retriever = android.media.MediaMetadataRetriever()
            val seconds = try {
                retriever.setDataSource(source.absolutePath)
                (retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L)
                    .div(1000L).toInt().coerceAtLeast(1)
            } finally { retriever.release() }
            require(seconds <= 30 * 60) { "Choose an audio file shorter than 30 minutes" }
            WhisperAudioConverter.toWav16kMono(source, wav, maxDurationSeconds = 120)
            val shorts = WavPcm16Reader.read(wav, 16_000 * 120)
            AudioSample(wav, shorts, seconds, digest.digest().joinToString("") { "%02x".format(it) })
        } catch (cancelled: CancellationException) {
            wav.delete()
            throw cancelled
        } catch (error: Exception) {
            wav.delete()
            throw error
        } finally { source.delete() }
    }

    suspend fun recognize(
        sample: AudioSample,
        sources: List<RecognitionSource>,
        onStage: (RecognitionProcessingStage) -> Unit = {},
    ): Pair<List<RecognitionMatch>, List<String>> =
        withContext(Dispatchers.IO) {
            val local = sample.audioHash?.let { hash ->
                val database = AppDatabase.get(context)
                val track = database.trackDao().findByAudioHash(hash)
                    ?: database.trackAudioVariantDao().findByAudioHash(hash)?.let { database.trackDao().getByUri(it.trackUri) }
                track?.let { RecognitionMatch(it.title, it.artist, RecognitionSource.LOCAL) }
            }
            if (local != null && sources.size <= 1) return@withContext listOf(local) to emptyList()
            if (sample.audioHash == null && sources.all { it == RecognitionSource.LOCAL }) {
                return@withContext emptyList<RecognitionMatch>() to listOf("Local exact matching requires an audio file")
            }
            val errors = mutableListOf<String>()
            val results = sources.distinct().filter { it != RecognitionSource.LOCAL }.flatMap { source ->
                currentCoroutineContext().ensureActive()
                try {
                    onStage(if (source == RecognitionSource.SHAZAM || source == RecognitionSource.ACOUSTID)
                        RecognitionProcessingStage.FINGERPRINTING else RecognitionProcessingStage.MATCHING)
                    when (source) {
                        RecognitionSource.SHAZAM -> shazam(sample, onStage)
                        RecognitionSource.AUDD -> audd(sample)
                        RecognitionSource.ACRCLOUD -> acrcloud(sample)
                        RecognitionSource.ACOUSTID -> acoustid(sample, onStage)
                        RecognitionSource.LOCAL -> emptyList()
                    }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (error: Exception) {
                    errors += "${source.label}: ${error.message ?: "request failed"}"
                    emptyList()
                }
            }
            onStage(RecognitionProcessingStage.AGGREGATING)
            (listOfNotNull(local) + results).distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}|${it.source.name}" } to errors
        }

    private suspend fun shazam(sample: AudioSample, onStage: (RecognitionProcessingStage) -> Unit): List<RecognitionMatch> {
        val length = minOf(sample.pcm.size, 16_000 * 12)
        require(length >= 16_000 * 3) { "At least 3 seconds of audio are required" }
        val offset = ((sample.pcm.size - length) / 2).coerceAtLeast(0)
        val signature = SongRecSignature.fromPcm16Mono16kHz(sample.pcm.copyOfRange(offset, offset + length))
        val timestamp = System.currentTimeMillis() / 1000
        val payload = buildJsonObject {
            put("geolocation", buildJsonObject {
                put("altitude", 0.0); put("latitude", 0.0); put("longitude", 0.0)
            })
            put("signature", buildJsonObject {
                put("samplems", length * 1000L / 16_000)
                put("timestamp", timestamp)
                put("uri", signature)
            })
            put("timestamp", timestamp)
            put("timezone", "Europe/London")
        }
        val url = "https://amp.shazam.com/discovery/v5/en/US/web/-/tag/" +
            "${UUID.randomUUID()}/${UUID.randomUUID()}?sync=true&webv3=true&sampling=true" +
            "&shazamapiversion=v3"
        val request = Request.Builder().url(url)
            .header("User-Agent", "Mozilla/5.0 (Android; Mobile) AppleWebKit/537.36 Chrome/130 Mobile Safari/537.36")
            .header("Content-Language", "en_US")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        onStage(RecognitionProcessingStage.MATCHING)
        val root = json.parseToJsonElement(execute(request)).jsonObject
        val track = root["track"]?.takeUnless { it.toString() == "null" }?.jsonObject ?: return emptyList()
        val title = track.string("title")
        if (title.isBlank()) return emptyList()
        return listOf(RecognitionMatch(title, track.string("subtitle"), RecognitionSource.SHAZAM))
    }

    private suspend fun audd(sample: AudioSample): List<RecognitionMatch> {
        val key = keys.get(ApiKeyStore.Provider.AUDD) ?: error("Add your AudD API key")
        val clip = wavBytes(sample.pcm.copyOf(minOf(sample.pcm.size, 16_000 * 12)), 16_000)
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("api_token", key)
            .addFormDataPart("file", "sample.wav", clip.toRequestBody("audio/wav".toMediaType()))
            .build()
        val response = execute(Request.Builder().url("https://api.audd.io/").post(body).build())
        val root = json.parseToJsonElement(response).jsonObject
        if (root.string("status") != "success") {
            error(root["error"]?.jsonObject?.string("error_message")?.ifBlank { null }
                ?: "AudD request failed")
        }
        val result = root["result"]?.takeUnless { it.toString() == "null" }?.jsonObject
            ?: return emptyList()
        val title = result.string("title")
        if (title.isBlank()) return emptyList()
        return listOf(RecognitionMatch(title, result.string("artist"), RecognitionSource.AUDD,
            album = result.string("album")))
    }

    private suspend fun acrcloud(sample: AudioSample): List<RecognitionMatch> {
        val host = keys.get(ApiKeyStore.Provider.ACRCLOUD_HOST)?.removePrefix("https://")?.trimEnd('/')
            ?: error("Add ACRCloud host")
        require(host.matches(Regex("[A-Za-z0-9.-]+")) && host.endsWith(".acrcloud.com", ignoreCase = true)) {
            "Use the ACRCloud identify host from your project settings"
        }
        val key = keys.get(ApiKeyStore.Provider.ACRCLOUD_KEY) ?: error("Add ACRCloud key")
        val secret = keys.get(ApiKeyStore.Provider.ACRCLOUD_SECRET) ?: error("Add ACRCloud secret")
        val stamp = (System.currentTimeMillis() / 1000).toString()
        val signed = "POST\n/v1/identify\n$key\naudio\n1\n$stamp"
        val mac = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(secret.toByteArray(), "HmacSHA1")) }
        val signature = Base64.encodeToString(mac.doFinal(signed.toByteArray()), Base64.NO_WRAP)
        val clip = wavBytes(sample.pcm.copyOf(minOf(sample.pcm.size, 16_000 * 12)), 16_000)
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("access_key", key).addFormDataPart("data_type", "audio")
            .addFormDataPart("signature_version", "1").addFormDataPart("timestamp", stamp)
            .addFormDataPart("signature", signature).addFormDataPart("sample_bytes", clip.size.toString())
            .addFormDataPart("sample", "sample.wav", clip.toRequestBody("audio/wav".toMediaType()))
            .build()
        val root = json.parseToJsonElement(execute(Request.Builder().url("https://$host/v1/identify").post(body).build())).jsonObject
        val status = root["status"]?.jsonObject ?: error("ACRCloud response has no status")
        val statusCode = status["code"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
            ?: error("ACRCloud response has an invalid status")
        if (statusCode == 1001) return emptyList()
        if (statusCode != 0) error("ACRCloud error $statusCode: ${status.string("msg")}")
        val music = root["metadata"]?.jsonObject?.get("music")?.jsonArray ?: return emptyList()
        return music.take(5).mapNotNull { item ->
            val row = item.jsonObject
            val title = row.string("title")
            if (title.isBlank()) return@mapNotNull null
            val artist = row["artists"]?.jsonArray?.joinToString(", ") { it.jsonObject.string("name") }.orEmpty()
            RecognitionMatch(title, artist, RecognitionSource.ACRCLOUD, row["score"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull(),
                album = row["album"]?.jsonObject?.string("name"))
        }
    }

    private suspend fun acoustid(sample: AudioSample, onStage: (RecognitionProcessingStage) -> Unit): List<RecognitionMatch> {
        val key = keys.get(ApiKeyStore.Provider.ACOUST_ID) ?: error("Add AcoustID application key")
        val fingerprint = NativeChromaprint.fingerprint(sample.pcm, 16_000)
            ?.takeIf(String::isNotBlank) ?: error("Chromaprint could not process audio")
        val form = FormBody.Builder().add("format", "json").add("meta", "recordings")
            .add("duration", sample.durationSeconds.toString()).add("fingerprint", fingerprint).build()
        val request = Request.Builder().url("https://api.acoustid.org/v2/lookup")
            .header("Acoustid-App-Key", key)
            .header("User-Agent", AGENT)
            .apply { keys.get(ApiKeyStore.Provider.ACOUST_ID_USER)?.let { header("Acoustid-User-Key", it) } }
            .post(form).build()
        onStage(RecognitionProcessingStage.MATCHING)
        val root = json.parseToJsonElement(execute(request)).jsonObject
        if (root.string("status") != "ok") error(root["error"]?.jsonObject?.string("message") ?: "AcoustID lookup failed")
        return root["results"]?.jsonArray.orEmpty().flatMap { item ->
            val row = item.jsonObject
            val score = row["score"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
            row["recordings"]?.jsonArray.orEmpty().mapNotNull { recording ->
                val rec = recording.jsonObject
                val title = rec.string("title")
                if (title.isBlank()) return@mapNotNull null
                val artist = rec["artists"]?.jsonArray?.joinToString(", ") { it.jsonObject.string("name") }.orEmpty()
                RecognitionMatch(title, artist, RecognitionSource.ACOUSTID, score, rec.string("id"))
            }
        }.sortedByDescending { it.score ?: Double.NEGATIVE_INFINITY }.take(8)
    }

    suspend fun enrich(match: RecognitionMatch): RecognitionMatch = withContext(Dispatchers.IO) {
        val id = match.recordingId ?: return@withContext match
        try {
            val url = "https://musicbrainz.org/ws/2/recording/${URLEncoder.encode(id, "UTF-8")}?inc=artist-credits+releases&fmt=json"
            val row = json.parseToJsonElement(execute(Request.Builder().url(url).header("User-Agent", AGENT).build())).jsonObject
            val album = row["releases"]?.jsonArray?.firstOrNull()?.jsonObject?.string("title")
            match.copy(album = album ?: match.album)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            match
        }
    }

    private suspend fun execute(request: Request): String = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        activeCalls.add(call)
        continuation.invokeOnCancellation { call.cancel(); activeCalls.remove(call) }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, error: IOException) {
                activeCalls.remove(call)
                if (continuation.isActive) continuation.resumeWith(Result.failure(error))
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use {
                        if (!it.isSuccessful) error("HTTP ${it.code} from ${it.request.url.host}")
                        val bytes = it.body?.byteStream()?.readNBytes(1_048_577) ?: ByteArray(0)
                        require(bytes.size <= 1_048_576) { "Provider response is too large" }
                        if (continuation.isActive) continuation.resumeWith(Result.success(bytes.toString(Charsets.UTF_8)))
                    }
                } catch (error: Exception) {
                    if (continuation.isActive) continuation.resumeWith(Result.failure(error))
                } finally {
                    activeCalls.remove(call)
                }
            }
        })
    }

    private fun kotlinx.serialization.json.JsonObject.string(key: String) = this[key]?.jsonPrimitive?.contentOrNull.orEmpty()

    companion object {
        const val AGENT = "NothingPlayer/0.4 (https://github.com/Noloquideus/nothing-player)"

        private fun writeWav(file: File, pcm: ShortArray, sampleRate: Int) {
            FileOutputStream(file).use { it.write(wavBytes(pcm, sampleRate)) }
        }

        private fun wavBytes(pcm: ShortArray, sampleRate: Int): ByteArray {
            val data = ByteBuffer.allocate(44 + pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            data.put("RIFF".toByteArray()).putInt(36 + pcm.size * 2).put("WAVEfmt ".toByteArray())
            data.putInt(16).putShort(1).putShort(1).putInt(sampleRate).putInt(sampleRate * 2)
            data.putShort(2).putShort(16).put("data".toByteArray()).putInt(pcm.size * 2)
            pcm.forEach(data::putShort)
            return data.array()
        }
    }
}

data class AudioSample(val file: File, val pcm: ShortArray, val durationSeconds: Int, val audioHash: String? = null) {
    val quality: SignalQuality by lazy { SignalQualityAnalyzer.classify(pcm) }
}
