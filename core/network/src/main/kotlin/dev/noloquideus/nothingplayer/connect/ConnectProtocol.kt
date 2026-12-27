package dev.noloquideus.nothingplayer.connect

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import java.io.*
import java.net.*
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Base64
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import javax.net.ssl.*
import kotlin.concurrent.thread

/** TLS 1.2/1.3, an invite-pinned ephemeral server certificate and a random 256-bit invitation.
 * No cloud, HTTP endpoint, path exposure, plaintext credentials, or remote device control. */
private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
private const val VERSION = 1
private const val MAX_JSON = 12 * 1024 * 1024
private const val CHUNK = 64 * 1024
const val CONNECT_MAX_FILE = 512L * 1024 * 1024
private val extensions = setOf("mp3","wav","flac","m4a","aac","ogg","opus","aiff","wma","ape","alac","mka","mp4")
private val hex = Regex("[0-9a-f]{64}")
private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
private fun randomSecret() = ByteArray(32).also(SecureRandom()::nextBytes).hex()
fun connectAddresses(): List<String> = runCatching { Collections.list(NetworkInterface.getNetworkInterfaces()).filter { it.isUp && !it.isLoopback }
    .flatMap { Collections.list(it.inetAddresses) }.filterIsInstance<Inet4Address>()
    .filter { it.isSiteLocalAddress || it.isLinkLocalAddress }.map { it.hostAddress }.distinct() }.getOrDefault(emptyList())
private fun localAddress(value: String): Inet4Address {
    require(value.matches(Regex("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))) { "Enter a local IPv4 address" }
    val address = InetAddress.getByName(value)
    require(address is Inet4Address && (address.isSiteLocalAddress || address.isLinkLocalAddress || address.isLoopbackAddress)) { "Connect is local network only" }
    return address
}
fun connectQr(invite: String): Array<BooleanArray> {
    val matrix = QRCodeWriter().encode(invite, BarcodeFormat.QR_CODE, 0, 0)
    return Array(matrix.height) { y -> BooleanArray(matrix.width) { x -> matrix[x,y] } }
}

@Serializable
data class ConnectInvite(val address: String, val port: Int, val pin: String, val token: String) {
    init { localAddress(address); require(port in 1..65535 && hex.matches(pin) && hex.matches(token)) { "Invalid invitation" } }
    fun encode(): String = "connect1:" + Base64.getUrlEncoder().withoutPadding().encodeToString(json.encodeToString(serializer(),this).toByteArray())
    override fun toString() = "Connect invitation (redacted)"
    companion object {
        fun parse(text: String): ConnectInvite {
            val value = text.trim()
            require(value.startsWith("connect1:") && value.length < 1024) { "Invalid Connect invitation" }
            return json.decodeFromString(serializer(), Base64.getUrlDecoder().decode(value.substringAfter(':')).toString(Charsets.UTF_8))
        }
    }
}

@Serializable
data class ConnectTrack(val id: String, val title: String, val artist: String = "", val durationMs: Long = 0, val extension: String = "mp3", val album: String = "") {
    init { require(hex.matches(id) && title.length <= 512 && artist.length <= 512 && album.length <= 512 && durationMs in 0..604800000 && extension in extensions) }
}
@Serializable
data class ConnectMetadata(val track: ConnectTrack, val lyrics: String = "", val lrc: String = "", val artworkBase64: String? = null, val dnaJson: String? = null) {
    init { require(lyrics.length <= 250000 && lrc.length <= 250000 && (artworkBase64?.length ?: 0) <= 4000000 && (dnaJson?.length ?: 0) <= 2000000) }
}
@Serializable
data class ConnectPlayback(val track: ConnectTrack? = null, val playing: Boolean = false, val positionMs: Long = 0, val speed: Float = 1f, val nextTrack: ConnectTrack? = null) {
    init { require(positionMs in 0..604800000 && speed.isFinite() && speed in .5f..2f) }
}
data class ConnectSource(val metadata: ConnectMetadata, val open: () -> InputStream)
data class ConnectDownload(val file: File, val metadata: ConnectMetadata, val sha256: String) : AutoCloseable { override fun close() { if(file.exists()&&!file.delete())file.deleteOnExit() } }
data class ConnectPeer(val id: String, val name: String, val lastSeenNanos: Long)
data class ConnectTimedPlayback(val state: ConnectPlayback, val receivedNanos: Long, val rttMs: Long) {
    /** RTT midpoint estimate; no wall-clock synchronization required. Monotonic time accounts for processing. */
    fun position(nowNanos: Long = System.nanoTime(), delayMs: Int = 0): Long {
        val elapsed = if (state.playing) ((nowNanos - receivedNanos).coerceAtLeast(0) / 1_000_000 + rttMs / 2 - delayMs) * state.speed else 0f
        return (state.positionMs + elapsed.toLong()).coerceIn(0, state.track?.durationMs?.takeIf { it > 0 } ?: 604800000)
    }
}
fun connectTrackId(localId: String): String = digest(localId.toByteArray()).hex()
interface ConnectProvider {
    fun playback(): ConnectPlayback
    /** Only entries explicitly shared for file transfer, not all media by default. */
    fun catalog(): List<ConnectTrack>
    fun source(id: String, forListening: Boolean): ConnectSource?
}

@Serializable private data class Request(val version: Int = VERSION, val token: String, val peer: String, val name: String, val op: String, val id: String = "", val page: Int = 0)
@Serializable private data class Reply(val ok: Boolean, val error: String = "", val state: ConnectPlayback? = null, val tracks: List<ConnectTrack> = emptyList(), val metadata: ConnectMetadata? = null)
private inline fun <reified T> DataOutputStream.frame(value: T) {
    val bytes = json.encodeToString(kotlinx.serialization.serializer<T>(), value).toByteArray()
    require(bytes.size <= MAX_JSON); writeInt(bytes.size); write(bytes); flush()
}
private inline fun <reified T> DataInputStream.frame(maxBytes: Int = MAX_JSON): T {
    val size = readInt(); require(size in 1..maxBytes) { "Invalid Connect frame" }
    val bytes = ByteArray(size); readFully(bytes)
    return json.decodeFromString(kotlinx.serialization.serializer<T>(), bytes.toString(Charsets.UTF_8))
}
private fun SSLSocket.restrict() { enabledProtocols = supportedProtocols.filter { it == "TLSv1.3" || it == "TLSv1.2" }.toTypedArray(); soTimeout = 12_000; tcpNoDelay = true }

class ConnectHost(address: String, private val provider: ConnectProvider) : AutoCloseable {
    private val secret = randomSecret()
    private val certificate = HeldCertificate.Builder().commonName("Nothing Player Connect").duration(24,TimeUnit.HOURS).build()
    private val ssl = HandshakeCertificates.Builder().heldCertificate(certificate).build().sslContext()
    private val server = (ssl.serverSocketFactory.createServerSocket() as SSLServerSocket).apply {
        enabledProtocols = supportedProtocols.filter { it == "TLSv1.3" || it == "TLSv1.2" }.toTypedArray()
        bind(InetSocketAddress(localAddress(address),0), 16)
    }
    val invite = ConnectInvite(address,server.localPort,digest(certificate.certificate.encoded).hex(),secret)
    private val discovery = runCatching { ConnectDiscoveryBeacon(invite) }.getOrNull()
    private val clients = ConcurrentHashMap.newKeySet<Socket>()
    private val seen = ConcurrentHashMap<String,ConnectPeer>()
    private val blocked = ConcurrentHashMap.newKeySet<String>()
    private val transferSlots = java.util.concurrent.Semaphore(6)
    private val workers = ThreadPoolExecutor(0, 24, 30, TimeUnit.SECONDS, SynchronousQueue(), { r -> Thread(r,"connect-client").apply { isDaemon = true } })
    @Volatile private var closed = false
    private val listener = thread(isDaemon = true,name = "connect-host") {
        while (!closed) {
            val socket = try { server.accept() as SSLSocket } catch (_: IOException) { break }
            clients += socket
            try { workers.execute { socket.use { runCatching { handle(it) }; clients.remove(it) } } }
            catch (_: Exception) { clients.remove(socket); socket.close() }
        }
    }
    fun peers() = seen.values.filter { System.nanoTime()-it.lastSeenNanos < 15_000_000_000L }.sortedBy { it.name }
    fun revoke(id: String) { blocked.add(id); seen.remove(id) }
    private fun handle(socket: SSLSocket) {
        socket.restrict()
        socket.startHandshake()
        val input = DataInputStream(BufferedInputStream(socket.inputStream))
        val output = DataOutputStream(BufferedOutputStream(socket.outputStream))
        val request = input.frame<Request>(2048)
        val allowed = request.version == VERSION && request.token.length == 64 &&
                MessageDigest.isEqual(request.token.toByteArray(),secret.toByteArray()) &&
                request.peer.matches(Regex("[a-f0-9-]{36}")) && request.peer !in blocked && request.name.length in 1..80
        if (!allowed) { output.frame(Reply(false,"Invalid invitation or expired session")); return }
        seen.entries.removeIf { System.nanoTime()-it.value.lastSeenNanos > 60_000_000_000L }
        if (seen.size >= 12 && !seen.containsKey(request.peer)) { output.frame(Reply(false,"Room full")); return }
        seen[request.peer] = ConnectPeer(request.peer, request.name, System.nanoTime())
        when(request.op) {
            "state" -> {
                try {
                    while(!closed && request.peer !in blocked){
                        seen[request.peer]=ConnectPeer(request.peer,request.name,System.nanoTime())
                        output.frame(Reply(true,state=provider.playback()))
                        if(input.readUnsignedByte()!=1)break
                    }
                } finally { seen.remove(request.peer) }
            }
            "catalog" -> { require(request.page in 0..39); output.frame(Reply(true, tracks = provider.catalog().take(10000).drop(request.page*256).take(256))) }
            "listen", "file" -> {
                if (!hex.matches(request.id)) { output.frame(Reply(false,"Invalid track")); return }
                val listen = request.op == "listen"
                val snapshot=provider.playback()
                if (listen && request.id != snapshot.track?.id && request.id != snapshot.nextTrack?.id) { output.frame(Reply(false,"Track changed")); return }
                val source = provider.source(request.id,listen)
                if (source == null || source.metadata.track.id != request.id) { output.frame(Reply(false,"Track is not shared")); return }
                if(!transferSlots.tryAcquire()){output.frame(Reply(false,"Transfer capacity reached"));return}
                try { source.open().use { stream ->
                    output.frame(Reply(true,metadata = source.metadata))
                    val hash = MessageDigest.getInstance("SHA-256")
                    var total = 0L
                    val buffer = ByteArray(CHUNK)
                    while (true) {
                        val count = stream.read(buffer); if(count < 0) break
                        if(count == 0) continue
                        total += count; require(total <= CONNECT_MAX_FILE)
                        require(request.peer !in blocked && !closed) { "Session ended" }
                        hash.update(buffer,0,count)
                        output.writeInt(count); output.write(buffer,0,count)
                    }
                    output.writeInt(0); output.write(hash.digest()); output.flush()
                } } finally { transferSlots.release() }
            }
            "leave" -> { seen.remove(request.peer); output.frame(Reply(true)) }
            else -> output.frame(Reply(false,"Unknown operation"))
        }
    }
    override fun close() {
        closed = true; discovery?.close(); runCatching { server.close() }
        clients.forEach { runCatching { it.close() } }; workers.shutdownNow(); seen.clear()
    }
}

class ConnectClient(private val invite: ConnectInvite, private val name: String) : AutoCloseable {
    private val peer = UUID.randomUUID().toString()
    private val sockets = ConcurrentHashMap.newKeySet<Socket>()
    @Volatile private var closed = false
    private val trust = object : X509TrustManager {
        override fun getAcceptedIssuers() = emptyArray<X509Certificate>()
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = throw java.security.cert.CertificateException("Client certificate not supported")
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            val cert = chain?.firstOrNull() ?: throw java.security.cert.CertificateException("Missing certificate")
            cert.checkValidity()
            if (!MessageDigest.isEqual(digest(cert.encoded).hex().toByteArray(),invite.pin.toByteArray()))
                throw java.security.cert.CertificateException("Connect certificate mismatch")
        }
    }
    private val ssl = SSLContext.getInstance("TLS").apply { init(null,arrayOf<TrustManager>(trust),SecureRandom()) }
    private data class StatusChannel(val socket:SSLSocket,val input:DataInputStream,val output:DataOutputStream)
    @Volatile private var statusChannel:StatusChannel?=null
    private fun <T> call(op: String,id: String = "", page: Int = 0, onSent: ()->Unit = {}, block: (Reply,DataInputStream)->T): T {
        check(!closed) { "Session ended" }
        val socket = ssl.socketFactory.createSocket() as SSLSocket
        sockets += socket
        try {
            socket.use {
                check(!closed)
                it.restrict(); if(op=="state")it.soTimeout=3000; it.connect(InetSocketAddress(localAddress(invite.address),invite.port),4000); it.startHandshake()
                val output = DataOutputStream(BufferedOutputStream(it.outputStream))
                onSent()
                output.frame(Request(token=invite.token,peer=peer,name=name.take(80).ifBlank{"Device"},op=op,id=id,page=page))
                val input = DataInputStream(BufferedInputStream(it.inputStream))
                val reply = input.frame<Reply>(); require(reply.ok) { reply.error.take(160) }
                return block(reply,input)
            }
        } finally { sockets.remove(socket) }
    }
    @Synchronized fun state(): ConnectTimedPlayback {
        check(!closed)
        var channel=statusChannel
        var start=System.nanoTime()
        try {
            if(channel==null){
                val socket=ssl.socketFactory.createSocket() as SSLSocket
                sockets+=socket
                try{
                    check(!closed)
                    socket.restrict();socket.soTimeout=3000;socket.connect(InetSocketAddress(localAddress(invite.address),invite.port),4000);socket.startHandshake()
                    channel=StatusChannel(socket,DataInputStream(BufferedInputStream(socket.inputStream)),DataOutputStream(BufferedOutputStream(socket.outputStream)))
                    statusChannel=channel
                    start=System.nanoTime();channel.output.frame(Request(token=invite.token,peer=peer,name=name.take(80).ifBlank{"Device"},op="state"))
                }catch(e:Throwable){sockets.remove(socket);runCatching{socket.close()};throw e}
            }else{ start=System.nanoTime();channel.output.writeByte(1);channel.output.flush() }
            val reply=channel.input.frame<Reply>();require(reply.ok){reply.error.take(160)}
            val end=System.nanoTime()
            return ConnectTimedPlayback(requireNotNull(reply.state),end,(end-start)/1_000_000)
        }catch(e:Throwable){statusChannel=null;channel?.socket?.let{sockets.remove(it);runCatching{it.close()}};throw e}
    }
    fun catalog():List<ConnectTrack> { val result=ArrayList<ConnectTrack>();for(page in 0..39){val items=call("catalog",page=page){reply,_->reply.tracks};result+=items;if(items.size<256)break};return result.distinctBy{it.id}.take(10000) }
    /** Cache only, never imports automatically. Application explicitly decides whether to persist. */
    fun download(id: String, listening: Boolean, root: File, progress: (Long)->Unit = {}): ConnectDownload =
        call(if(listening)"listen" else "file",id) { reply,input ->
            val metadata = requireNotNull(reply.metadata)
            require(metadata.track.id == id)
            require(root.isDirectory || root.mkdirs())
            val file = File.createTempFile("connect-", "."+metadata.track.extension,root)
            try {
                val hash = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(CHUNK); var total = 0L
                file.outputStream().buffered().use { output ->
                    while(true) {
                        val size = input.readInt(); if(size == 0) break
                        require(size in 1..CHUNK); total += size; require(total <= CONNECT_MAX_FILE)
                        input.readFully(buffer,0,size); hash.update(buffer,0,size); output.write(buffer,0,size); progress(total)
                    }
                }
                require(total > 0)
                val remote = ByteArray(32); input.readFully(remote)
                val local = hash.digest(); require(MessageDigest.isEqual(local,remote)) {"File checksum mismatch"}
                ConnectDownload(file,metadata,local.hex())
            } catch (e: Throwable) { file.delete(); throw e }
        }
    fun leave() { runCatching { call("leave"){_,_->Unit} }; close() }
    override fun close() { closed = true; sockets.forEach { runCatching { it.close() } } }
}
