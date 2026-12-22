package dev.noloquideus.nothingplayer.ui.recognition

import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.noloquideus.nothingplayer.glyph.GlyphCoordinator
import dev.noloquideus.nothingplayer.glyph.RecognitionGlyphState
import dev.noloquideus.nothingplayer.recognition.AudioSample
import dev.noloquideus.nothingplayer.recognition.RecognitionMatch
import dev.noloquideus.nothingplayer.recognition.RecognitionRepository
import dev.noloquideus.nothingplayer.recognition.RecognitionSource
import dev.noloquideus.nothingplayer.recognition.RecognitionProcessingStage
import dev.noloquideus.nothingplayer.recognition.SignalQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

enum class RecognitionStage { IDLE, LISTENING, MATCHING }

data class RecognitionUiState(
    val sessionId: String? = null,
    val startedAtElapsedMs: Long = 0L,
    val selected: Set<RecognitionSource> = setOf(RecognitionSource.SHAZAM),
    val results: List<RecognitionMatch> = emptyList(),
    val errors: List<String> = emptyList(),
    val status: String = "",
    val busy: Boolean = false,
    val stage: RecognitionStage = RecognitionStage.IDLE,
    val progress: Float = 0f,
    val levels: List<Float> = List(13) { 0f },
)

/** One interactive recognition session, independent of Compose recomposition. */
class RecognitionViewModel(
    val repository: RecognitionRepository,
    private val glyphCoordinator: GlyphCoordinator,
) : ViewModel() {
    private val _state = MutableStateFlow(RecognitionUiState(selected = repository.selectedSources()))
    val state = _state.asStateFlow()
    private var sessionJob: Job? = null

    fun refreshSelection() {
        if (!_state.value.busy) _state.update { it.copy(selected = repository.selectedSources()) }
    }

    fun select(source: RecognitionSource) {
        _state.update { current ->
            if (current.busy) current else current.copy(
                selected = (if (source in current.selected && current.selected.size > 1) current.selected - source
                    else current.selected + source).also(repository::setSelectedSources),
            )
        }
    }

    fun showMessage(message: String) { _state.update { it.copy(status = message) } }

    fun start(file: Uri?) {
        if (_state.value.busy) return
        val id = UUID.randomUUID().toString()
        val selected = _state.value.selected.toList()
        _state.value = _state.value.copy(
            sessionId = id, startedAtElapsedMs = SystemClock.elapsedRealtime(),
            results = emptyList(), errors = emptyList(), busy = true,
            stage = if (file == null) RecognitionStage.LISTENING else RecognitionStage.MATCHING,
            status = if (file == null) "Listening for 12 seconds…" else "Reading audio…",
            progress = 0f, levels = List(13) { 0f },
        )
        glyphCoordinator.setRecognitionState(RecognitionGlyphState.Preparing)
        sessionJob = viewModelScope.launch {
            var sample: AudioSample? = null
            try {
                withTimeout(45_000L) {
                    sample = if (file == null) repository.recordMicrophone { progress, level ->
                        if (_state.value.sessionId == id) {
                            _state.update { it.copy(progress = progress, levels = it.levels.drop(1) + level) }
                            glyphCoordinator.setRecognitionState(RecognitionGlyphState.Listening(progress, level, _state.value.levels.takeLast(7)))
                        }
                    } else repository.fromFile(file)
                    if (_state.value.sessionId != id) return@withTimeout
                    when (if (file == null) requireNotNull(sample).quality else SignalQuality.GOOD) {
                        SignalQuality.NO_SIGNAL -> error(trNow("No usable audio signal. Move closer or select an audio file."))
                        SignalQuality.TOO_SHORT -> error(trNow("At least 3 seconds of audio are required."))
                        SignalQuality.LOW_LEVEL -> error(trNow("Audio is too quiet. Move closer or select an audio file."))
                        else -> Unit
                    }
                    _state.update { it.copy(stage = RecognitionStage.MATCHING, status = trNow("Checking selected providers…")) }
                    glyphCoordinator.setRecognitionState(RecognitionGlyphState.Preparing)
                    val found = repository.recognize(requireNotNull(sample), selected) { processing ->
                        if (_state.value.sessionId == id) {
                            val (message, glyph) = when (processing) {
                                RecognitionProcessingStage.FINGERPRINTING -> trNow("Analyzing audio fingerprint…") to RecognitionGlyphState.Fingerprinting
                                RecognitionProcessingStage.MATCHING -> trNow("Searching selected provider…") to RecognitionGlyphState.Matching
                                RecognitionProcessingStage.AGGREGATING -> trNow("Comparing matches…") to RecognitionGlyphState.Aggregating
                            }
                            _state.update { it.copy(status = message) }
                            glyphCoordinator.setRecognitionState(glyph)
                        }
                    }
                    val matches = found.first.mapIndexed { index, match ->
                        if (index == 0 && match.recordingId != null) repository.enrich(match) else match
                    }
                    if (_state.value.sessionId == id) {
                        _state.update { it.copy(
                            results = matches, errors = found.second,
                            status = when {
                                matches.isNotEmpty() -> "${matches.size} match(es) found"
                                found.second.size == selected.size -> "Selected sources are unavailable"
                                else -> trNow("No match found by available sources")
                            },
                        ) }
                        val distinctSongs = matches.map { "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}" }.distinct()
                        glyphCoordinator.setRecognitionState(when {
                            distinctSongs.size > 1 -> RecognitionGlyphState.Ambiguous
                            matches.isNotEmpty() -> RecognitionGlyphState.Found
                            found.second.size == selected.size -> RecognitionGlyphState.Failed
                            else -> RecognitionGlyphState.NoMatch
                        })
                        delay(900L)
                    }
                }
            } catch (_: TimeoutCancellationException) {
                if (_state.value.sessionId == id) {
                    showMessage(trNow("Recognition timed out"))
                    glyphCoordinator.setRecognitionState(RecognitionGlyphState.Failed)
                    delay(800L)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (_state.value.sessionId == id) {
                    showMessage(error.message ?: trNow("Recognition failed"))
                    glyphCoordinator.setRecognitionState(RecognitionGlyphState.Failed)
                    delay(800L)
                }
            } finally {
                sample?.file?.delete()
                if (_state.value.sessionId == id) {
                    _state.update { it.copy(busy = false, stage = RecognitionStage.IDLE) }
                    glyphCoordinator.setRecognitionState(null)
                    sessionJob = null
                }
            }
        }
    }

    fun cancel() {
        val wasBusy = _state.value.busy
        repository.cancelCurrentRequest()
        sessionJob?.cancel()
        _state.update { it.copy(sessionId = null, busy = false, stage = RecognitionStage.IDLE, status = "") }
        if (wasBusy) glyphCoordinator.cancelRecognition() else glyphCoordinator.setRecognitionState(null)
    }

    override fun onCleared() {
        cancel()
        super.onCleared()
    }
}
