package dev.noloquideus.nothingplayer.data

data class StorageHealth(
    val missingTrackUris: List<String>,
    val orphanedManagedFiles: List<String>,
)
