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
    if (firstKey == "Unknown" || secondKey == "Unknown" || firstKey == "—" || secondKey == "—") return 0f
    val first = parseKey(firstKey) ?: return 0f
    val second = parseKey(secondKey) ?: return 0f
    val rootDistance = ((first.first - second.first + 18) % 12) - 6
    val sameMode = first.second == second.second
    return when {
        first == second -> 1f
        sameMode && abs(rootDistance) == 1 -> .82f
        !sameMode && (rootDistance == 0 || (first.first == 9 && second.first == 0) || (first.first == 0 && second.first == 9)) -> .76f
        sameMode && abs(rootDistance) == 2 -> .52f
        else -> .16f
    }
}

private fun parseKey(value: String): Pair<Int, Boolean>? {
    val name = value.trim().removeSuffix("m")
    val minor = value.trim().endsWith("m")
    val root = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B").indexOf(name)
    return root.takeIf { it >= 0 }?.let { it to minor }
}
