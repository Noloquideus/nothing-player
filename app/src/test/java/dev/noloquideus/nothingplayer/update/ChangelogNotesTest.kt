package dev.noloquideus.nothingplayer.update

import org.junit.Assert.assertEquals
import org.junit.Test


class ChangelogNotesTest {
    @Test
    fun splitsReleasesAndKeepsSections() {
        val parsed = parseChangelog(
            """
            # Changelog

            ## [Unreleased]

            ### Changed

            - First note

            ## [0.10.40] - 2026-12-21

            ### Fixed

            - Second note
            - Third note
            """.trimIndent(),
        )
        assertEquals(listOf("Unreleased", "0.10.40"), parsed.map { it.version })
        assertEquals(null, parsed[0].date)
        assertEquals("2026-12-21", parsed[1].date)
        assertEquals(listOf("First note"), parsed[0].notes.single().second)
        assertEquals("Fixed", parsed[1].notes.single().first)
        assertEquals(listOf("Second note", "Third note"), parsed[1].notes.single().second)
    }
}
