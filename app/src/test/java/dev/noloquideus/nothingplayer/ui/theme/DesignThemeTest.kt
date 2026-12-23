package dev.noloquideus.nothingplayer.ui.theme

import org.junit.Assert.*
import org.junit.Test

class DesignThemeTest {
    @Test fun originalPresetRemainsDefaultAndBuiltInsAreDistinct() {
        assertEquals(DesignTheme(), BuiltinDesignPresets.first().theme)
        assertEquals(BuiltinDesignPresets.size, BuiltinDesignPresets.map { it.id }.toSet().size)
        assertTrue(BuiltinDesignPresets.all { it.builtIn })
        assertTrue(DesignTheme().originalPalette)
    }

    @Test fun tileEditAndMoveDoNotAffectOtherGroups() {
        val ids = listOf(DesignTile.LIB_ARTISTS, DesignTile.LIB_PLAYLISTS, DesignTile.LIB_NETWORK, DesignTile.LIB_RADIO)
        val edited = DesignTheme().withTile(DesignTile.LIB_ARTISTS, TileDesign(title = "My artists", alpha = .5f)).moveTile(DesignTile.LIB_ARTISTS, 1)
        assertEquals(DesignTile.LIB_PLAYLISTS, edited.orderedTiles(ids).first())
        assertEquals("My artists", edited.resolveTile(DesignTile.LIB_ARTISTS, "Artists").title)
        assertEquals(.5f, edited.resolveTile(DesignTile.LIB_ARTISTS, "Artists").alpha, .001f)
        assertEquals(TileDesign(), edited.tile(DesignTile.HUB_QUEUE))
    }

    @Test fun appearanceCannotBeHiddenEvenByImportedTheme() {
        val unsafe = DesignTheme(tiles = mapOf(DesignTile.SET_APPEARANCE to TileDesign(visible = false), DesignTile.SET_ABOUT to TileDesign(visible = false)))
        val valid = unsafe.normalized()
        assertTrue(valid.tile(DesignTile.SET_APPEARANCE).visible)
        assertEquals(listOf(DesignTile.SET_APPEARANCE), valid.orderedTiles(listOf(DesignTile.SET_APPEARANCE, DesignTile.SET_ABOUT)))
    }

    @Test fun sharedJsonRoundTripAndInvalidVersions() {
        val custom = DesignTheme(accentArgb = 0xFF336699, columns = 3, headingFont = DesignFont.SERIF,
            headerTitles = mapOf(DesignHeader.HUB to "My Hub"), tiles = mapOf(DesignTile.STUDIO_EQ to TileDesign(title = "EQ", radius = 30f)))
        val json = encodeSharedDesign("Ocean", custom)
        val decoded = decodeSharedDesign(json)
        assertEquals("Ocean", decoded?.name)
        assertEquals(custom, decoded?.theme)
        assertNull(decodeSharedDesign(json.replace("\"version\":1", "\"version\":2")))
        assertNull(decodeSharedDesign("invalid json"))
        assertNull(decodeSharedDesign("x".repeat(131073)))
    }

    @Test fun invalidSizesAndOpacityNeverBreakRecovery() {
        val normalized = DesignTheme(tileRadius = -100f, dockAlpha = 0f, columns = 999, bodyScale = Float.NaN,
            headingScale = 100f, accentArgb = 0x00123456L, tiles = mapOf(DesignTile.HUB_SEARCH to TileDesign(alpha = -1f, radius = 999f))).normalized()
        assertEquals(0f, normalized.tileRadius, .001f)
        assertEquals(.15f, normalized.dockAlpha, .001f)
        assertEquals(3, normalized.columns)
        assertEquals(1f, normalized.bodyScale, .001f)
        assertEquals(1.5f, normalized.headingScale, .001f)
        assertEquals(0xFF123456L, normalized.accentArgb)
        assertEquals(.15f, normalized.tile(DesignTile.HUB_SEARCH).alpha!!, .001f)
        assertEquals(48f, normalized.tile(DesignTile.HUB_SEARCH).radius!!, .001f)
    }
    @Test fun movedNavigationTilesKeepPresetIdentity() {
        val theme = DesignTheme(tiles = mapOf(DesignTile.HUB_STATS to TileDesign(title = "My stats"), DesignTile.LIB_RADIO to TileDesign(alpha = .4f), DesignTile.HUB_QUEUE to TileDesign(title = "Old queue")))
        val decoded = decodeSharedDesign(encodeSharedDesign("Legacy", theme))!!.theme
        assertEquals("Library", DesignTile.HUB_STATS.group)
        assertEquals("Discover", DesignTile.LIB_RADIO.group)
        assertEquals("Studio", DesignTile.HUB_ACOUSTIC.group)
        assertEquals("My stats", decoded.tile(DesignTile.HUB_STATS).title)
        assertEquals(.4f, decoded.tile(DesignTile.LIB_RADIO).alpha!!, .001f)
        assertFalse(DesignTile.HUB_QUEUE in DesignTile.activeEntries)
        assertEquals("Old queue", decoded.tile(DesignTile.HUB_QUEUE).title)
    }

    @Test fun libraryDoctorHasOwnCustomizableTileAndIgnoresRetiredSettingsTile() {
        val theme = DesignTheme(tiles = mapOf(DesignTile.HUB_DOCTOR to TileDesign(visible = false)))
        val ids = listOf(DesignTile.HUB_STATS, DesignTile.LIB_DOCTOR, DesignTile.HUB_DOCTOR)
        assertEquals("Library", DesignTile.LIB_DOCTOR.group)
        assertEquals(listOf(DesignTile.HUB_STATS, DesignTile.LIB_DOCTOR), theme.orderedTiles(ids))
        val hidden = theme.withTile(DesignTile.LIB_DOCTOR, TileDesign(visible = false))
        assertEquals(listOf(DesignTile.HUB_STATS), hidden.orderedTiles(ids))
        assertFalse(DesignTile.HUB_DOCTOR in DesignTile.activeEntries)
    }

    @Test fun retiredPrivacyTileDecodesButNeverAppearsInLayout() {
        val old = DesignTheme(tiles = mapOf(DesignTile.SET_PRIVACY to TileDesign(title = "Old Privacy")))
        assertNotNull(decodeSharedDesign(encodeSharedDesign("Old theme", old)))
        assertFalse(DesignTile.SET_PRIVACY in DesignTile.activeEntries)
        assertEquals(listOf(DesignTile.SET_DIAGNOSTICS), old.orderedTiles(listOf(DesignTile.SET_PRIVACY, DesignTile.SET_DIAGNOSTICS), includeHidden = true))
        assertEquals(old, old.moveTile(DesignTile.SET_PRIVACY, 1))
        assertTrue(DesignTheme().withTile(DesignTile.SET_DIAGNOSTICS, TileDesign(visible = false)).tile(DesignTile.SET_DIAGNOSTICS).visible)
    }
    @Test fun audioToolsAreVisibleInLegacyThemesAndCanBeCustomized() {
        val ids = listOf(DesignTile.STUDIO_SMART_GAIN, DesignTile.STUDIO_DSP_BATTLE,
            DesignTile.STUDIO_SIGNAL_PATH, DesignTile.STUDIO_PURE_AUDIO)
        val old = DesignTheme(tiles = mapOf(DesignTile.STUDIO_EQ to TileDesign(title = "EQ legacy")))
        val decoded = decodeSharedDesign(encodeSharedDesign("Old theme", old))!!.theme
        assertEquals(ids, decoded.orderedTiles(ids))
        assertTrue(ids.all { it.group == "Studio" && it in DesignTile.activeEntries })
        val customized = decoded.withTile(DesignTile.STUDIO_SMART_GAIN, TileDesign(title = "Gain", visible = false))
        val roundtrip = decodeSharedDesign(encodeSharedDesign("Tools", customized))!!.theme
        assertEquals(ids.drop(1), roundtrip.orderedTiles(ids))
        assertEquals("EQ legacy", roundtrip.tile(DesignTile.STUDIO_EQ).title)
    }
}
