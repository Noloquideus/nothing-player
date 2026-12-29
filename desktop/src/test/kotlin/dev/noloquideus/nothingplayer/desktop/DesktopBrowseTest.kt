package dev.noloquideus.nothingplayer.desktop

import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class DesktopBrowseTest {
    @Test fun bookmarkFollowsIdentityAndClampsMissingTracks(){
        val bookmark=DesktopScrollBookmark("b",1,19)
        assertEquals(DesktopScrollBookmark("b",2,19),bookmark.resolve(listOf("a","c","b")))
        assertEquals(DesktopScrollBookmark("a",0,0),bookmark.resolve(listOf("a")))
        assertNull(bookmark.resolve(emptyList()))
    }
    @Test fun normalAndFilteredBookmarksAreIndependentAndNormalSurvivesRestart(){
        var prefs=DesktopPrefs()
        val session=DesktopBrowseSession(prefs){prefs=it(prefs)}
        val normal=DesktopBrowseScope("Tracks","","Title",false)
        val filtered=normal.copy(searching=true)
        session.save(normal,DesktopScrollBookmark("b",1,12))
        session.save(filtered,DesktopScrollBookmark("a",0,5))
        session.selectSort("Artist")
        assertEquals("Artist",prefs.librarySort)
        assertEquals("b",session.restore(normal,listOf("a","b"))?.id)
        assertEquals("a",session.restore(filtered,listOf("a"))?.id)
        val restarted=DesktopBrowseSession(prefs){}
        assertEquals(12,restarted.restore(normal,listOf("b","a"))?.offset)
        assertNull(restarted.restore(filtered,listOf("a")))
    }
    @Test fun queueBookmarkDoesNotOverrideLibrarySort(){
        var prefs=DesktopPrefs()
        val session=DesktopBrowseSession(prefs){prefs=it(prefs)}
        val library=DesktopBrowseScope("Tracks","","Title",false)
        val queue=DesktopBrowseScope("Queue","","queue",false)
        session.save(library,DesktopScrollBookmark("a",0,15))
        session.save(queue,DesktopScrollBookmark("b",1,22))
        assertEquals(DesktopScrollBookmark("b",0,22),session.restore(queue,listOf("b","a")))
        assertEquals(DesktopScrollBookmark("a",0,15),session.restore(library,listOf("a","b")))
        assertEquals(setOf("Title"),prefs.libraryScrollPositions.keys)
    }
    @Test fun metadataEditPreservesListeningCountersAndScrollPersists(){
        val root=Files.createTempDirectory("nothing-browse-test").toFile()
        val track=DesktopTrack("a","fixture.wav","Before",addedAt=10)
        val bookmark=DesktopScrollBookmark("a",0,24)
        LibraryStore(root).use{store->
            store.add(listOf(track));store.record(track.id,740,true);store.edit(track.copy(title="After"))
            store.prefs{it.copy(libraryScrollPositions=mapOf("Title" to bookmark))}
        }
        LibraryStore(root).use{store->
            val updated=store.state.value.tracks.single()
            assertEquals("After",updated.title);assertEquals(740L,updated.totalPlayedMs);assertEquals(1,updated.playCount)
            assertEquals(10L,updated.addedAt);assertEquals(bookmark,store.state.value.prefs.libraryScrollPositions["Title"])
        }
    }
}
