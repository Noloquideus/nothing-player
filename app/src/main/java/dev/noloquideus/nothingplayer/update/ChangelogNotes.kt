package dev.noloquideus.nothingplayer.update


data class ChangelogRelease(
    val version: String,
    val date: String?,
    val notes: List<Pair<String, List<String>>>,
)


private val releaseHeading = Regex("""^## \[(.+?)](?:\s*-\s*(\d{4}-\d{2}-\d{2}))?\s*$""")


fun parseChangelog(text: String): List<ChangelogRelease> {
    val releases = mutableListOf<ChangelogRelease>()
    var version: String? = null
    var date: String? = null
    val notes = mutableListOf<Pair<String, MutableList<String>>>()
    fun finish() {
        val name = version ?: return
        releases += ChangelogRelease(name, date, notes.map { (heading, lines) -> heading to lines.toList() })
    }
    text.lineSequence().forEach { raw ->
        val line = raw.trim()
        val heading = releaseHeading.matchEntire(line)
        if (heading != null) {
            finish()
            version = heading.groupValues[1]
            date = heading.groupValues[2].ifBlank { null }
            notes.clear()
            return@forEach
        }
        if (version == null) return@forEach
        if (line.startsWith("### ")) {
            notes += line.removePrefix("### ").trim() to mutableListOf()
            return@forEach
        }
        if (!line.startsWith("- ")) return@forEach
        if (notes.isEmpty()) notes += "" to mutableListOf()
        notes.last().second += line.removePrefix("- ").trim()
    }
    finish()
    return releases
}
