package dev.noloquideus.nothingplayer.data

import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryPagingLegacyDataTest {
    @Test fun listeningTimeDoesNotPublishANewLibraryIndex() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java
        ).build()
        try {
            val dao = database.trackDao()
            repeat(130) { index ->
                dao.upsert(TrackEntity(uri = "track:$index", title = "Song $index", artist = "Fixture",
                    durationMs = 1000, artwork = null, isAvailable = true, importedAt = index.toLong(),
                    sortOrder = index.toLong()))
            }
            val emissions = Channel<List<String>>(Channel.UNLIMITED)
            val observer = launch { dao.observeLibraryUris("", null, "", "default")
                .distinctUntilChanged().collect { emissions.send(it) } }
            try {
                val before = withTimeout(5000) { emissions.receive() }
                assertEquals(130, before.size)
                assertEquals("track:90", before[90])
                dao.recordPlayStart("track:1", 1L)
                dao.recordPlayedMillis("track:1", 5000L)
                assertEquals(5000L, dao.getByUri("track:1")?.totalPlayedMs)
                assertNull(withTimeoutOrNull(500) { emissions.receive() })
                dao.softDelete("track:0", 2L)
                val after = withTimeout(5000) { emissions.receive() }
                assertEquals(129, after.size)
                assertEquals("track:90", after[89])
            } finally {
                observer.cancel()
                emissions.close()
            }
        } finally {
            database.close()
        }
    }

    @Test fun legacyFavoriteFlagsDoNotFilterLibraryOrSearch() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java
        ).build()
        try {
            val dao = database.trackDao()
            suspend fun add(id: String, favorite: Boolean, deleted: Boolean = false) {
                dao.upsert(TrackEntity(uri = id, title = id, artist = "Fixture", durationMs = 1000,
                    artwork = null, isAvailable = true, importedAt = 1, favorite = favorite,
                    deletedAt = if (deleted) 1L else null))
            }
            add("Favorite alpha", true)
            add("Favorite beta", true)
            add("Ordinary", false)
            add("Deleted favorite", true, true)
            suspend fun rows(query: String, mode: String): Set<String> {
                val result = dao.pagingSource(query, null, "", mode).load(PagingSource.LoadParams.Refresh(null, 20, false))
                val page = result as PagingSource.LoadResult.Page<Int, TrackEntity>
                return page.data.map { it.uri }.toSet()
            }
            assertEquals(setOf("Favorite alpha", "Favorite beta", "Ordinary"), rows("", "default"))
            assertEquals(setOf("Favorite alpha", "Favorite beta", "Ordinary"), rows("", "favorites"))
            assertEquals(setOf("Ordinary"), rows("Ordinary", "default"))
            assertEquals(true, dao.getByUri("Favorite alpha")?.favorite)
        } finally {
            database.close()
        }
    }
}
