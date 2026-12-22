package dev.noloquideus.nothingplayer.remote

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportedLibraryAndroidTest {
    @Test fun appleExportParsesWithAndroidXmlImplementation() {
        val xml = """<?xml version="1.0"?>
          <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
          <plist version="1.0"><dict><key>Tracks</key><dict>
          <key>1</key><dict><key>Name</key><string>Test Track</string><key>Artist</key><string>Artist</string>
          <key>Location</key><string>file:///not-an-imported-path</string></dict>
          </dict></dict></plist>"""
        val result = ImportedLibraryParser.parse(ImportProvider.APPLE, "Test.xml", xml.byteInputStream())
        assertEquals("Test Track", result.single().songs.single().title)
        assertFalse(result.toString().contains("not-an-imported-path"))
    }
}
