package dev.noloquideus.nothingplayer.desktop

import com.sun.net.httpserver.HttpServer
import dev.noloquideus.nothingplayer.data.ArtworkLookup
import dev.noloquideus.nothingplayer.download.AuthorizedAudioDownloader
import dev.noloquideus.nothingplayer.equalizer.NativeLibraryLoader
import dev.noloquideus.nothingplayer.remote.*
import dev.noloquideus.nothingplayer.recognition.SignalQuality
import dev.noloquideus.nothingplayer.recognition.SignalQualityAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.TargetDataLine

object WindowsSecrets {
    private val loaded by lazy { DesktopRuntime.initialize(); NativeLibraryLoader.load("nothing_windows_audio");true }
    fun protect(value:ByteArray):ByteArray { check(loaded);return nativeProtect(value,false) }
    fun unprotect(value:ByteArray):ByteArray { check(loaded);return nativeProtect(value,true) }
    private external fun nativeProtect(bytes:ByteArray,decrypt:Boolean):ByteArray
}

class DesktopAccountStore(private val root:File):RemoteAccountStore {
    override val deviceLabel="Windows"
    private val store=File(root,"remote-accounts.dpapi")
    private val json=Json{ignoreUnknownKeys=true}
    override fun load():List<RemoteAccount> {
        if(!store.isFile)return emptyList()
        val raw=WindowsSecrets.unprotect(store.readBytes())
        return try{json.decodeFromString<List<RemoteAccount>>(raw.toString(Charsets.UTF_8))}finally{raw.fill(0)}
    }
    override fun save(accounts:List<RemoteAccount>){
        root.mkdirs()
        val raw=json.encodeToString(kotlinx.serialization.builtins.ListSerializer(RemoteAccount.serializer()),accounts).toByteArray()
        val encrypted=try{WindowsSecrets.protect(raw)}finally{raw.fill(0)}
        val temp=Files.createTempFile(root.toPath(),"accounts-",".tmp").toFile()
        try{
            temp.writeBytes(encrypted)
            try{Files.move(temp.toPath(),store.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE)}
            catch(_:java.nio.file.AtomicMoveNotSupportedException){Files.move(temp.toPath(),store.toPath(),StandardCopyOption.REPLACE_EXISTING)}
        }finally{if(temp.exists())temp.delete()}
    }
    override fun deviceId():String {
        val file=File(root,"desktop-device-id")
        if(file.isFile)return file.readText().trim()
        return UUID.randomUUID().toString().also{root.mkdirs();file.writeText(it)}
    }
}

/** Loopback transport keeps service credentials out of FFmpeg command lines and disk. */
internal class RemoteTransport(url:String, account:RemoteAccount?):AutoCloseable {
    private val target=url.toHttpUrlOrNull()?:throw IOException("Invalid media URL")
    private val executor=Executors.newCachedThreadPool{Thread(it,"media-proxy").apply{isDaemon=true}}
    private val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
    private val token="/"+UUID.randomUUID().toString()
    private val client=OkHttpClient.Builder().connectTimeout(15,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS).build()
    val address:String get()="http://127.0.0.1:"+server.address.port+token
    init {
        require(target.scheme in setOf("https","http"))
        server.executor=executor
        server.createContext(token){exchange->
            try {
                if(exchange.requestURI.path!=token||exchange.requestMethod !in listOf("GET","HEAD")){exchange.sendResponseHeaders(404,-1);return@createContext}
                val builder=Request.Builder().url(target).method(exchange.requestMethod,null)
                exchange.requestHeaders.getFirst("Range")?.let{builder.header("Range",it)}
                if(account?.service==RemoteService.WEBDAV&&account.serverUrl.toHttpUrlOrNull()?.host==target.host)
                    builder.header("Authorization",Credentials.basic(account.username,account.secret))
                client.newCall(builder.build()).execute().use{response->
                    for(name in listOf("Content-Type","Content-Range","Accept-Ranges"))response.header(name)?.let{exchange.responseHeaders.set(name,it)}
                    val body=response.body
                    if(exchange.requestMethod=="HEAD"){exchange.sendResponseHeaders(response.code,-1)}
                    else {
                        val len=body?.contentLength()?:-1L
                        exchange.sendResponseHeaders(response.code,if(len>0)len else 0)
                        body?.byteStream()?.use{it.copyTo(exchange.responseBody,65536)}
                    }
                }
            }catch(_:Exception){runCatching{exchange.sendResponseHeaders(502,-1)}}finally{exchange.close()}
        }
        server.start()
    }
    override fun close(){server.stop(0);client.dispatcher.cancelAll();client.connectionPool.evictAll();executor.shutdownNow()}
}

object MetadataServices {
    private val client=OkHttpClient.Builder().callTimeout(25,TimeUnit.SECONDS).build()
    suspend fun lyrics(track:DesktopTrack):DesktopTrack=withContext(Dispatchers.IO){
        val url="https://lrclib.net/api/get".toHttpUrl().newBuilder()
            .addQueryParameter("artist_name",track.artist).addQueryParameter("track_name",track.title)
            .apply{if(track.album.isNotBlank())addQueryParameter("album_name",track.album);if(track.durationMs>0)addQueryParameter("duration",(track.durationMs/1000).toString())}.build()
        client.newCall(Request.Builder().url(url).header("User-Agent","NothingPlayerDesktop/0.1").build()).execute().use{r->
            if(!r.isSuccessful)throw IOException("Lyrics not found (HTTP "+r.code+")")
            val obj=Json.parseToJsonElement(r.body?.string().orEmpty()).jsonObject
            track.copy(lyrics=obj["plainLyrics"]?.jsonPrimitive?.contentOrNull.orEmpty(),lrc=obj["syncedLyrics"]?.jsonPrimitive?.contentOrNull.orEmpty())
        }
    }
    suspend fun artwork(track:DesktopTrack,store:LibraryStore):DesktopTrack=withContext(Dispatchers.IO){
        val bytes=ArtworkLookup().find(track.artist,track.title)?:throw IOException("No matching cover found")
        require(bytes.size<=20_000_000)
        val f=File(store.covers,track.id+".jpg");f.writeBytes(bytes);track.copy(cover=f.absolutePath)
    }
    fun measure(track:DesktopTrack):DesktopTrack{
        require(!track.remote&&File(track.address).isFile){"Audio DNA needs a local file"}
        val file=File(track.address);val before=TrackImport.hash(file)
        val info=Json.parseToJsonElement(DesktopRuntime.run("ffprobe",listOf("-v","error","-select_streams","a:0","-show_streams","-of","json",file.absolutePath))).jsonObject
        val stream=info["streams"]!!.jsonArray.first().jsonObject
        val rate=stream["sample_rate"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()?.coerceIn(8000,192000)?:48000
        val channels=stream["channels"]?.jsonPrimitive?.intOrNull?.coerceIn(1,8)?:2
        val features=dev.noloquideus.nothingplayer.dna.AudioDnaAccumulator().use { accumulator ->
            PcmDecoder(file.absolutePath,0,rate,channels=channels).use{decoder->
                val frame=FloatArray(channels)
                while(true){
                    if(Thread.currentThread().isInterrupted)throw InterruptedException()
                    val pcm=decoder.read(4096)?:break
                    for(i in pcm.indices step channels){pcm.copyInto(frame,0,i,i+channels);accumulator.acceptFrame(frame,rate)}
                }
            }
            accumulator.finish(track.id,before)
        }
        require(before==TrackImport.hash(file)){"File changed during scan"}
        return track.copy(dna=features,lufs=features.integratedLufsMeasured,truePeak=features.truePeakDbtpMeasured,measurementHash=before)
    }
    suspend fun download(service:RemoteMusicClient,remote:RemoteTrack,store:LibraryStore,progress:(Int?)->Unit):DesktopTrack=withContext(Dispatchers.IO){
        require(remote.downloadAllowed){"This source has not authorized download"}
        val grant=service.authorizedDownload(remote.accountId,remote.id)
        val dir=File(store.root,"downloads/"+UUID.randomUUID());dir.mkdirs()
        val audio=AuthorizedAudioDownloader().download(grant.downloadUrl,dir,progress)
        TrackImport.probe(audio,store).copy(title=grant.title.ifBlank{remote.title},artist=grant.artist.ifBlank{remote.artist})
    }
    data class LyricsCandidate(val id:String,val title:String,val artist:String,val durationMs:Long,val plain:String,val lrc:String)
    suspend fun searchLyrics(query:String):List<LyricsCandidate> = withContext(Dispatchers.IO){
        require(query.isNotBlank())
        val url="https://lrclib.net/api/search".toHttpUrl().newBuilder().addQueryParameter("q",query).build()
        client.newCall(Request.Builder().url(url).header("User-Agent","NothingPlayerDesktop").build()).execute().use{r->
            require(r.isSuccessful){"LRCLIB HTTP "+r.code}
            val body=r.body?:error("Empty response");require(!body.source().request(4_000_001)){"Response too large"}
            Json.parseToJsonElement(body.source().readUtf8()).jsonArray.mapNotNull{v->val j=v as? JsonObject?:return@mapNotNull null
                val id=j["id"]?.jsonPrimitive?.contentOrNull?:return@mapNotNull null
                LyricsCandidate(id,j["trackName"]?.jsonPrimitive?.contentOrNull.orEmpty(),j["artistName"]?.jsonPrimitive?.contentOrNull.orEmpty(),(j["duration"]?.jsonPrimitive?.doubleOrNull?.times(1000))?.toLong()?:0,j["plainLyrics"]?.jsonPrimitive?.contentOrNull.orEmpty(),j["syncedLyrics"]?.jsonPrimitive?.contentOrNull.orEmpty())
            }.distinctBy{it.id}
        }
    }
    data class MusicMetadata(val title:String,val artist:String,val album:String,val durationMs:Long,val artwork:String?)
    suspend fun searchMetadata(query:String):List<MusicMetadata> = withContext(Dispatchers.IO){
        require(query.isNotBlank())
        val url="https://itunes.apple.com/search".toHttpUrl().newBuilder().addQueryParameter("term",query).addQueryParameter("entity","song").addQueryParameter("limit","30").build()
        client.newCall(Request.Builder().url(url).build()).execute().use{r->
            require(r.isSuccessful){"Metadata search failed"}
            val body=r.body?:error("Empty response")
            require(!body.source().request(2_000_001)){"Metadata response too large"}
            Json.parseToJsonElement(body.source().readUtf8()).jsonObject["results"]?.jsonArray.orEmpty().mapNotNull{element->
                val obj=element as? JsonObject?:return@mapNotNull null
                val title=obj["trackName"]?.jsonPrimitive?.contentOrNull?.takeIf{it.isNotBlank()}?:return@mapNotNull null
                MusicMetadata(title,obj["artistName"]?.jsonPrimitive?.contentOrNull.orEmpty(),obj["collectionName"]?.jsonPrimitive?.contentOrNull.orEmpty(),obj["trackTimeMillis"]?.jsonPrimitive?.longOrNull?:0,obj["artworkUrl100"]?.jsonPrimitive?.contentOrNull)
            }
        }
    }
    suspend fun directAudio(url:String,store:LibraryStore,progress:(Int?)->Unit):DesktopTrack=withContext(Dispatchers.IO){
        val directory=File(store.root,"downloads/"+UUID.randomUUID()).apply{mkdirs()}
        val file=AuthorizedAudioDownloader().download(url,directory,progress)
        TrackImport.probe(file,store)
    }
    /** A new authorized audio file is retained only after the variant is saved. */
    suspend fun directAudioVariant(url: String, trackId: String, store: LibraryStore, progress: (Int?) -> Unit): DesktopTrack =
        directAudioVariant(url, trackId, store, progress) { source, directory, report ->
            AuthorizedAudioDownloader().download(source, directory, report)
        }

    internal suspend fun directAudioVariant(
        url: String, trackId: String, store: LibraryStore, progress: (Int?) -> Unit,
        download: suspend (String, File, (Int?) -> Unit) -> File,
    ): DesktopTrack = withContext(Dispatchers.IO) {
        val directory = File(store.root, "downloads/" + UUID.randomUUID()).apply { mkdirs() }
        var committed = false
        try {
            val file = download(url, directory, progress)
            val latest = store.state.value.tracks.firstOrNull { it.id == trackId } ?: error("Track no longer exists")
            val updated = AudioVariants.add(latest, file, store)
            store.edit(updated)
            committed = true
            updated
        } finally {
            if (!committed) directory.deleteRecursively()
        }
    }
    data class Recognition(val title:String,val artist:String,val score:Double)
    fun captureAndIdentify(key:String,seconds:Int=8,onLevel:(Float,Float)->Unit={_,_->},onMatching:()->Unit={}):List<Recognition> {
        require(key.isNotBlank()){"Enter your AcoustID API client key"}
        val format=AudioFormat(16000f,16,1,true,false)
        val line=AudioSystem.getTargetDataLine(format)
        val bytes=ByteArray(16000*2*seconds.coerceIn(5,12))
        val f=File.createTempFile("nothing-recognition-",".wav")
        try{
            line.open(format);line.start()
            var at=0
            while(at<bytes.size){if(Thread.currentThread().isInterrupted)throw InterruptedException();val n=line.read(bytes,at,minOf(3200,bytes.size-at));if(n<=0)break;var energy=0.0;for(i in at until at+n-1 step 2){val v=(((bytes[i].toInt() and 255) or (bytes[i+1].toInt() shl 8)).toShort()/32768.0);energy+=v*v};at+=n;onLevel(kotlin.math.sqrt(energy/(n/2).coerceAtLeast(1)).toFloat().times(8).coerceIn(0f,1f),at.toFloat()/bytes.size)}
            line.stop();line.close()
            val samples=ShortArray(at/2){i->((bytes[i*2].toInt() and 255) or (bytes[i*2+1].toInt() shl 8)).toShort()}
            require(SignalQualityAnalyzer.classify(samples) !in setOf(SignalQuality.NO_SIGNAL,SignalQuality.TOO_SHORT)){"Microphone signal is too quiet or short"}
            AudioInputStream(bytes.inputStream(),format,at/2L).use{AudioSystem.write(it,AudioFileFormat.Type.WAVE,f)}
            onMatching()
            val fingerprint=DesktopRuntime.run("ffmpeg",listOf("-v","error","-i",f.absolutePath,"-f","chromaprint","-fp_format","base64","pipe:1")).trim()
            require(fingerprint.isNotBlank()){"No fingerprint"}
            val body=FormBody.Builder().add("client",key).add("duration",(at/32000).toString()).add("fingerprint",fingerprint).add("meta","recordings").build()
            return client.newCall(Request.Builder().url("https://api.acoustid.org/v2/lookup").post(body).build()).execute().use{r->
                if(!r.isSuccessful)throw IOException("Recognition service HTTP "+r.code)
                val root=Json.parseToJsonElement(r.body?.string().orEmpty()).jsonObject
                root["results"]?.jsonArray.orEmpty().flatMap{result->
                    val obj=result.jsonObject;val score=obj["score"]?.jsonPrimitive?.doubleOrNull?:0.0
                    obj["recordings"]?.jsonArray.orEmpty().map{rec->
                        val m=rec.jsonObject
                        Recognition(m["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            m["artists"]?.jsonArray.orEmpty().joinToString(", "){it.jsonObject["name"]?.jsonPrimitive?.contentOrNull.orEmpty()},score)
                    }
                }.filter{it.title.isNotBlank()}.sortedByDescending{it.score}.distinctBy{it.title to it.artist}.take(15)
            }
        }finally{runCatching{line.close()};f.delete()}
    }
}
