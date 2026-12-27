package dev.noloquideus.nothingplayer.ui.theme

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
enum class DesignFont(val label: String) { NOTHING("Nothing dots"), MONO("Monospace"), SANS("Sans serif"), SERIF("Serif") }

@Serializable
enum class DesignHeader(val title: String) {
    LIBRARY("Library"), HUB("Discover"), IDENTIFY("Recognize"), STUDIO("Studio"), SETTINGS("Settings"), PLAYER("Now playing")
}

@Serializable
enum class DesignTile(val title: String, val group: String) {
    LIB_ARTISTS("Artists", "Library"), LIB_PLAYLISTS("Playlists", "Library"), LIB_NETWORK("Network", "Discover"), LIB_RADIO("Radio", "Discover"),
    HUB_QUEUE("Queue builder", "Player"), HUB_STATS("Listening stats", "Library"), HUB_BACKUP("Backup & recovery", "Settings"), HUB_ONLINE("Online listening", "Discover"),
    HUB_DOCTOR("Library doctor", "Settings"), HUB_SEARCH("Smart search", "Discover"), HUB_ACOUSTIC("Acoustic lab", "Studio"),
    STUDIO_GLYPH("Glyph", "Studio"), STUDIO_EQ("Equalizer", "Studio"), STUDIO_DSP("DSP Performance", "Studio"),
    STUDIO_AUDIO_LAB("Audio Lab", "Studio"), STUDIO_MIXER("Mixer", "Studio"), STUDIO_SPEED("Speed / Pitch", "Studio"),
    SET_APPEARANCE("Appearance", "Settings"), SET_LANGUAGE("Language", "Settings"), SET_INTEGRATIONS("Integrations", "Settings"),
    SET_PLAYBACK("Playback", "Settings"), SET_STORAGE("Storage", "Settings"), SET_DIAGNOSTICS("Diagnostics", "Settings"),
    SET_PRIVACY("Privacy", "Settings"), SET_ABOUT("About", "Settings"), SET_EXPERIMENTAL("Experimental", "Settings"),
    ABOUT_PROJECT("Project", "About"), ABOUT_UPDATE("Updates", "About"), ABOUT_CHANGELOG("Changelog", "About"), ABOUT_GITHUB("GitHub", "About"), ABOUT_ROADMAP("Roadmap", "About"), ABOUT_BUILD("Build information", "About"),
    EXP_ONLINE("Online listening", "Experimental"), EXP_TRANSFER("Library transfer", "Experimental"), EXP_DESIGN("Personal design", "Experimental"), EXP_IMPORT("Advanced import", "Experimental"), EXP_SYNC("Library sync", "Experimental"), EXP_PRELOAD("Stream preloader", "Experimental"), EXP_RESOLVE("Source resolver", "Experimental"),
    STUDIO_COVER("Live Cover", "Studio"), STUDIO_PROGRESS("Player progress", "Studio"), STUDIO_RECOGNIZE("Recognition button", "Studio"),
    STUDIO_DISCOVERY("Discovery mix", "Discover"),
    STUDIO_SMART_GAIN("Smart Gain", "Studio"), STUDIO_DSP_BATTLE("DSP Battle", "Studio"),
    STUDIO_SIGNAL_PATH("Signal Path", "Studio"), STUDIO_PURE_AUDIO("Pure Audio", "Studio"),
    LIB_DOCTOR("Library doctor", "Library"), HUB_CONNECT("Connect", "Discover");
    val canHide: Boolean get() = this != SET_APPEARANCE && this != SET_DIAGNOSTICS
    val isRetired: Boolean get() = this in setOf(SET_PRIVACY, HUB_QUEUE, HUB_BACKUP, HUB_DOCTOR)
    companion object { val activeEntries get() = entries.filterNot { it.isRetired } }
}

@Serializable
data class TileDesign(
    val title: String? = null,
    val surfaceArgb: Long? = null,
    val accentArgb: Long? = null,
    val radius: Float? = null,
    val alpha: Float? = null,
    val visible: Boolean = true,
    val order: Int? = null,
) {
    fun normalized(id: DesignTile): TileDesign = copy(
        title = title.cleanLabel(), surfaceArgb = surfaceArgb?.opaque(), accentArgb = accentArgb?.opaque(),
        radius = radius?.safe(0f, 48f, 18f), alpha = alpha?.safe(.15f, 1f, 1f),
        visible = visible || !id.canHide, order = order?.coerceIn(0, 100),
    )
}

data class ResolvedTile(val title: String, val surface: Color, val accent: Color, val alpha: Float, val radius: Float, val padding: Float, val customized: Boolean)

@Serializable
data class DesignTheme(
    val accentArgb: Long = 0xFFE51D2AL,
    val backgroundArgb: Long = 0xFF090909L,
    val surfaceArgb: Long = 0xFF191919L,
    val elevatedArgb: Long = 0xFF252525L,
    val textArgb: Long = 0xFFF5F5F5L,
    val mutedArgb: Long = 0xFFA3A3A3L,
    val borderArgb: Long = 0xFF5A5A5AL,
    val tileRadius: Float = 18f,
    val tileAlpha: Float = 1f,
    val dockAlpha: Float = .82f,
    val dockRadius: Float = 18f,
    val spacing: Float = 12f,
    val tilePadding: Float = 14f,
    val headingScale: Float = 1f,
    val bodyScale: Float = 1f,
    val columns: Int = 2,
    val headingFont: DesignFont = DesignFont.NOTHING,
    val headerTitles: Map<DesignHeader, String> = emptyMap(),
    val tiles: Map<DesignTile, TileDesign> = emptyMap(),
) {
    val accent: Color get() = Color(accentArgb.toInt())
    val background: Color get() = Color(backgroundArgb.toInt())
    val surface: Color get() = Color(surfaceArgb.toInt())
    val elevated: Color get() = Color(elevatedArgb.toInt())
    val text: Color get() = Color(textArgb.toInt())
    val muted: Color get() = Color(mutedArgb.toInt())
    val border: Color get() = Color(borderArgb.toInt())
    val accentText: Color get() = readableOn(accent)
    val isLight: Boolean get() = background.luminance() > .5f
    val originalPalette: Boolean get() = accentArgb == 0xFFE51D2AL && backgroundArgb == 0xFF090909L && surfaceArgb == 0xFF191919L && textArgb == 0xFFF5F5F5L

    fun tile(id: DesignTile): TileDesign = tiles[id] ?: TileDesign()
    fun withTile(id: DesignTile, override: TileDesign): DesignTheme {
        val clean = override.normalized(id)
        return copy(tiles = if (clean == TileDesign()) tiles - id else tiles + (id to clean))
    }
    fun orderedTiles(ids: List<DesignTile>, includeHidden: Boolean = false): List<DesignTile> =
        ids.withIndex().filter { !it.value.isRetired && (includeHidden || tile(it.value).visible || !it.value.canHide) }
            .sortedWith(compareBy<IndexedValue<DesignTile>> { tile(it.value).order ?: it.index }.thenBy { it.index })
            .map { it.value }

    fun moveTile(id: DesignTile, delta: Int): DesignTheme {
        val group = orderedTiles(DesignTile.activeEntries.filter { it.group == id.group }, includeHidden = true).toMutableList()
        val from = group.indexOf(id)
        if (from < 0) return this
        val to = (from + delta).coerceIn(0, group.lastIndex)
        if (from == to) return this
        group.add(to, group.removeAt(from))
        return copy(tiles = tiles + group.mapIndexed { index, tileId -> tileId to tile(tileId).copy(order = index) }.toMap())
    }
    fun headerTitle(id: DesignHeader, fallback: String): String = headerTitles[id]?.cleanLabel() ?: fallback
    fun resolveTile(id: DesignTile, defaultTitle: String, defaultRadius: Float = tileRadius, defaultSurface: Color = surface): ResolvedTile {
        val value = tile(id)
        return ResolvedTile(value.title ?: defaultTitle, value.surfaceArgb?.let { Color(it.toInt()) } ?: defaultSurface,
            value.accentArgb?.let { Color(it.toInt()) } ?: accent, value.alpha ?: tileAlpha,
            value.radius ?: if (tileRadius == 18f) defaultRadius else tileRadius, tilePadding,
            !originalPalette || value.title != null || value.surfaceArgb != null || value.accentArgb != null || value.alpha != null)
    }
    fun normalized(): DesignTheme = copy(
        accentArgb = accentArgb.opaque(), backgroundArgb = backgroundArgb.opaque(), surfaceArgb = surfaceArgb.opaque(),
        elevatedArgb = elevatedArgb.opaque(), textArgb = textArgb.opaque(), mutedArgb = mutedArgb.opaque(), borderArgb = borderArgb.opaque(),
        tileRadius = tileRadius.safe(0f, 48f, 18f), tileAlpha = tileAlpha.safe(.15f, 1f, 1f), dockAlpha = dockAlpha.safe(.15f, 1f, .82f),
        dockRadius = dockRadius.safe(0f, 48f, 18f), spacing = spacing.safe(4f, 24f, 12f), tilePadding = tilePadding.safe(6f, 24f, 14f),
        headingScale = headingScale.safe(.75f, 1.5f, 1f), bodyScale = bodyScale.safe(.85f, 1.3f, 1f), columns = columns.coerceIn(1, 3),
        headerTitles = headerTitles.mapNotNull { (key, value) -> value.cleanLabel()?.let { key to it } }.toMap(),
        tiles = tiles.mapNotNull { (key, value) -> value.normalized(key).takeUnless { it == TileDesign() }?.let { key to it } }.toMap(),
    )
}

fun readableOn(color: Color): Color = if (color.luminance() > .179f) Color(0xFF090909) else Color(0xFFF5F5F5)
private fun Long.opaque(): Long = (this and 0xFFFFFFL) or 0xFF000000L
private fun Float.safe(min: Float, max: Float, fallback: Float): Float = if (isFinite()) coerceIn(min, max) else fallback
private fun String?.cleanLabel(): String? = this?.trim()?.take(64)?.takeIf { it.isNotBlank() }

@Serializable
data class DesignPreset(val id: String, val name: String, val theme: DesignTheme, val builtIn: Boolean = false)

val BuiltinDesignPresets = listOf(
    DesignPreset("nothing", "Nothing Original", DesignTheme(), true),
    DesignPreset("amoled", "AMOLED", DesignTheme(backgroundArgb = 0xFF000000L, surfaceArgb = 0xFF111111L, elevatedArgb = 0xFF202020L, accentArgb = 0xFFFCFCFCL), true),
    DesignPreset("midnight", "Midnight", DesignTheme(accentArgb = 0xFF85A9FFL, backgroundArgb = 0xFF101725L, surfaceArgb = 0xFF182236L, elevatedArgb = 0xFF25334BL, textArgb = 0xFFEAF0FFL, mutedArgb = 0xFFA1B3CFL, borderArgb = 0xFF536886L, dockAlpha = .9f), true),
    DesignPreset("forest", "Forest", DesignTheme(accentArgb = 0xFF9BCA93L, backgroundArgb = 0xFF111C17L, surfaceArgb = 0xFF1E2A23L, elevatedArgb = 0xFF2C3B30L, textArgb = 0xFFE7F2DFL, mutedArgb = 0xFFA9B8A7L, borderArgb = 0xFF536B57L, tileRadius = 24f), true),
    DesignPreset("sand", "Sand", DesignTheme(accentArgb = 0xFFE7B577L, backgroundArgb = 0xFF211B17L, surfaceArgb = 0xFF332821L, elevatedArgb = 0xFF48372BL, textArgb = 0xFFF5E7D7L, mutedArgb = 0xFFBFAE9FL, borderArgb = 0xFF806856L, tileRadius = 26f, headingFont = DesignFont.SERIF), true),
    DesignPreset("paper", "Paper", DesignTheme(accentArgb = 0xFFAE2433L, backgroundArgb = 0xFFF7F5F1L, surfaceArgb = 0xFFEAE6DFL, elevatedArgb = 0xFFDCD7CFL, textArgb = 0xFF191919L, mutedArgb = 0xFF5F5C58L, borderArgb = 0xFF8A8176L, dockAlpha = .96f, headingFont = DesignFont.SANS), true),
)

data class DesignState(val active: DesignTheme = DesignTheme(), val presets: List<DesignPreset> = BuiltinDesignPresets, val selectedPresetId: String? = "nothing")

data class DesignActions(
    val apply: (DesignTheme) -> Unit = {}, val select: (String) -> Unit = {}, val save: (String) -> Unit = {},
    val overwrite: (String) -> Unit = {}, val rename: (String, String) -> Unit = { _, _ -> }, val delete: (String) -> Unit = {},
    val reset: () -> Unit = {}, val exportTheme: () -> String = { "" }, val importTheme: (String) -> Boolean = { false },
)

@Serializable
private data class SavedDesign(val active: DesignTheme = DesignTheme(), val custom: List<DesignPreset> = emptyList(), val selected: String? = "nothing")
@Serializable
internal data class SharedDesign(val version: Int = 1, val name: String, val theme: DesignTheme)

private val designJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }
internal fun encodeSharedDesign(name: String, theme: DesignTheme): String = designJson.encodeToString(SharedDesign(name = name.cleanLabel() ?: "Custom theme", theme = theme.normalized()))
internal fun decodeSharedDesign(raw: String): SharedDesign? = if (raw.length > 131_072) null else runCatching {
    designJson.decodeFromString<SharedDesign>(raw).takeIf { it.version == 1 }?.let { it.copy(name = it.name.cleanLabel() ?: "Imported theme", theme = it.theme.normalized()) }
}.getOrNull()

internal fun readState(context: Context): DesignState {
    val raw = context.getSharedPreferences("design_theme", Context.MODE_PRIVATE).getString("state", null) ?: return DesignState()
    return runCatching {
        val stored = designJson.decodeFromString<SavedDesign>(raw)
        val custom = stored.custom.take(50).filterNot { it.id in BuiltinDesignPresets.map(DesignPreset::id) }.distinctBy { it.id }
            .map { it.copy(name = it.name.cleanLabel() ?: "Custom theme", theme = it.theme.normalized(), builtIn = false) }
        val presets = BuiltinDesignPresets + custom
        val active = stored.active.normalized()
        DesignState(active, presets, stored.selected?.takeIf { id -> presets.any { it.id == id && it.theme == active } })
    }.getOrElse { DesignState() }
}

/** Legacy token accessors read Compose state too, including inside drawing lambdas. */
object DesignRuntime {
    var current by mutableStateOf(DesignTheme())
        internal set
}
val LocalDesignState = staticCompositionLocalOf { DesignState() }
val LocalDesignActions = staticCompositionLocalOf { DesignActions() }

@Composable
fun DesignProvider(content: @Composable () -> Unit) {
    val app = LocalContext.current.applicationContext
    var state by remember(app) { mutableStateOf(readState(app)) }
    val prefs = remember(app) { app.getSharedPreferences("design_theme", Context.MODE_PRIVATE) }
    SideEffect { if (DesignRuntime.current != state.active) DesignRuntime.current = state.active }
    fun persist(next: DesignState) {
        val previous = state.active
        state = next
        DesignRuntime.current = next.active
        prefs.edit().putString("state", designJson.encodeToString(SavedDesign(next.active, next.presets.filterNot { it.builtIn }, next.selectedPresetId))).apply()
        if (previous != next.active) dev.noloquideus.nothingplayer.widget.RecognitionWidgetProvider.refresh(app)
    }
    val actions = DesignActions(
        apply = { proposed -> val active = proposed.normalized(); persist(state.copy(active = active, selectedPresetId = state.presets.firstOrNull { it.theme == active }?.id)) },
        select = { id -> state.presets.firstOrNull { it.id == id }?.let { persist(state.copy(active = it.theme, selectedPresetId = id)) } },
        save = { name -> if (state.presets.count { !it.builtIn } < 50) { val entry = DesignPreset(UUID.randomUUID().toString(), name.cleanLabel() ?: "Custom theme", state.active); persist(state.copy(presets = state.presets + entry, selectedPresetId = entry.id)) } },
        overwrite = { id -> if (state.presets.any { it.id == id && !it.builtIn }) persist(state.copy(presets = state.presets.map { if (it.id == id) it.copy(theme = state.active) else it }, selectedPresetId = id)) },
        rename = { id, name -> if (state.presets.any { it.id == id && !it.builtIn }) persist(state.copy(presets = state.presets.map { if (it.id == id) it.copy(name = name.cleanLabel() ?: it.name) else it })) },
        delete = { id -> if (state.presets.any { it.id == id && !it.builtIn }) persist(state.copy(presets = state.presets.filterNot { it.id == id }, selectedPresetId = state.selectedPresetId?.takeUnless { it == id })) },
        reset = { persist(state.copy(active = DesignTheme(), selectedPresetId = "nothing")) },
        exportTheme = { encodeSharedDesign(state.presets.firstOrNull { it.id == state.selectedPresetId }?.name ?: "Custom theme", state.active) },
        importTheme = { raw -> val imported = decodeSharedDesign(raw); if (imported == null || state.presets.count { !it.builtIn } >= 50) false else { val entry = DesignPreset(UUID.randomUUID().toString(), imported.name, imported.theme); persist(state.copy(active = entry.theme, presets = state.presets + entry, selectedPresetId = entry.id)); true } },
    )
    CompositionLocalProvider(LocalDesignState provides state, LocalDesignActions provides actions, content = content)
}
