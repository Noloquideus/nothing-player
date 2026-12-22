package dev.noloquideus.nothingplayer.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import dev.noloquideus.nothingplayer.BuildConfig
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.network.SharedHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

object GitHubUpdateChecker {
    private const val API = "https://api.github.com/repos/Noloquideus/nothing-player/releases/latest"
    private const val PREFS = "update_checker"
    private const val CHANNEL = "app_updates"
    private const val NOTIFICATION_ID = 9042
    private const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1_000L

    suspend fun check(context: Context, force: Boolean = false): String? = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!force && System.currentTimeMillis() - prefs.getLong("last_check", 0L) < CHECK_INTERVAL_MS) return@withContext null
        prefs.edit().putLong("last_check", System.currentTimeMillis()).apply()
        runCatching {
            val request = Request.Builder().url(API).header("Accept", "application/vnd.github+json").build()
            val body = SharedHttpClient.metadata.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                response.body?.string().orEmpty()
            }
            val json = JSONObject(body)
            val tag = json.optString("tag_name").trim()
            if (tag.isBlank() || !isNewer(tag, BuildConfig.VERSION_NAME)) return@runCatching null
            val url = json.optString("html_url", "https://github.com/Noloquideus/nothing-player/releases")
            notify(context, tag, url)
            tag
        }.getOrNull()
    }

    suspend fun lookup(): UpdateLookup = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(API).header("Accept", "application/vnd.github+json").build()
            val body = SharedHttpClient.metadata.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching UpdateLookup.Offline
                response.body?.string().orEmpty()
            }
            val json = JSONObject(body)
            val tag = json.optString("tag_name").trim()
            if (tag.isBlank()) return@runCatching UpdateLookup.Offline
            if (!isNewer(tag, BuildConfig.VERSION_NAME)) return@runCatching UpdateLookup.Current
            val assets = json.optJSONArray("assets")
            var url = ""
            var digest: String? = null
            if (assets != null) {
                for (index in 0 until assets.length()) {
                    val asset = assets.optJSONObject(index) ?: continue
                    val name = asset.optString("name")
                    if (!name.endsWith(".apk", ignoreCase = true)) continue
                    url = asset.optString("browser_download_url")
                    digest = asset.optString("digest").ifBlank { null }
                    break
                }
            }
            if (url.isBlank()) UpdateLookup.Offline else UpdateLookup.Available(tag.removePrefix("v"), url, digest)
        }.getOrDefault(UpdateLookup.Offline)
    }

    private fun isNewer(remote: String, local: String): Boolean {
        fun parse(value: String) = value.trim().removePrefix("v").substringBefore('-')
            .split('.').map { it.toIntOrNull() ?: 0 }.let { it + List((3 - it.size).coerceAtLeast(0)) { 0 } }
        val r = parse(remote); val l = parse(local)
        return (0..2).firstNotNullOfOrNull { index -> (r[index] - l[index]).takeIf { it != 0 } }?.let { it > 0 } ?: false
    }

    fun announce(context: Context, tag: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString("announced", null) == tag) return
        prefs.edit().putString("announced", tag).apply()
        notify(context, tag, "https://github.com/Noloquideus/nothing-player/releases")
    }

    private fun notify(context: Context, tag: String, url: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) manager.createNotificationChannel(
            NotificationChannel(CHANNEL, dev.noloquideus.nothingplayer.settings.trNow("App updates"), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(context, NOTIFICATION_ID, Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.notify(NOTIFICATION_ID, NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile_music)
            .setContentTitle(dev.noloquideus.nothingplayer.settings.trNow("Nothing Player update available"))
            .setContentText(dev.noloquideus.nothingplayer.settings.trNow("Release %s is available on GitHub").format(tag))
            .setContentIntent(open).setAutoCancel(true).build())
    }
}



sealed interface UpdateLookup {
    data class Available(val version: String, val url: String, val digest: String?) : UpdateLookup
    data object Current : UpdateLookup
    data object Offline : UpdateLookup
}
