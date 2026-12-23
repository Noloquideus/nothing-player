package dev.noloquideus.nothingplayer.dna

object AudioSimilarityEngine {
    fun compare(first: AudioDnaEntity, second: AudioDnaEntity, weights: SimilarityWeights = SimilarityWeights()): SimilarityResult =
        PcmAudioSimilarityEngine.compare(first.toFeatures(), second.toFeatures(), weights)
}

fun compareAudioDna(first: AudioDnaEntity, second: AudioDnaEntity): DnaComparison =
    compareAudioDna(first.toFeatures(), second.toFeatures())
