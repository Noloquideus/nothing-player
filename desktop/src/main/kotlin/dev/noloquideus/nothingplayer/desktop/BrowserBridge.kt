package dev.noloquideus.nothingplayer.desktop

import dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsCodec
import dev.noloquideus.nothingplayer.lyrics.LrcParser
import kotlinx.serialization.json.*
import java.io.*
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import java.awt.image.BufferedImage
import kotlin.concurrent.thread

internal const val BROWSER_HOST = "dev.noloquideus.nothingplayer"
internal const val CHROME_EXTENSION = "khahelejgnlfaphaohghjiobpfjgkamk"
internal const val FIREFOX_EXTENSION = "nothing-player@noloquideus.dev"
private const val MAX_REQUEST = 16_384
private const val MAX_RESPONSE = 524_288

/** Per-user installation only. No webpage can register or invoke this host. */
internal object BrowserBridgeRegistration {
    fun install(root: File, host: File = File(DesktopRuntime.directory, "nothing_browser_host.exe")) {
        require(host.isFile) { "Browser host missing. Install the latest Windows build." }
        val dir = File(root, "browser-bridge").apply { mkdirs() }
        val registrations = listOf(
            Triple("chrome", "HKCU\\Software\\Google\\Chrome\\NativeMessagingHosts\\$BROWSER_HOST", "allowed_origins" to "chrome-extension://$CHROME_EXTENSION/"),
            Triple("firefox", "HKCU\\Software\\Mozilla\\NativeMessagingHosts\\$BROWSER_HOST", "allowed_extensions" to FIREFOX_EXTENSION)
        )
        for ((browser, registry, permission) in registrations) {
            val manifest = File(dir, "$browser.json")
            val json = buildJsonObject {
                put("name", BROWSER_HOST); put("description", "Nothing Player desktop companion")
                put("path", host.absolutePath); put("type", "stdio")
                putJsonArray(permission.first) { add(permission.second) }
            }
            manifest.writeText(json.toString())
            val reg = File(System.getenv("SystemRoot") ?: "C:\\Windows", "System32/reg.exe")
            val process = ProcessBuilder(reg.absolutePath, "ADD", registry, "/ve", "/t", "REG_SZ", "/d", manifest.absolutePath, "/f")
                .redirectErrorStream(true).start()
            if (!process.waitFor(5, TimeUnit.SECONDS)) { process.destroyForcibly(); error("Timed out registering $browser") }
            check(process.exitValue() == 0) { "Could not register $browser; check Windows user permissions" }
        }
    }
}

/** A bounded, authenticated, loopback-only IPC server. The browser only sees typed DTOs,
 * never filesystem paths, remote credentials, arbitrary URLs or raw DSP settings. */
internal class BrowserBridgeServer(root: File, private val dispatch: (JsonObject) -> JsonObject) : AutoCloseable {
    private val dir = File(root, "browser-bridge").apply { mkdirs() }
    private val endpoint = File(dir, "endpoint")
    private val lockChannel = FileChannel.open(File(dir, "session.lock").toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
    private val lock = try { lockChannel.tryLock() ?: error("Another Nothing Player bridge is active") } catch (e: Exception) { lockChannel.close(); throw e }
    private val token = ByteArray(32).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
    private val socket = ServerSocket()
    private val clients = java.util.concurrent.ConcurrentHashMap.newKeySet<Socket>()
    private val pool = ThreadPoolExecutor(2, 2, 0, TimeUnit.SECONDS, ArrayBlockingQueue(8)) { r -> Thread(r, "browser-bridge-request").apply { isDaemon = true } }
    @Volatile private var closed = false
    init {
        try {
            socket.bind(java.net.InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 8)
            val temp = File(dir, "endpoint.tmp")
            temp.writeText("${socket.localPort}\n$token\n")
            Files.move(temp.toPath(), endpoint.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            thread(isDaemon = true, name = "browser-bridge-listener") {
                while (!closed) {
                    val client = try { socket.accept() } catch (_: IOException) { break }
                    clients.add(client)
                    try { pool.execute { try { handle(client) } finally { clients.remove(client) } } } catch (_: java.util.concurrent.RejectedExecutionException) { clients.remove(client); client.close() }
                }
            }
        } catch (e: Exception) { close(); throw e }
    }
    private fun handle(client: Socket) { client.use { s ->
        s.soTimeout = 2_500
        try {
            val input = DataInputStream(s.getInputStream())
            val supplied = input.readNBytes(64)
            if (!MessageDigest.isEqual(supplied, token.toByteArray(Charsets.US_ASCII))) return
            val size = input.readInt()
            if (size !in 1..MAX_REQUEST) return
            val raw = input.readNBytes(size)
            if (raw.size != size || closed) return
            val response = try { dispatch(Json.parseToJsonElement(raw.toString(Charsets.UTF_8)).jsonObject) }
                catch (_: Exception) { failure("invalid_request", "Invalid or unavailable command") }
            var bytes = response.toString().toByteArray(Charsets.UTF_8)
            if (bytes.size > MAX_RESPONSE) bytes = failure("response_too_large", "Response exceeds bridge limit").toString().toByteArray()
            DataOutputStream(s.getOutputStream()).apply { writeInt(bytes.size); write(bytes); flush() }
        } catch (_: IOException) { /* A closed or timed-out client cannot affect playback. */ }
    } }
    @Synchronized override fun close() {
        if (closed) return
        closed = true
        runCatching { socket.close() }; clients.forEach { runCatching { it.close() } }; pool.shutdownNow()
        runCatching { if (endpoint.isFile && endpoint.readLines().getOrNull(1) == token) endpoint.delete() }
        runCatching { lock.release() }; runCatching { lockChannel.close() }
    }
}

private fun failure(code: String, message: String) = buildJsonObject { put("ok", false); put("code", code); put("message", message) }
private fun success(data: JsonElement) = buildJsonObject { put("ok", true); put("data", data) }
private fun JsonObject.string(key: String) = this[key]?.jsonPrimitive?.takeIf { it.isString }?.content
private fun JsonObject.number(key: String) = this[key]?.jsonPrimitive?.doubleOrNull?.takeIf { it.isFinite() }

internal class BrowserBridgeCommands(private val store: LibraryStore, private val player: DesktopPlayback, private val show: (String) -> Unit) {
    private var coverKey: String? = null
    private var coverData: String? = null
    private var lyricKey: String? = null
    private var lyricLines = emptyList<dev.noloquideus.nothingplayer.lyrics.LrcLine>()
    @Synchronized fun dispatch(request: JsonObject): JsonObject {
        if (request["version"]?.jsonPrimitive?.intOrNull != 1) return failure("protocol", "Please update the companion extension and desktop app")
        val action = request.string("action") ?: return failure("invalid_request", "Missing action")
        val lib = store.state.value
        when (action) {
            "snapshot" -> return success(snapshot())
            "search" -> {
                val query = request.string("query")?.trim()?.take(120) ?: ""
                val tracks = lib.tracks.asSequence().filter { query.isEmpty() || listOf(it.title, it.artist, it.album).any { value -> value.contains(query, true) } }
                    .take(40).map(::trackDto).toList()
                return success(buildJsonObject { put("tracks", JsonArray(tracks)) })
            }
            "toggle" -> player.toggle()
            "next" -> player.next()
            "previous" -> player.previous()
            "seek" -> { val duration = player.state.value.track?.takeUnless { it.radio }?.durationMs ?: 0; val pos = request.number("positionMs") ?: return failure("invalid_request", "Missing position"); if (duration <= 0) return failure("unavailable", "Track cannot be seeked"); player.seek(pos.toLong().coerceIn(0, duration)) }
            "volume" -> { val v = request.number("value") ?: return failure("invalid_request", "Missing volume"); if (v !in 0.0..1.0) return failure("invalid_request", "Volume out of range"); store.prefs { it.copy(volume = v.toFloat()) } }
            "shuffle" -> store.prefs { it.copy(shuffle = !it.shuffle) }
            "repeat" -> store.prefs { it.copy(repeat = when(it.repeat) { "Off" -> "All"; "All" -> "Track"; else -> "Off" }) }
            "play" -> { val track = lib.tracks.firstOrNull { it.id == request.string("id") } ?: return failure("not_found", "Track is not in the library"); if (!track.remote && !File(track.address).isFile) return failure("unavailable", "Audio file is missing"); player.play(track) }
            "queue_play" -> { val id = request.string("id") ?: return failure("invalid_request", "Missing track"); if (id !in player.state.value.queue) return failure("not_found", "Track is not queued"); player.playQueueItem(id) }
            "enqueue" -> { val track = lib.tracks.firstOrNull { it.id == request.string("id") } ?: return failure("not_found", "Track is not in the library"); if (!track.remote && !File(track.address).isFile) return failure("unavailable", "Audio file is missing"); player.enqueue(track.id) }
            "preset" -> { val preset = lib.prefs.presets.firstOrNull { it.name == request.string("name") } ?: return failure("not_found", "Preset not found"); player.setEq(EqualizerSettingsCodec.decode(preset.value)) }
            "show" -> { val page = request.string("page") ?: "Now playing"; if (page !in listOf("Library", "Now playing", "Queue", "Studio", "Recognize")) return failure("invalid_request", "Unknown page"); show(page) }
            else -> return failure("unknown_action", "Command not supported")
        }
        return success(snapshot())
    }
    private fun trackDto(track: DesktopTrack) = buildJsonObject {
        put("id", track.id.take(512)); put("title", track.title.take(220)); put("artist", track.artist.take(160)); put("album", track.album.take(160))
        put("durationMs", track.durationMs.coerceAtLeast(0)); put("radio", track.radio)
        put("available", track.remote || File(track.address).isFile)
    }
    private fun snapshot(): JsonObject {
        val s = player.state.value; val lib = store.state.value; val p = lib.prefs; val t = s.track
        if (lyricKey != t?.lrc) { lyricKey = t?.lrc; lyricLines = LrcParser.parse(t?.lrc?.take(250_000).orEmpty()) }
        val lyricIndex = LrcParser.lineAt(lyricLines, s.positionMs)
        val accent = "#%06x".format(p.accent and 0xffffff)
        return buildJsonObject {
            put("track", t?.let(::trackDto) ?: JsonNull); put("playing", s.playing); put("positionMs", s.positionMs.coerceAtLeast(0)); put("volume", p.volume.coerceIn(0f,1f))
            put("shuffle", p.shuffle); put("repeat", p.repeat); put("accent", accent); put("motion", p.motionSettings.style != MotionStyle.DISABLED && p.motion)
            put("libraryCount", lib.tracks.size); put("queueCount", s.queue.size); put("output", s.outputDescription.take(100))
            put("cover", thumbnail(t?.cover)?.let(::JsonPrimitive) ?: JsonNull)
            put("lyric", lyricLines.getOrNull(lyricIndex)?.text?.take(280).orEmpty()); put("nextLyric", lyricLines.getOrNull(lyricIndex+1)?.text?.take(280).orEmpty())
            putJsonArray("levels") { s.signal.spectrum.take(24).forEach { add(it.takeIf(Float::isFinite)?.coerceIn(0f,1f) ?: 0f) } }
            putJsonArray("queue") { val current = s.queue.indexOf(t?.id).coerceAtLeast(0); val start = (current - 8).coerceAtLeast(0); s.queue.drop(start).take(30).mapNotNull(player::queueTrack).forEach { add(trackDto(it)) } }
            putJsonArray("presets") { p.presets.take(40).forEach { add(it.name.take(120)) } }
            put("preset", p.presets.firstOrNull { it.value == p.eq }?.name?.take(120).orEmpty())
        }
    }
    private fun thumbnail(path: String?): String? {
        val file = path?.let(::File)?.takeIf { it.isFile && it.length() in 1..16_000_000 } ?: return null
        val key = "${file.absolutePath}:${file.length()}:${file.lastModified()}"
        if (key == coverKey) return coverData
        coverKey = key
        coverData = runCatching {
            ImageIO.createImageInputStream(file).use { input ->
                val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: return@use null
                try {
                    reader.input = input
                    val w = reader.getWidth(0); val h = reader.getHeight(0)
                    if (w !in 1..16384 || h !in 1..16384) return@use null
                    val reduction = (maxOf(w,h)/256).coerceAtLeast(1)
                    val param = reader.defaultReadParam; param.setSourceSubsampling(reduction,reduction,0,0)
                    val image = reader.read(0,param)
                    val thumb = BufferedImage(192,192,BufferedImage.TYPE_INT_RGB)
                    thumb.createGraphics().apply { drawImage(image,0,0,192,192,null); dispose() }
                    val output = ByteArrayOutputStream(); ImageIO.write(thumb,"jpg",output)
                    "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(output.toByteArray())
                } finally { reader.dispose() }
            }
        }.getOrNull()
        return coverData
    }
}
