package dev.noloquideus.nothingplayer.dna

import kotlin.math.abs
import kotlin.math.sqrt

data class MetricDifference(
    val metric: String,
    val firstValue: Float,
    val secondValue: Float,
    val difference: Float,
)

data class DnaComparison(
    val similarity: Float,
    val harmonicCompatibility: Float,
    val tempoDifference: Int,
    val loudnessDifference: Float,
    val metricDifferences: List<MetricDifference>,
)

/** Normalized weighted comparison used by DNA mixes and the Harmony queue. */
fun compareAudioDna(first: AudioDnaEntity, second: AudioDnaEntity): DnaComparison {
    val metrics = listOf(
        "Energy" to (first.energy.toFloat() to second.energy.toFloat()),
        "Bass" to (first.bass.toFloat() to second.bass.toFloat()),
        "Brightness" to (first.brightness.toFloat() to second.brightness.toFloat()),
        "Warmth" to (first.warmth.toFloat() to second.warmth.toFloat()),
        "Dynamic" to (first.dynamic.toFloat() to second.dynamic.toFloat()),
        "Rhythm" to (first.rhythmic.toFloat() to second.rhythmic.toFloat()),
        "Atmosphere" to (first.atmospheric.toFloat() to second.atmospheric.toFloat()),
        "Danceability" to (first.danceability.toFloat() to second.danceability.toFloat()),
        "Valence" to (first.valence.toFloat() to second.valence.toFloat()),
    )
    val differences = metrics.map { (name, values) ->
        MetricDifference(name, values.first, values.second, abs(values.first - values.second) / 100f)
    }
    val distance = sqrt(differences.sumOf { (it.difference * it.difference).toDouble() } / differences.size)
    val harmony = harmonicCompatibility(first.musicalKey, second.musicalKey)
    return DnaComparison(
        similarity = (1f - distance.toFloat()).coerceIn(0f, 1f) * 100f,
        harmonicCompatibility = harmony,
        tempoDifference = if (first.bpm > 0 && second.bpm > 0) abs(first.bpm - second.bpm) else 0,
        loudnessDifference = abs(first.loudnessLufs - second.loudnessLufs),
        metricDifferences = differences,
    )
}

/** Camelot-style compatibility: same key, adjacent fifth, or relative major/minor. */
fun harmonicCompatibility(firstKey: String, secondKey: String): Float {
    val first = parseKey(firstKey) ?: return 0f
    val second = parseKey(secondKey) ?: return 0f
    val firstCamelot = first.camelot
    val secondCamelot = second.camelot
    val wheelDistance = abs(firstCamelot.first - secondCamelot.first).let { minOf(it, 12 - it) }
    val modeDistance = abs(firstCamelot.second - secondCamelot.second)
    return when {
        firstCamelot == secondCamelot -> 1f
        modeDistance == 0 && wheelDistance == 1 -> .86f
        modeDistance == 1 && wheelDistance == 0 -> .80f
        modeDistance == 1 && wheelDistance == 1 -> .68f
        modeDistance == 0 && wheelDistance == 2 -> .55f
        else -> .10f
    }
}

private data class ParsedKey(val root: Int, val minor: Boolean) {
    /** Camelot wheel position: 0..11 and A/B mode (A=minor, B=major). */
    val camelot: Pair<Int, Int>
        get() {
            val minorRoots = intArrayOf(8, 3, 10, 5, 0, 7, 2, 9, 4, 11, 6, 1)
            val majorRoots = intArrayOf(11, 6, 1, 8, 3, 10, 5, 0, 7, 2, 9, 4)
            val position = (if (minor) minorRoots else majorRoots).indexOf(root).takeIf { it >= 0 } ?: 0
            return position to if (minor) 0 else 1
        }
}

private fun parseKey(raw: String): ParsedKey? {
    val value = raw.trim().replace("♯", "#").replace("♭", "b")
    if (value.isBlank() || value.equals("unknown", true) || value == "—") return null
    val camelot = Regex("^(1[0-2]|[1-9])\\s*([AB])$", RegexOption.IGNORE_CASE).matchEntire(value)
    if (camelot != null) {
        val number = camelot.groupValues[1].toInt() - 1
        val minor = camelot.groupValues[2].equals("A", true)
        val roots = if (minor) intArrayOf(8, 3, 10, 5, 0, 7, 2, 9, 4, 11, 6, 1) else intArrayOf(11, 6, 1, 8, 3, 10, 5, 0, 7, 2, 9, 4)
        return ParsedKey(roots[number], minor)
    }
    val match = Regex("^([A-Ga-g])([#b]?)(m|min|minor)?$").matchEntire(value) ?: return null
    val names = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    val rootName = match.groupValues[1].uppercase() + match.groupValues[2]
    val flatRoots = mapOf("Db" to "C#", "Eb" to "D#", "Gb" to "F#", "Ab" to "G#", "Bb" to "A#", "Cb" to "B", "Fb" to "E")
    val normalized = flatRoots[rootName] ?: rootName
    return names.indexOf(normalized).takeIf { it >= 0 }?.let { ParsedKey(it, match.groupValues[3].isNotEmpty()) }
}
