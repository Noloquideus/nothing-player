package dev.noloquideus.nothingplayer.lyrics

import dev.noloquideus.nothingplayer.settings.ApiKeyStore
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

class GroqTranscriptionProvider(
    private val keyStore: ApiKeyStore,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.MINUTES)
        .writeTimeout(3, TimeUnit.MINUTES)
        .build(),
) : TranscriptionProvider {
    override suspend fun transcribe(audio: File, language: String?): TranscriptionResult {
        val key = keyStore.get(ApiKeyStore.Provider.GROQ) ?: throw MissingProviderKeyException()
        if (!audio.isFile || audio.length() <= 0L) throw ProviderRequestException("Audio file is unavailable")
        if (audio.length() > MAX_FILE_BYTES) throw ProviderRequestException("Groq free upload limit is 25 MB; choose a shorter or smaller MP3")
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", audio.name, audio.asRequestBody("audio/mpeg".toMediaType()))
            .addFormDataPart("model", MODEL)
            .addFormDataPart("response_format", "verbose_json")
            .addFormDataPart("timestamp_granularities[]", "segment")
            .apply { language?.takeIf(String::isNotBlank)?.let { addFormDataPart("language", it) } }
            .build()
        val response = client.newCall(Request.Builder()
            .url(ENDPOINT)
            .header("Authorization", "Bearer $key")
            .header("Accept", "application/json")
            .post(body)
            .build()).execute()
        response.use {
            val payload = it.body?.string().orEmpty()
            if (!it.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(payload).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()?.takeIf(String::isNotBlank)
                throw ProviderRequestException(detail ?: "Groq request failed (${it.code})")
            }
            val root = Json.parseToJsonElement(payload).jsonObject
            val text = root["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val segments = root["segments"]?.jsonArray.orEmpty().mapNotNull { item ->
                val json = item.jsonObject
                val start = json["start"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                val end = json["end"]?.jsonPrimitive?.doubleOrNull ?: start
                val line = json["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (line.isBlank()) null else TranscriptionSegment((start * 1_000).toLong(), (end * 1_000).toLong(), line)
            }
            if (text.isBlank() && segments.isEmpty()) throw ProviderRequestException("Groq returned no transcript")
            return TranscriptionResult(text = text.ifBlank { segments.joinToString(" ") { segment -> segment.text } }, segments = segments)
        }
    }

    private companion object {
        const val ENDPOINT = "https://api.groq.com/openai/v1/audio/transcriptions"
        const val MODEL = "whisper-large-v3-turbo"
        const val MAX_FILE_BYTES = 25L * 1024L * 1024L
    }
}
