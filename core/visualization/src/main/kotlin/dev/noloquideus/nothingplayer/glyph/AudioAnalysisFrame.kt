package dev.noloquideus.nothingplayer.glyph

sealed interface AudioAnalysisStatus {
    data object Idle : AudioAnalysisStatus
    data object Active : AudioAnalysisStatus
    data object PermissionRequired : AudioAnalysisStatus
    data class Error(val message: String) : AudioAnalysisStatus
}

/** Shared real-time data for all screen and Glyph visualizations. */
data class AudioAnalysisFrame(
    val spectrum: List<Float> = emptyList(),
    val waveform: List<Float> = emptyList(),
    val bass: Float = 0f,
    val mid: Float = 0f,
    val treble: Float = 0f,
    val rms: Float = 0f,
    val peak: Float = 0f,
    val beatDetected: Boolean = false,
    val bpm: Float? = null,
    val beatPhase: Float? = null,
    val positionMs: Long = 0L,
    val timestampNs: Long = 0L,
    val coverBands: LiveCoverBands = LiveCoverBands(),
)
