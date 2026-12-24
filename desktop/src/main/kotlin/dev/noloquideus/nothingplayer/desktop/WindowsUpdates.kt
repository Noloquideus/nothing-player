package dev.noloquideus.nothingplayer.desktop
import dev.noloquideus.nothingplayer.network.SharedHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

data class WindowsRelease(val version:String,val url:String,val installer:String?,val installerHash:String?)
object WindowsUpdates {
    val currentVersion:String get()=System.getProperty("jpackage.app-version")?:"0.10.49"
    suspend fun lookup():WindowsRelease=withContext(Dispatchers.IO){
        val url="https://api.github.com/repos/Noloquideus/nothing-player/releases/latest"
        SharedHttpClient.metadata.newCall(Request.Builder().url(url).header("Accept","application/vnd.github+json").build()).execute().use{response->
            require(response.isSuccessful){"GitHub update check HTTP "+response.code}
            val json=JSONObject(response.body?.string().orEmpty())
            val tag=json.getString("tag_name")
            val root="https://github.com/Noloquideus/nothing-player/releases/"
            val link=json.optString("html_url").takeIf{it.startsWith(root)}?:root
            val assets=json.optJSONArray("assets")?:org.json.JSONArray()
            val exe=(0 until assets.length()).mapNotNull{assets.optJSONObject(it)}.firstOrNull{it.optString("name").endsWith("-windows-x64.exe")&&it.optString("browser_download_url").startsWith(root+"download/")}
            WindowsRelease(tag,link,exe?.optString("browser_download_url"),exe?.optString("digest")?.takeIf{it.startsWith("sha256:")})
        }
    }
    fun newer(remote:String,local:String):Boolean {
        fun parse(v:String)=v.removePrefix("v").substringBefore('-').split('.').map{it.toIntOrNull()?:0}
        val a=parse(remote);val b=parse(local)
        return (0..2).firstNotNullOfOrNull{i->(a.getOrElse(i){0}-b.getOrElse(i){0}).takeIf{it!=0}}?.let{it>0}?:false
    }
}
