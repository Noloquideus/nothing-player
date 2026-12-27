package dev.noloquideus.nothingplayer.desktop

internal data class DesktopSection(val title: String, val pages: List<String>)

/** All routes remain reachable. Grouping and visibility only change navigation, never playback. */
internal val desktopSections = listOf(
    DesktopSection("Listen", listOf("Library", "Now playing", "Queue", "Add music", "Queue builder")),
    DesktopSection("Discover", listOf("Online", "Recognize", "Smart search", "Music network", "Connect", "Listening Wrapped")),
    DesktopSection("Sound", listOf("Studio", "Mixer", "Audio Lab", "DSP Performance", "Pure Audio", "Audio DNA", "Acoustic Lab")),
    DesktopSection("Visual", listOf("Glyph Studio", "Lyrics Studio", "Motion Lab", "Theme Studio")),
    DesktopSection("Manage", listOf("Library Doctor", "Settings")),
)

internal fun sectionFor(page: String): DesktopSection? = desktopSections.firstOrNull { page in it.pages }

internal fun DesktopSection.visiblePages(design: DesktopDesign, active: String): List<String> =
    pages.filter { design.tiles[it]?.visible != false || it == active || it in setOf("Library", "Settings", "Theme Studio") }
        .sortedBy { design.tiles[it]?.order ?: pages.indexOf(it) }

internal data class DesktopNavigationHistory(
    val page: String = "Library",
    val back: List<String> = emptyList(),
    val forward: List<String> = emptyList(),
) {
    fun open(target: String): DesktopNavigationHistory =
        if (target !in desktopPages || target == page) this
        else DesktopNavigationHistory(target, (back + page).takeLast(50))

    fun previous(): DesktopNavigationHistory = back.lastOrNull()?.let { target ->
        DesktopNavigationHistory(target, back.dropLast(1), (listOf(page) + forward).take(50))
    } ?: this

    fun next(): DesktopNavigationHistory = forward.firstOrNull()?.let { target ->
        DesktopNavigationHistory(target, (back + page).takeLast(50), forward.drop(1))
    } ?: this
}
