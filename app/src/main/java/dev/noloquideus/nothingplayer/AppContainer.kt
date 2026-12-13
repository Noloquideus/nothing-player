package dev.noloquideus.nothingplayer

import android.content.Context
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.data.TrackRepositoryDependencies

/** Small manual composition root. New feature dependencies should be added here, not created in UI. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val trackRepositoryDependencies = TrackRepositoryDependencies.create(appContext)
    val trackRepository = TrackRepository(appContext, trackRepositoryDependencies.trackDao, trackRepositoryDependencies)
}
