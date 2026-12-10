package dev.noloquideus.nothingplayer.lyrics

import java.io.File

data class TranscriptionSegment(val startMs: Long, val endMs: Long, val text: String)

data class TranscriptionResult(
    val text: String,
    val segments: List<TranscriptionSegment>,
) {
    fun toLrc(): String = segments.filter { it.text.isNotBlank() }.joinToString("\n") {
        "[${it.startMs / 60_000L}:${((it.startMs % 60_000L) / 1_000L).toString().padStart(2, '0')}.${(it.startMs % 1_000L).toString().padStart(3, '0')}]${it.text.trim()}"
    }
}

interface TranscriptionProvider {
    suspend fun transcribe(audio: File, language: String? = null): TranscriptionResult
}

class MissingProviderKeyException : IllegalStateException("Add your Groq API key in Lyrics settings first")
class ProviderRequestException(message: String) : IllegalStateException(message)
