package dev.noloquideus.nothingplayer.download

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

/** Sends a YouTube URL to the installed YTDLnis app using its documented intent API. */
object YtdlnisLauncher {
    const val PACKAGE_NAME = "com.deniscerri.ytdl"

    fun launchAudioDownload(context: Context, url: String): Boolean {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
            putExtra("TYPE", "audio")
            putExtra("BACKGROUND", true)
            setPackage(PACKAGE_NAME)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
