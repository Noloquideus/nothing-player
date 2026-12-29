package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import kotlinx.serialization.Serializable

internal val desktopSorts = listOf("Title", "Artist", "Album", "Recently added", "Most played")

@Serializable data class DesktopScrollBookmark(val id: String, val index: Int, val offset: Int) {
    fun resolve(keys: List<String>): DesktopScrollBookmark? {
        if (keys.isEmpty()) return null
        val indexOfId = keys.indexOf(id)
        return if (indexOfId >= 0) copy(index = indexOfId, offset = offset.coerceAtLeast(0))
        else index.coerceIn(keys.indices).let { copy(id = keys[it], index = it, offset = 0) }
    }
}

internal data class DesktopBrowseScope(val mode: String, val filter: String, val sort: String, val searching: Boolean) {
    val persistedKey: String? get() = sort.takeIf { mode == "Tracks" && filter.isBlank() && !searching && it in desktopSorts }
}

/** Survives navigation. The normal track-list bookmarks also survive a process restart. */
internal class DesktopBrowseSession(initial: DesktopPrefs, private val savePrefs: ((DesktopPrefs) -> DesktopPrefs) -> Unit) {
    val query = mutableStateOf("")
    val queueQuery = mutableStateOf("")
    val sort = mutableStateOf(initial.librarySort.takeIf { it in desktopSorts } ?: "Title")
    val mode = mutableStateOf("Tracks")
    val filter = mutableStateOf("")
    private val saved = initial.libraryScrollPositions.toMutableMap()
    private val positions = LinkedHashMap<DesktopBrowseScope, DesktopScrollBookmark>(16, .75f, true)

    fun selectSort(next: String) {
        if (next !in desktopSorts || next == sort.value) return
        sort.value = next
        savePrefs { it.copy(librarySort = next) }
    }

    fun save(scope: DesktopBrowseScope, anchor: DesktopScrollBookmark) {
        if (positions.put(scope, anchor) == anchor) return
        if (positions.size > 40) positions.remove(positions.keys.first())
        scope.persistedKey?.let { key ->
            if (saved.put(key, anchor) != anchor) savePrefs { it.copy(libraryScrollPositions = it.libraryScrollPositions + (key to anchor)) }
        }
    }

    fun restore(scope: DesktopBrowseScope, keys: List<String>): DesktopScrollBookmark? =
        (positions[scope] ?: scope.persistedKey?.let(saved::get))?.resolve(keys)
}

private fun LazyListState.bookmark(): DesktopScrollBookmark? {
    val index = firstVisibleItemIndex
    val id = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.key as? String ?: return null
    return DesktopScrollBookmark(id, index, firstVisibleItemScrollOffset)
}

@Composable
internal fun rememberDesktopBrowseState(session: DesktopBrowseSession, scope: DesktopBrowseScope, keys: List<String>): LazyListState {
    val state = remember(scope) {
        val anchor = session.restore(scope, keys)
        LazyListState(anchor?.index ?: 0, anchor?.offset ?: 0)
    }
    LaunchedEffect(scope, state) {
        snapshotFlow { if (state.isScrollInProgress) null else state.bookmark() }.collect { anchor ->
            if (anchor != null) session.save(scope, anchor)
        }
    }
    DisposableEffect(scope, state) { onDispose { state.bookmark()?.let { session.save(scope, it) } } }
    return state
}
