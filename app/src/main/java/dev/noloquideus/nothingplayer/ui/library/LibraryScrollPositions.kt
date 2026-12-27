package dev.noloquideus.nothingplayer.ui.library

/** Search and each sort mode have independent browsing positions. */
internal data class LibraryScrollScope(val searching: Boolean, val sortMode: String, val artistId: Long?)

internal data class LibraryScrollAnchor(val key: String, val index: Int, val offset: Int)

/** Kept by the application-scoped LibraryViewModel, not by a transient destination. */
internal class LibraryScrollPositions(
    private val readSaved: (LibraryScrollScope) -> LibraryScrollAnchor? = { null },
    private val writeSaved: (LibraryScrollScope, LibraryScrollAnchor) -> Unit = { _, _ -> },
) {
    private val positions = LinkedHashMap<LibraryScrollScope, LibraryScrollAnchor>(16, 0.75f, true)

    fun save(scope: LibraryScrollScope, anchor: LibraryScrollAnchor) {
        if (positions.put(scope, anchor) == anchor) return
        if (positions.size > 24) positions.remove(positions.keys.first())
        // Artist drill-downs stay in memory; the bounded set of library/search
        // sort modes can also survive Android process recreation.
        if (scope.artistId == null) writeSaved(scope, anchor)
    }

    fun restore(scope: LibraryScrollScope, keys: List<String>): LibraryScrollAnchor? {
        val saved = positions[scope] ?: (if (scope.artistId == null) readSaved(scope) else null) ?: return null
        if (keys.isEmpty()) return null
        val matchingIndex = keys.indexOf(saved.key)
        if (matchingIndex >= 0) return saved.copy(index = matchingIndex)
        val fallback = saved.index.coerceIn(keys.indices)
        return LibraryScrollAnchor(keys[fallback], fallback, 0)
    }
}
