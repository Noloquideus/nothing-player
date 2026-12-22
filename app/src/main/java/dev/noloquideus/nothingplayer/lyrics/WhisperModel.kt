package dev.noloquideus.nothingplayer.lyrics

import java.util.Locale

enum class WhisperModel(
    val title: String,
    val subtitle: String,
    val fileName: String,
    val downloadUrl: String,
    val approximateBytes: Long,
) {
    TINY(
        title = "Tiny",
        subtitle = "~75 MB · fast, slightly less accurate",
        fileName = "ggml-tiny.bin",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin?download=true",
        approximateBytes = 75L * 1024L * 1024L,
    ),
    BASE(
        title = "Base",
        subtitle = "~142 MB · best balance for a phone",
        fileName = "ggml-base.bin",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin?download=true",
        approximateBytes = 142L * 1024L * 1024L,
    ),
    SMALL(
        title = "Small",
        subtitle = "~466 MB · higher accuracy, longer processing",
        fileName = "ggml-small.bin",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small.bin?download=true",
        approximateBytes = 466L * 1024L * 1024L,
    ),
    ;

    companion object {
        fun parse(value: String?): WhisperModel = value
            ?.let { runCatching { valueOf(it.uppercase(Locale.ROOT)) }.getOrNull() }
            ?: BASE
    }
}

data class WhisperModelDownloadState(
    val model: WhisperModel,
    val running: Boolean = false,
    val progress: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val error: String? = null,
)
