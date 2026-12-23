package dev.noloquideus.nothingplayer.equalizer

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class DspRuntimeState { IDLE, ACTIVE, FALLBACK, UNAVAILABLE, ERROR }

data class DspRuntimeStatus(
    val state: DspRuntimeState,
    val message: String,
)

/** Runtime truth shared by playback and the EQ screen. */
object DspRuntimeStatusRegistry {
    private val _statuses = MutableStateFlow(
        AudioEngineType.entries.associateWith { engine ->
            DspRuntimeStatus(
                DspRuntimeState.IDLE,
                "Waiting for audio",
            )
        },
    )
    val statuses: StateFlow<Map<AudioEngineType, DspRuntimeStatus>> = _statuses.asStateFlow()
    // Offline comparison uses independent instances; never change playback's registry.
    private val offlineStatusListener = ThreadLocal<((DspRuntimeStatus) -> Unit)?>()

    internal fun isOfflineDiagnostic(): Boolean = offlineStatusListener.get() != null

    fun <T> offlineDiagnostics(listener: (DspRuntimeStatus) -> Unit, block: () -> T): T {
        val previous = offlineStatusListener.get()
        offlineStatusListener.set(listener)
        return try { block() } finally {
            if (previous == null) offlineStatusListener.remove() else offlineStatusListener.set(previous)
        }
    }

    private val owners = mutableMapOf<AudioEngineType, Any>()
    private val activeOwners = mutableMapOf<AudioEngineType, Any>()
    private val instanceStatuses = java.util.IdentityHashMap<Any, DspRuntimeStatus>()

    /** Read this instance's status rather than the most recently active global backend. */
    @Synchronized internal fun instanceStatus(owner: Any): DspRuntimeStatus? =
        instanceStatuses[(owner as? ExclusiveEngine)?.statusOwner ?: owner]

    @Synchronized fun activate(engine: AudioEngineType, owner: Any) {
        // The router wraps engines to coordinate lifetime, but the delegate
        // publishes runtime status. Use the same identity for both paths.
        val token = (owner as? ExclusiveEngine)?.statusOwner ?: owner
        activeOwners[engine] = token
        owners[engine] = token
        instanceStatuses[token]?.let { _statuses.value = _statuses.value + (engine to it) }
    }

    @Synchronized fun update(engine: AudioEngineType, state: DspRuntimeState, message: String, owner: Any? = null) {
        val status = DspRuntimeStatus(state, message)
        offlineStatusListener.get()?.let { listener -> listener(status); return }
        if (owner != null) {
            val active = activeOwners[engine]
            val current = owners[engine]
            if (state == DspRuntimeState.IDLE) {
                instanceStatuses.remove(owner)
                if (active != null && active !== owner) return
                if (active == null && current != null && current !== owner) return
                owners.remove(engine)
                if (active === owner) activeOwners.remove(engine)
                else if (_statuses.value[engine]?.state == DspRuntimeState.ERROR) return
            } else {
                // A candidate may configure before the previous instance retires.
                // Cache its status but only publish it when the router activates it.
                instanceStatuses[owner] = status
                if (active != null && active !== owner) return
                owners[engine] = owner
            }
        }
        _statuses.value = _statuses.value + (engine to status)
    }
}
