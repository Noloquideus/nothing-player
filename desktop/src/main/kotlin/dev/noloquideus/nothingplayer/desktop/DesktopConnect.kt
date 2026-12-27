package dev.noloquideus.nothingplayer.desktop

import dev.noloquideus.nothingplayer.connect.*
import dev.noloquideus.nothingplayer.dna.AudioDnaFeatures
import dev.noloquideus.nothingplayer.dna.AUDIO_DNA_ALGORITHM_VERSION
import java.io.File
import java.util.Base64
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.*
import kotlinx.serialization.json.Json
import kotlin.math.*

class DesktopConnect(private val store:LibraryStore,private val playback:DesktopPlayback,scope:CoroutineScope):AutoCloseable {
    private val guestAudio=DesktopConnectAudio{store.state.value.prefs.endpoint}
    val room=ConnectSession(scope,File(store.root,"connect-temp"),System.getenv("COMPUTERNAME")?.let{"Windows $it"}?:"Windows",guestAudio,::receive){playback.stop()}
    private val monitor=scope.launch{while(isActive){if(room.state.value.listening&&playback.state.value.playing)room.setListening(false);delay(75)}}
    private fun describe(track:DesktopTrack):ConnectTrack? {
        if(track.remote||track.radio||!File(track.address).isFile)return null
        val ext=File(track.address).extension.lowercase()
        if(ext !in TrackImport.extensions)return null
        return runCatching{ConnectTrack(connectTrackId(track.id+":"+track.address+":"+track.activeVariantId),track.title.take(512),track.artist.take(512),track.durationMs.coerceIn(0,604800000),ext,track.album.take(512))}.getOrNull()
    }
    fun provider(share:Boolean)=object:ConnectProvider{
        override fun playback():ConnectPlayback{
            val state=playback.state.value;val item=state.track?.let(::describe)
            val prefs=store.state.value.prefs
            val next=if(prefs.shuffle||prefs.repeat=="Track")null else state.queue.getOrNull(state.queue.indexOf(state.track?.id)+1)?.let(playback::queueTrack)?.let(::describe)
            return ConnectPlayback(item,item!=null&&state.playing,state.positionMs.coerceIn(0,604800000),prefs.speed.coerceIn(.5f,2f),next)
        }
        override fun catalog()=if(share)store.state.value.tracks.mapNotNull(::describe) else emptyList()
        override fun source(id:String,forListening:Boolean):ConnectSource?{
            if(!forListening&&!share)return null
            val track=(if(forListening)store.state.value.tracks+listOfNotNull(playback.state.value.track) else store.state.value.tracks).firstOrNull{describe(it)?.id==id}?:return null
            val item=describe(track)?:return null
            val file=File(track.address)
            val art=if(forListening)null else track.cover?.let(::File)?.takeIf{it.isFile&&it.length()<=2000000}?.readBytes()?.let{Base64.getEncoder().encodeToString(it)}
            val dna=if(forListening)null else track.dna?.takeIf{it.analysisVersion==AUDIO_DNA_ALGORITHM_VERSION&&track.measurementHash==TrackImport.hash(file)}?.let{
                runCatching{Json.encodeToString(AudioDnaFeatures.serializer(),it.copy(trackUri="",sourceHash=track.measurementHash!!))}.getOrNull()?.takeIf{it.length<=2000000}
            }
            return ConnectSource(ConnectMetadata(item,track.lyrics.take(250000),track.lrc.take(250000),art,dna)){file.inputStream()}
        }
    }
    private suspend fun receive(download:ConnectDownload):Boolean=withContext(Dispatchers.IO){
        val hash=TrackImport.hash(download.file);require(hash==download.sha256)
        if(store.state.value.tracks.any{!it.remote&&File(it.address).isFile&&runCatching{TrackImport.hash(File(it.address))==hash}.getOrDefault(false)})return@withContext false
        val folder=File(store.root,"connect-library/"+UUID.randomUUID()).apply{mkdirs()}
        val file=File(folder,"audio."+download.metadata.track.extension)
        var committed=false
        try{
            download.file.copyTo(file);require(TrackImport.hash(file)==hash)
            val m=download.metadata
            if(m.lyrics.isNotBlank())File(folder,"audio.txt").writeText(m.lyrics)
            if(m.lrc.isNotBlank())File(folder,"audio.lrc").writeText(m.lrc)
            m.artworkBase64?.let{raw->runCatching{Base64.getDecoder().decode(raw)}.getOrNull()?.takeIf{it.size<=2000000}?.let{File(folder,"cover.jpg").writeBytes(it)}}
            val probe=TrackImport.probe(file,store)
            val incoming=m.dnaJson?.let{raw->runCatching{Json.decodeFromString(AudioDnaFeatures.serializer(),raw)}.getOrNull()}
                ?.takeIf{it.sourceHash==hash&&it.analysisVersion==AUDIO_DNA_ALGORITHM_VERSION&&it.bpm in 0..400&&listOf(it.energy,it.bass,it.brightness,it.warmth,it.dynamic,it.rhythmic,it.atmospheric).all{v->v in 0..100}}
            store.update{lib->
                if(lib.tracks.any{!it.remote&&File(it.address).isFile&&runCatching{TrackImport.hash(File(it.address))==hash}.getOrDefault(false)})lib
                else{committed=true;lib.copy(tracks=lib.tracks+probe.copy(title=m.track.title.ifBlank{probe.title},artist=m.track.artist.ifBlank{probe.artist},album=m.track.album.ifBlank{probe.album},
                    dna=incoming?.copy(trackUri=probe.id,sourceHash=hash),measurementHash=hash.takeIf{incoming!=null},lufs=incoming?.integratedLufsMeasured,truePeak=incoming?.truePeakDbtpMeasured))}
            }
            committed
        }finally{if(!committed)folder.deleteRecursively()}
    }
    override fun close(){monitor.cancel();room.close();guestAudio.close()}
}

/** Separate temporary playback output: no remote filenames, permanent tracks or listening stats. */
internal class DesktopConnectAudio(private val endpoint:()->String):ConnectAudio,AutoCloseable{
    private val worker=Executors.newSingleThreadExecutor{Thread(it,"connect-wasapi").apply{isDaemon=true}}
    private val generation=AtomicLong()
    @Volatile private var decoder:PcmDecoder?=null
    @Volatile private var file:File?=null
    @Volatile private var playing=false
    @Volatile private var ready=false
    @Volatile private var position=0L
    @Volatile private var rate=1f
    @Volatile private var volume=.7f
    override fun load(download:ConnectDownload,positionMs:Long){stop();file=download.file;restart(positionMs)}
    private fun restart(offset:Long){
        val source=file?:return
        val token=generation.incrementAndGet()
        decoder?.close();ready=false;position=offset
        worker.execute{
            if(token!=generation.get())return@execute
            try {
                PcmDecoder(source.absolutePath,offset).use{input->
                    if(token!=generation.get())return@execute
                    decoder=input
                    WindowsAudio.open(endpoint()).use{sink->
                        if(token!=generation.get())return@execute
                        ready=true
                        var consumed=0.0
                        var paused=false
                        var fraction=0.0
                        while(token==generation.get()){
                            if(!playing){if(!paused){sink.pause(true);paused=true};Thread.sleep(15);continue}
                            if(paused){sink.pause(false);paused=false}
                            val pcm=input.read(960)?:break
                            if(token!=generation.get())break
                            val step=rate.toDouble().coerceIn(.5,2.0)
                            val frames=pcm.size/2
                            val resampled=FloatArray((ceil(frames/step).toInt()+2)*2)
                            var n=0
                            while(fraction<frames){
                                val i=fraction.toInt();val next=(i+1).coerceAtMost(frames-1);val f=(fraction-i).toFloat()
                                for(ch in 0..1)resampled[n++]=((pcm[i*2+ch]*(1-f)+pcm[next*2+ch]*f)*volume).coerceIn(-1f,1f)
                                fraction+=step
                            }
                            fraction-=frames;consumed+=frames
                            if(n>0)sink.write(resampled,n)
                            position=(offset+(consumed-sink.padding()*step).coerceAtLeast(0.0)*1000/48000).toLong()
                        }
                    }
                }
            }catch(_:Exception){}finally{if(token==generation.get()){ready=false;decoder=null}}
        }
    }
    override fun positionMs()=position
    override fun isReady()=ready
    override fun seek(positionMs:Long){restart(positionMs)}
    override fun setPlaying(playing:Boolean){this.playing=playing}
    override fun setRate(rate:Float){this.rate=rate}
    override fun setVolume(volume:Float){this.volume=volume}
    override fun stop(){generation.incrementAndGet();playing=false;ready=false;decoder?.close();decoder=null;file=null}
    override fun close(){stop();worker.shutdownNow()}
}
