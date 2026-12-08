package dev.noloquideus.nothingplayer.data

object ArtistNameParser {
    private val separators = Regex(
        "\\s+(?:feat(?:uring)?|ft)\\.?\\s+|\\s+with\\s+|\\s*[&,;×+]\\s*|\\s+x\\s+|\\s*/\\s*",
        RegexOption.IGNORE_CASE,
    )

    fun split(value: String): List<String> {
        val cleaned = value
            .replace(Regex("[()\\[\\]]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return separators.split(cleaned)
            .map { it.trim().trim('-', '–', '—') }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .ifEmpty { listOf(value.trim().ifBlank { "Unknown artist" }) }
    }
}
