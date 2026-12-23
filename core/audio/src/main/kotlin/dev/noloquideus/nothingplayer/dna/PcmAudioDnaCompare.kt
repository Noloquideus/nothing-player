package dev.noloquideus.nothingplayer.dna

import kotlin.math.abs
import kotlin.math.sqrt

data class MetricDifference(val metric: String, val firstValue: Float, val secondValue: Float, val difference: Float)
data class SimilarityWeights(val energy: Float = .20f, val spectrum: Float = .18f, val tempo: Float = .16f, val key: Float = .14f, val timbre: Float = .18f, val loudness: Float = .06f, val truePeak: Float = .04f, val loudnessRange: Float = .04f)
data class SimilarityResult(val score: Float?, val coverage: Float, val metricDifferences: List<MetricDifference>)
data class HarmonicCompatibility(val score: Float, val confidence: Float, val known: Boolean, val first: CamelotKey? = null, val second: CamelotKey? = null)
data class DnaComparison(val similarity: Float, val harmonicCompatibility: Float, val tempoDifference: Int, val loudnessDifference: Float, val metricDifferences: List<MetricDifference>, val coverage: Float = 1f, val truePeakDifference: Float? = null, val loudnessRangeDifference: Float? = null, val harmonicConfidence: Float = 0f, val harmonicKnown: Boolean = false, val tempoKnown: Boolean = false, val tempoConfidence: Float = 0f)
enum class CamelotMode { MAJOR, MINOR }
data class CamelotKey(val number: Int, val mode: CamelotMode) { init { require(number in 1..12) } }

object PcmAudioSimilarityEngine {
    fun compare(first: AudioDnaFeatures, second: AudioDnaFeatures, weights: SimilarityWeights = SimilarityWeights()): SimilarityResult {
        val differences = mutableListOf<WeightedDifference>()
        fun add(name: String, weight: Float, left: Float?, right: Float?, scale: Float = 1f) { if (left != null && right != null && weight > 0f) differences += WeightedDifference(name, left, right, weight, scale) }
        add("Energy", weights.energy, first.energy.toFloat(), second.energy.toFloat(), 100f)
        listOf("Bass" to (first.bass to second.bass), "Brightness" to (first.brightness to second.brightness), "Warmth" to (first.warmth to second.warmth), "Atmosphere" to (first.atmospheric to second.atmospheric)).forEach { (name, v) -> add(name, weights.spectrum / 4f, v.first.toFloat(), v.second.toFloat(), 100f) }
        listOf("Dynamic" to (first.dynamic to second.dynamic), "Rhythm" to (first.rhythmic to second.rhythmic), "Danceability" to (first.danceability to second.danceability), "Valence" to (first.valence to second.valence)).forEach { (name, v) -> add(name, weights.timbre / 4f, v.first.toFloat(), v.second.toFloat(), 100f) }
        if (first.bpm > 0 && second.bpm > 0 && first.bpmConfidence >= .25f && second.bpmConfidence >= .25f) add("Tempo", weights.tempo, normalizedTempoDistance(first.bpm, second.bpm), 0f)
        val harmony = evaluateHarmonicCompatibility(first.musicalKey, second.musicalKey, first.keyConfidence, second.keyConfidence)
        if (harmony.known) add("Key", weights.key, 1f - harmony.score, 0f)
        add("LUFS", weights.loudness, first.integratedLufsMeasured, second.integratedLufsMeasured, 40f)
        add("True peak", weights.truePeak, first.truePeakDbtpMeasured, second.truePeakDbtpMeasured, 12f)
        add("LRA", weights.loudnessRange, first.loudnessRangeLuMeasured, second.loudnessRangeLuMeasured, 20f)
        val total = listOf(weights.energy, weights.spectrum, weights.tempo, weights.key, weights.timbre, weights.loudness, weights.truePeak, weights.loudnessRange).filter { it > 0f }.sum()
        val used = differences.sumOf { it.weight.toDouble() }.toFloat()
        val coverage = if (total > 0f) (used / total).coerceIn(0f, 1f) else 0f
        val distance = if (used > 0f) sqrt(differences.sumOf { val n = (abs(it.first - it.second) / it.scale).coerceIn(0f, 1f); (it.weight * n * n).toDouble() } / used).toFloat() else null
        return SimilarityResult(distance?.let { 100f * (1f - it).coerceIn(0f, 1f) }, coverage, differences.map { MetricDifference(it.name, it.first, it.second, (abs(it.first - it.second) / it.scale).coerceIn(0f, 1f)) })
    }
    private data class WeightedDifference(val name: String, val first: Float, val second: Float, val weight: Float, val scale: Float)
}

fun compareAudioDna(first: AudioDnaFeatures, second: AudioDnaFeatures): DnaComparison {
    val result = PcmAudioSimilarityEngine.compare(first, second)
    val harmony = evaluateHarmonicCompatibility(first.musicalKey, second.musicalKey, first.keyConfidence, second.keyConfidence)
    val tempoKnown = first.bpm > 0 && second.bpm > 0 && first.bpmConfidence >= .25f && second.bpmConfidence >= .25f
    val loudness = first.integratedLufsMeasured?.let { a -> second.integratedLufsMeasured?.let { b -> abs(a - b) } }
    return DnaComparison(result.score ?: 0f, harmony.score, if (tempoKnown) abs(first.bpm - second.bpm) else 0, loudness ?: 0f, result.metricDifferences, result.coverage, first.truePeakDbtpMeasured?.let { a -> second.truePeakDbtpMeasured?.let { b -> abs(a - b) } }, first.loudnessRangeLuMeasured?.let { a -> second.loudnessRangeLuMeasured?.let { b -> abs(a - b) } }, harmony.confidence, harmony.known, tempoKnown, minOf(first.bpmConfidence, second.bpmConfidence))
}

fun evaluateHarmonicCompatibility(firstKey: String?, secondKey: String?, firstConfidence: Float = 1f, secondConfidence: Float = 1f): HarmonicCompatibility {
    val first = parseCamelotKey(firstKey, firstConfidence); val second = parseCamelotKey(secondKey, secondConfidence)
    if (first == null || second == null) return HarmonicCompatibility(0f, 0f, false, first, second)
    val distance = abs(first.number - second.number).let { minOf(it, 12 - it) }
    val base = when { first == second -> 1f; first.mode == second.mode && distance == 1 -> .86f; first.mode != second.mode && distance == 0 -> .80f; first.mode != second.mode && distance == 1 -> .68f; first.mode == second.mode && distance == 2 -> .55f; else -> .10f }
    val confidence = minOf(firstConfidence, secondConfidence).coerceIn(0f, 1f)
    return HarmonicCompatibility(base, confidence, true, first, second)
}
fun harmonicCompatibility(firstKey: String?, secondKey: String?, firstConfidence: Float = 1f, secondConfidence: Float = 1f): Float = evaluateHarmonicCompatibility(firstKey, secondKey, firstConfidence, secondConfidence).score
fun parseCamelotKey(value: String?, confidence: Float = 1f): CamelotKey? {
    if (value.isNullOrBlank() || !confidence.isFinite() || confidence <= 0f) return null
    val normalized = value.trim().replace('♯', '#').replace('♭', 'b')
    if (normalized.equals("unknown", true) || normalized == "—" || normalized == "-") return null
    Regex("(?i)^(1[0-2]|[1-9])\\s*([AB])$").matchEntire(normalized)?.let { return CamelotKey(it.groupValues[1].toInt(), if (it.groupValues[2].equals("A", true)) CamelotMode.MINOR else CamelotMode.MAJOR) }
    val match = Regex("(?i)^\\s*([A-G])([#b]?)(?:\\s*(major|minor|min|m))?\\s*$").matchEntire(normalized) ?: return null
    val root = pitchClass(match.groupValues[1].uppercase() + match.groupValues[2]) ?: return null
    val minor = match.groupValues[3].equals("m", true) || match.groupValues[3].equals("min", true) || match.groupValues[3].equals("minor", true)
    val roots = if (minor) MINOR_ROOTS else MAJOR_ROOTS
    return roots.indexOf(root).takeIf { it >= 0 }?.let { CamelotKey(it + 1, if (minor) CamelotMode.MINOR else CamelotMode.MAJOR) }
}
private fun pitchClass(root: String): Int? = when (root) { "C" -> 0; "C#", "Db" -> 1; "D" -> 2; "D#", "Eb" -> 3; "E", "Fb" -> 4; "F" -> 5; "F#", "Gb" -> 6; "G" -> 7; "G#", "Ab" -> 8; "A" -> 9; "A#", "Bb" -> 10; "B", "Cb" -> 11; else -> null }
private val MINOR_ROOTS = intArrayOf(8, 3, 10, 5, 0, 7, 2, 9, 4, 11, 6, 1)
private val MAJOR_ROOTS = intArrayOf(11, 6, 1, 8, 3, 10, 5, 0, 7, 2, 9, 4)
private fun normalizedTempoDistance(first: Int, second: Int): Float {
    val left = intArrayOf(first, first / 2, first * 2).filter { it > 0 }
    val right = intArrayOf(second, second / 2, second * 2).filter { it > 0 }
    return left.minOf { a -> right.minOf { b -> abs(a - b).toFloat() / maxOf(a, b).toFloat() } }.coerceIn(0f, 1f)
}
