package dev.noloquideus.nothingplayer.data

import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryFavoritesPagingTest {
    @Test fun favoritesAreFilteredAndSearchableInRealRoomDatabase() = runBlocking {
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
            assertEquals(setOf("Favorite alpha", "Favorite beta"), rows("", "favorites"))
            assertEquals(setOf("Favorite beta"), rows("beta", "favorites"))
            assertEquals(setOf("Favorite alpha", "Favorite beta", "Ordinary"), rows("", "default"))
            dao.toggleFavorite("Ordinary")
            assertEquals(setOf("Ordinary"), rows("Ordinary", "favorites"))
        } finally {
            database.close()
        }
    }
}
