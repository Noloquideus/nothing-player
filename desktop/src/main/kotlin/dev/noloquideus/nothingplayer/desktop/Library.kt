package dev.noloquideus.nothingplayer.desktop

import dev.noloquideus.nothingplayer.data.EmbeddedLyricsReader
import dev.noloquideus.nothingplayer.data.LibraryDoctorPolicy
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsCodec
import dev.noloquideus.nothingplayer.lyrics.LrcParser
import dev.noloquideus.nothingplayer.remote.ImportedPlaylist
import dev.noloquideus.nothingplayer.dna.AudioDnaFeatures
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.time.LocalDate

@Serializable data class DesktopAudioVariant(val id:String=UUID.randomUUID().toString(),val label:String,val address:String,val durationMs:Long,val hash:String)

@Serializable
data class DesktopTrack(
    val id:String, val address:String, val title:String, val artist:String="", val album:String="",
    val durationMs:Long=0, val cover:String?=null, val lyrics:String="", val lrc:String="", val genre:String="",
    val remote:Boolean=false, val radio:Boolean=false, val totalPlayedMs:Long=0, val playCount:Int=0,
    val lufs:Float?=null, val truePeak:Float?=null, val measurementHash:String?=null,
    val eq:String?=null,val variants:List<DesktopAudioVariant> = emptyList(),val activeVariantId:String?=null, val crossfadeOverride:Long?=null,val progressOverride:String?=null,val glyphMode:String?=null,val glyphIntensity:Float?=null,val dna:AudioDnaFeatures?=null, val addedAt:Long=System.currentTimeMillis()
) {
    fun core(): Track = Track(id,title,artist,durationMs,isAvailable=remote||File(address).isFile,
        lyrics=lyrics,lyricsLrc=lrc,localFilePath=address,playCount=playCount,totalPlayedMs=totalPlayedMs)
}

@Serializable data class PlaylistOverride(val eq:String?=null,val crossfadeMs:Long?=null,val progress:String?=null,val glyphMode:String?=null,val glyphIntensity:Float?=null){
    fun applyTo(t:DesktopTrack)=t.copy(eq=eq?:t.eq,crossfadeOverride=crossfadeMs?:t.crossfadeOverride,progressOverride=progress?:t.progressOverride,glyphMode=glyphMode?:t.glyphMode,glyphIntensity=glyphIntensity?:t.glyphIntensity)
}
@Serializable data class DesktopPlaylist(val id:String=UUID.randomUUID().toString(),val name:String,val tracks:List<String> = emptyList(),val cover:String?=null,val overrides:Map<String,PlaylistOverride> = emptyMap())
@Serializable data class EqPreset(val name:String,val value:String)
@Serializable data class ListeningDay(val date:String,val id:String,val milliseconds:Long,val starts:Int)
@Serializable data class DesktopDeviceProfile(val endpoint:String,val name:String,val eq:String,val strength:Float=1f,val id:String=UUID.randomUUID().toString(),val frequencies:List<Float> = emptyList(),val response:List<Float> = emptyList(),val source:String="USER")
@Serializable data class DesktopTheme(val name:String,val accent:Int,val background:Int,val panel:Int,val progressStyle:String,val reactionMode:String,val intensity:Float,val liveCover:Boolean,val coverLighting:Boolean,val motion:Boolean,val design:DesktopDesign=DesktopDesign())
@Serializable data class DesktopPrefs(
    val eq:String=EqualizerSettingsCodec.encode(EqualizerSettings()),val volume:Float=.7f,
    val endpoint:String="",val repeat:String="Off",val shuffle:Boolean=false,val crossfadeMs:Long=0,
    val smartGain:Boolean=false,val smartGainMode:String="TRACK",val smartHeadroom:Boolean=true,val smartTarget:Float=-14f,val progressStyle:String="WAVEFORM",
    val reactionMode:String="PLAYED",val reactionIntensity:Float=1f,val accent:Int=0xffff101b.toInt(),
    val liveCover:Boolean=true,val coverLighting:Boolean=true,val motion:Boolean=true,val language:String="EN",
    val background:Int=0xff080808.toInt(),val panel:Int=0xff181818.toInt(),val themes:List<DesktopTheme> = emptyList(),val speed:Float=1f,val pitch:Float=0f,val correctionEnabled:Boolean=false,val activeDeviceProfile:String?=null,val deviceProfiles:List<DesktopDeviceProfile> = emptyList(),
    val resumeAfterRestart:Boolean=false,val trayOnClose:Boolean=false,val lastWasPlaying:Boolean=false,val autoBackupFolder:String?=null,val autoBackupEnabled:Boolean=false,val lastAutoBackupDay:String?=null,val design:DesktopDesign=DesktopDesign(),val savedColors:List<Int> = emptyList(),val crossfadeCurve:String="EQUAL_POWER",val progressSegment:String="DOT",val progressColor:Int=0xffff101b.toInt(),val liveCoverStyle:String="PULSE",val liveCoverSensitivity:Float=1f,val liveCoverColor:Int=0xffff263d.toInt(),val syncCover:Boolean=true,val glyphMode:String="BEAT",val glyphIntensity:Float=.75f,val glyphPresetId:String?=null,val glyphPhoneProfile:String="PHONE_4A_PRO",val glyphPresets:List<dev.noloquideus.nothingplayer.glyph.CustomGlyphPreset> = emptyList(),val motionSettings:MotionSettings=MotionSettings(),val recognitionStyle:String="MATRIX",val firPath:String?=null,val presets:List<EqPreset> = emptyList(),val lastTrack:String?=null,val lastPosition:Long=0,
    val librarySort:String="Title",val libraryScrollPositions:Map<String,DesktopScrollBookmark> = emptyMap(),val browserBridgeEnabled:Boolean=false
)
@Serializable data class DesktopLibrary(val schema:Int=1,val tracks:List<DesktopTrack> = emptyList(),
    val playlists:List<DesktopPlaylist> = emptyList(),val artistCovers:Map<String,String> = emptyMap(),val prefs:DesktopPrefs=DesktopPrefs(),
    val history:List<ListeningDay> = emptyList(),val imported:List<ImportedPlaylist> = emptyList())

class LibraryStore(val root:File = File(System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"),"NothingPlayer")) : AutoCloseable {
    val json=Json { ignoreUnknownKeys=true; encodeDefaults=true; prettyPrint=true }
    private val file=File(root,"library.json")
    private val saver=java.util.concurrent.Executors.newSingleThreadScheduledExecutor{Thread(it,"library-preferences").apply{isDaemon=true}}
    private var pending:java.util.concurrent.ScheduledFuture<*>?=null
    private val _state=MutableStateFlow(load())
    val state=_state.asStateFlow()
    val covers=File(root,"covers").apply { mkdirs() }
    private fun load():DesktopLibrary {
        if(!file.isFile) return DesktopLibrary()
        return json.decodeFromString<DesktopLibrary>(file.readText()).also { require(it.schema==1) }
    }
    @Synchronized fun update(transform:(DesktopLibrary)->DesktopLibrary) {
        val next=transform(_state.value); if(next==_state.value)return
        pending?.cancel(false);pending=null
        persist(next)
        _state.value=next
    }
    private fun persist(next:DesktopLibrary){
        root.mkdirs()
        val tmp=Files.createTempFile(root.toPath(),"library-",".tmp").toFile()
        try {
            tmp.writeText(json.encodeToString(DesktopLibrary.serializer(),next))
            try { Files.move(tmp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE) }
            catch(_:java.nio.file.AtomicMoveNotSupportedException){ Files.move(tmp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING) }

        } finally { if(tmp.exists())tmp.delete() }
    }
    @Synchronized fun prefs(transform:(DesktopPrefs)->DesktopPrefs) {
        val next=_state.value.let{it.copy(prefs=transform(it.prefs))}
        if(next==_state.value)return
        _state.value=next
        pending?.cancel(false)
        pending=saver.schedule({synchronized(this){persist(_state.value);pending=null}},250,java.util.concurrent.TimeUnit.MILLISECONDS)
    }
    @Synchronized override fun close(){
        pending?.cancel(false);pending=null
        try{persist(_state.value)}finally{saver.shutdown()}
    }
    fun edit(track:DesktopTrack)=update { lib -> lib.copy(tracks=lib.tracks.map {
        // A metadata editor can remain open while the player records listening
        // time. Never overwrite newer counters with an earlier editor snapshot.
        if(it.id==track.id)track.copy(totalPlayedMs=it.totalPlayedMs,playCount=it.playCount,addedAt=it.addedAt) else it
    }) }
    fun add(tracks:List<DesktopTrack>)=update { lib -> lib.copy(tracks=(lib.tracks+tracks).distinctBy{if(it.remote)it.address else it.address.lowercase(Locale.ROOT)}) }
    fun remove(id:String)=update { lib -> lib.copy(tracks=lib.tracks.filterNot{it.id==id},playlists=lib.playlists.map { it.copy(tracks=it.tracks.filterNot{t->t==id},overrides=it.overrides-id) }) }
    fun record(id:String,ms:Long,started:Boolean) {
        if(ms<=0 && !started)return
        update { lib ->
            val day=LocalDate.now().toString()
            val old=lib.history.firstOrNull{it.date==day&&it.id==id}
            val row=ListeningDay(day,id,(old?.milliseconds?:0)+ms,(old?.starts?:0)+if(started)1 else 0)
            lib.copy(tracks=lib.tracks.map { if(it.id==id)it.copy(totalPlayedMs=it.totalPlayedMs+ms,playCount=it.playCount+if(started)1 else 0) else it },
                history=lib.history.filterNot{it.date==day&&it.id==id}+row)
        }
    }
    fun export(file:File) { file.writeText(json.encodeToString(DesktopLibrary.serializer(),_state.value)) }
    fun importManifest(file:File) {
        val incoming=json.decodeFromString<DesktopLibrary>(file.readText())
        require(incoming.schema==1)
        update { local -> local.copy(tracks=(local.tracks+incoming.tracks).distinctBy{if(it.remote)it.address else it.address.lowercase(Locale.ROOT)},
            playlists=(local.playlists+incoming.playlists).distinctBy{it.id}) }
    }
}

object TrackImport {
    val extensions=setOf("mp3","flac","wav","ogg","opus","m4a","aac","aiff","wma","ape","alac","mka","mp4")
    fun files(selected:List<File>):List<File> = selected.asSequence().flatMap { if(it.isDirectory)it.walkTopDown().maxDepth(20).filter(File::isFile) else sequenceOf(it) }
        .filter { it.extension.lowercase() in extensions }.map { it.canonicalFile }.distinct().take(20000).toList()
    fun probe(file:File,store:LibraryStore):DesktopTrack {
        val path=file.canonicalPath
        val info=Json.parseToJsonElement(DesktopRuntime.run("ffprobe",listOf("-v","error","-show_format","-show_streams","-of","json",path))).jsonObject
        val format=info["format"]?.jsonObject
        val streams=info["streams"]?.jsonArray.orEmpty()
        require(streams.any{it.jsonObject["codec_type"]?.jsonPrimitive?.contentOrNull=="audio"}){"No audio stream"}
        val tags=format?.get("tags")?.jsonObject.orEmpty().mapKeys{it.key.lowercase()}
        fun tag(name:String)=tags[name]?.jsonPrimitive?.contentOrNull.orEmpty()
        val id=UUID.randomUUID().toString()
        val embedded=if(file.extension.equals("mp3",true))runCatching{file.inputStream().use{EmbeddedLyricsReader.read(it)}}.getOrNull() else null
        val lrc=sequenceOf(File(file.parentFile,file.nameWithoutExtension+".lrc"),File(file.parentFile,"lyrics.lrc")).firstOrNull(File::isFile)?.readTextSafe()?:embedded?.lrc.orEmpty()
        val plain=sequenceOf(File(file.parentFile,file.nameWithoutExtension+".txt"),File(file.parentFile,"lyrics.txt")).firstOrNull(File::isFile)?.readTextSafe()?:embedded?.plain.orEmpty().ifBlank{tag("lyrics")}
        val cover=File(store.covers,id+".jpg")
        val hasArt=streams.any{it.jsonObject["disposition"]?.jsonObject?.get("attached_pic")?.jsonPrimitive?.intOrNull==1}
        if(hasArt)runCatching{DesktopRuntime.run("ffmpeg",listOf("-nostdin","-v","error","-y","-i",path,"-map","0:v:0","-frames:v","1","-vf","scale=900:900:force_original_aspect_ratio=decrease",cover.absolutePath))}
        if(!cover.isFile) {
            val sidecar=sequenceOf(file.nameWithoutExtension+".jpg",file.nameWithoutExtension+".png",file.nameWithoutExtension+".webp","cover.jpg","cover.png","cover.webp","folder.jpg","folder.png").map{File(file.parentFile,it)}.firstOrNull(File::isFile)
            if(sidecar!=null && sidecar.length()<=20_000_000)runCatching{sidecar.copyTo(cover)}
        }
        val duration=(format?.get("duration")?.jsonPrimitive?.doubleOrNull?:0.0).coerceAtLeast(0.0)
        return DesktopTrack(id,path,tag("title").ifBlank{file.nameWithoutExtension},tag("artist"),tag("album"),
            (duration*1000).toLong(),cover.takeIf(File::isFile)?.absolutePath,plain,lrc,tag("genre"))
    }
    private fun File.readTextSafe()=takeIf{length()<=2_000_000}?.readText().orEmpty()
    fun playlist(file:File):List<File> = file.readLines().filter{it.isNotBlank()&&!it.startsWith("#")}
        .filterNot{it.startsWith("http://")||it.startsWith("https://")}.map { entry-> File(entry).let{if(it.isAbsolute)it else File(file.parentFile,entry)} }.filter(File::isFile)
    fun hash(file:File):String {
        val digest=MessageDigest.getInstance("SHA-256")
        file.inputStream().use{input->val buffer=ByteArray(65536);while(true){val n=input.read(buffer);if(n<0)break;digest.update(buffer,0,n)}}
        return digest.digest().joinToString(""){ "%02x".format(it) }
    }
    fun doctor(tracks:List<DesktopTrack>):List<LibraryDoctorPolicy.Probe> = tracks.filterNot{it.remote}.map { track ->
        val file=File(track.address)
        val hash=if(file.isFile)runCatching{hash(file)}.getOrNull() else null
        LibraryDoctorPolicy.Probe(track.core(),when{!file.exists()->LibraryDoctorPolicy.AudioStatus.INACCESSIBLE;hash==null->LibraryDoctorPolicy.AudioStatus.UNREADABLE;else->LibraryDoctorPolicy.AudioStatus.READABLE},hash,file.length(),file.absolutePath)
    }
}
