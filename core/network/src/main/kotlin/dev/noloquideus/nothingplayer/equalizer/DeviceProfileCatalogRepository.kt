package dev.noloquideus.nothingplayer.equalizer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

enum class DeviceCatalogSource(val label: String) { AUTO_EQ("AutoEQ"), OPRA("OPRA"), SPINORAMA("Spinorama") }

data class RemoteDeviceProfile(
    val name: String,
    val source: DeviceCatalogSource,
    val url: String,
    val kind: String = "bluetooth",
)

class DeviceProfileCatalogRepository {
    private var autoEqTree: List<String>? = null
    private var opraTree: List<String>? = null

    suspend fun search(query: String): List<RemoteDeviceProfile> = coroutineScope {
        DeviceCatalogSource.entries.map { source ->
            async { runCatching { search(source, query) }.getOrDefault(emptyList()) }
        }.awaitAll().flatten().distinctBy { it.url }.take(60)
    }

    suspend fun search(source: DeviceCatalogSource, query: String): List<RemoteDeviceProfile> = withContext(Dispatchers.IO) {
        val needle = query.trim().lowercase()
        if (needle.length < 2) return@withContext emptyList()
        when (source) {
            DeviceCatalogSource.AUTO_EQ -> autoEq(query, needle)
            DeviceCatalogSource.OPRA -> opra(query, needle)
            DeviceCatalogSource.SPINORAMA -> spinorama(query, needle)
        }.take(40)
    }

    suspend fun download(profile: RemoteDeviceProfile): String = withContext(Dispatchers.IO) {
        request(profile.url)
    }

    private fun autoEq(query: String, needle: String): List<RemoteDeviceProfile> {
        val paths = autoEqTree ?: githubTree("jaakkopasanen", "AutoEq", "master").also { autoEqTree = it }
        return paths.asSequence().filter { it.endsWith("ParametricEQ.txt", ignoreCase = true) && it.lowercase().contains(needle) }
            .map { path ->
                val model = path.substringBeforeLast('/').substringAfterLast('/')
                RemoteDeviceProfile(model, DeviceCatalogSource.AUTO_EQ, "https://raw.githubusercontent.com/jaakkopasanen/AutoEq/master/${path.split('/').joinToString("/") { encodePath(it) }}")
            }.toList()
    }

    private fun opra(query: String, needle: String): List<RemoteDeviceProfile> {
        val paths = opraTree ?: githubTree("opra-project", "OPRA", "main").also { opraTree = it }
        return paths.asSequence().filter { it.endsWith(".json", true) && it.lowercase().contains(needle) }
            .map { path ->
                RemoteDeviceProfile(path.substringBeforeLast('/').substringAfterLast('/').substringBeforeLast('.'), DeviceCatalogSource.OPRA,
                    "https://raw.githubusercontent.com/opra-project/OPRA/main/${path.split('/').joinToString("/") { encodePath(it) }}")
            }.toList()
    }

    private fun spinorama(query: String, needle: String): List<RemoteDeviceProfile> {
        // The public demo catalog works without a key. The full /v1 catalog
        // requires a Spinorama API key, so the demo is the safe default here.
        val speakers = runCatching { JSONArray(request("https://api.spinorama.org/demo/v1/speakers")) }.getOrNull()
            ?: return emptyList()
        return List(speakers.length()) { speakers.optString(it) }.asSequence()
            .filter { it.isNotBlank() && it.lowercase().contains(needle) }
            .map { name ->
                RemoteDeviceProfile(
                    name = name,
                    source = DeviceCatalogSource.SPINORAMA,
                    url = "https://api.spinorama.org/demo/v1/speaker/${encodePath(name)}/version/asr/measurements/CEA2034",
                    kind = "speaker",
                )
            }
            .toList()
    }

    private fun githubTree(owner: String, repo: String, branch: String): List<String> {
        val json = request("https://api.github.com/repos/$owner/$repo/git/trees/$branch?recursive=1")
        val tree = org.json.JSONObject(json).optJSONArray("tree") ?: return emptyList()
        return List(tree.length()) { tree.getJSONObject(it).optString("path") }
    }

    private fun request(url: String): String {
        val target=URL(url)
        require(target.protocol=="https"&&target.host in setOf("api.github.com","raw.githubusercontent.com","api.spinorama.org")&&target.userInfo==null){"Unrecognized catalog host"}
        val connection = target.openConnection() as HttpURLConnection
        connection.instanceFollowRedirects=false
        connection.connectTimeout = 20_000
        connection.readTimeout = 30_000
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "application/json, text/plain, */*")
        connection.setRequestProperty("User-Agent", "NothingPlayer/1.0")
        return try {
            val c = connection
            if (c.responseCode !in 200..299) error("Catalog request failed: HTTP ${c.responseCode}")
            BufferedReader(InputStreamReader(c.inputStream)).use { reader->val result=StringBuilder();val buf=CharArray(8192);while(true){val n=reader.read(buf);if(n<0)break;require(result.length+n<=12_000_000){"Catalog response too large"};result.append(buf,0,n)};result.toString() }
        } finally {
            connection.disconnect()
        }
    }

    private fun encodePath(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
}
