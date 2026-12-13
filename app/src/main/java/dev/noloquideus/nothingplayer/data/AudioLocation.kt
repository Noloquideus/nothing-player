package dev.noloquideus.nothingplayer.data

import android.net.Uri
import java.io.File

/** The existing localFilePath column also accepts a shared content URI.
 * Track IDs remain stable and legacy absolute paths continue to work.
 */
fun audioLocationUri(trackUri: String, localFilePath: String?): Uri {
    val location = localFilePath?.takeIf { it.isNotBlank() } ?: return Uri.parse(trackUri)
    return if (location.startsWith("content:") || location.startsWith("file:")) Uri.parse(location)
    else Uri.fromFile(File(location))
}
