package dev.noloquideus.nothingplayer.connect

import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.data.audioLocationUri
import dev.noloquideus.nothingplayer.dna.AudioDnaEntity
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.dna.toFeatures
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import java.io.File
import java.util.Base64
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.Json

class AndroidConnect(private val context: Context, scope: CoroutineScope, repo: TrackRepository,
                     private val playback: PlaybackConnection, dna: AudioDnaRepository) : AutoCloseable {
    private val app=context.applicationContext
    @Volatile private var tracks=emptyList<Track>()
    @Volatile private var profiles=emptyMap<String,AudioDnaEntity>()
    private val jobs=listOf(scope.launch { repo.tracks.collect { tracks=it } },scope.launch { dna.allProfiles.collect { profiles=it.associateBy { p->p.trackUri } } })
    val room=ConnectSession(scope,File(app.cacheDir,"connect-temp"),android.os.Build.MODEL,AndroidConnectAudio(app),repo::importConnect) { playback.controller.value?.pause() }
    val hotspot=ConnectHotspot(app)
    private val foregroundJob=scope.launch{
        room.state.map{it.invitation!=null||it.joined||it.working}.distinctUntilChanged().collect{active->
            if(active){ConnectKeepAliveService.disconnect={room.leave();hotspot.close()};runCatching{ConnectKeepAliveService.start(app)}}
            else{ConnectKeepAliveService.disconnect=null;ConnectKeepAliveService.stop(app)}
        }
    }
    @Volatile private var precise=ConnectPlayback()
    @Volatile private var sampleNanos=0L
    private val clockJob=scope.launch {
        while(isActive){
            if(room.state.value.invitation!=null){
                val controller=playback.controller.value
                val current=(tracks+playback.queueTracks.value).firstOrNull{it.uri==controller?.currentMediaItem?.mediaId}
                val nextId=controller?.nextMediaItemIndex?.takeIf{it>=0&&it<controller.mediaItemCount}?.let{controller.getMediaItemAt(it).mediaId}
                val next=(tracks+playback.queueTracks.value).firstOrNull{it.uri==nextId}
                precise=ConnectPlayback(current?.let(::describe),current!=null&&controller?.isPlaying==true,controller?.currentPosition?.coerceIn(0,604800000)?:0L,controller?.playbackParameters?.speed?.coerceIn(.5f,2f)?:1f,next?.let(::describe))
                sampleNanos=System.nanoTime()
            }
            if(room.state.value.listening&&playback.state.value.isPlaying)room.setListening(false)
            delay(65)
        }
    }
    fun provider(shareLibrary: Boolean): ConnectProvider = object:ConnectProvider{
        override fun playback():ConnectPlayback {
            val snapshot=precise
            val elapsed=(System.nanoTime()-sampleNanos).coerceIn(0,200_000_000)/1_000_000
            return if(snapshot.playing)snapshot.copy(positionMs=(snapshot.positionMs+(elapsed*snapshot.speed).toLong()).coerceAtMost(snapshot.track?.durationMs?.takeIf{it>0}?:604800000)) else snapshot
        }
        override fun catalog()=if(shareLibrary)tracks.mapNotNull(::describe) else emptyList()
        override fun source(id:String,forListening:Boolean):ConnectSource?{
            if(!forListening&&!shareLibrary)return null
            val track=(if(forListening)tracks+playback.queueTracks.value else tracks).firstOrNull{describe(it)?.id==id}?:return null
            val item=describe(track)?:return null
            val hash=track.audioHash.orEmpty()
            val profile=profiles[track.uri]?.takeIf{it.sourceHash==AudioDnaRepository.sourceHash(track)&&hash.matches(Regex("[0-9a-f]{64}"))}
            val dnaJson=if(forListening)null else profile?.let {
                runCatching { Json.encodeToString(dev.noloquideus.nothingplayer.dna.AudioDnaFeatures.serializer(),it.toFeatures().copy(trackUri="",sourceHash=hash)) }.getOrNull()?.takeIf{it.length<=2000000}
            }
            val art=if(forListening)null else track.artwork?.takeIf{it.size<=2000000}?.let{Base64.getEncoder().encodeToString(it)}
            val metadata=ConnectMetadata(item,track.lyrics.take(250000),track.lyricsLrc.take(250000),art,dnaJson)
            val uri=audioLocationUri(track.uri,track.localFilePath)
            return ConnectSource(metadata){requireNotNull(app.contentResolver.openInputStream(uri)){"Audio unavailable"}}
        }
    }
    private fun describe(track:Track):ConnectTrack? {
        if(!track.isAvailable)return null
        val uri=audioLocationUri(track.uri,track.localFilePath)
        if(uri.scheme !in setOf("file","content"))return null
        val ext=uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()?.takeIf{it in setOf("mp3","wav","flac","m4a","aac","ogg","opus")}
            ?: when(app.contentResolver.getType(uri)){
                "audio/flac"->"flac";"audio/wav","audio/x-wav"->"wav";"audio/mp4"->"m4a";"audio/aac"->"aac";"audio/ogg"->"ogg";"audio/opus"->"opus";else->"mp3"
            }
        return ConnectTrack(connectTrackId(track.uri+":"+track.audioHash+":"+track.activeAudioVariantId),track.title.take(512),track.artist.take(512),track.durationMs.coerceIn(0,604800000),ext)
    }
    override fun close(){room.close();hotspot.close();jobs.forEach{it.cancel()};clockJob.cancel();foregroundJob.cancel();ConnectKeepAliveService.disconnect=null;ConnectKeepAliveService.stop(app)}
}

private class AndroidConnectAudio(private val context:Context):ConnectAudio {
    private var player:ExoPlayer?=null
    private var volume=.7f
    override fun load(download:ConnectDownload,positionMs:Long){
        stop()
        player=ExoPlayer.Builder(context).build().apply{
            setAudioAttributes(AudioAttributes.DEFAULT,true)
            setHandleAudioBecomingNoisy(true)
            setMediaItem(MediaItem.fromUri(Uri.fromFile(download.file)),positionMs)
            this.volume=this@AndroidConnectAudio.volume;prepare()
        }
    }
    override fun positionMs()=player?.currentPosition?:0L
    override fun isReady()=player?.playbackState==Player.STATE_READY
    override fun seek(positionMs:Long){player?.seekTo(positionMs)}
    override fun setPlaying(playing:Boolean){player?.playWhenReady=playing}
    override fun setRate(rate:Float){player?.let{if(kotlin.math.abs(it.playbackParameters.speed-rate)>.003f)it.playbackParameters=PlaybackParameters(rate)}}
    override fun setVolume(volume:Float){this.volume=volume;player?.volume=volume}
    override fun stop(){player?.release();player=null}
}

data class HotspotState(val running:Boolean=false,val ssid:String="",val password:String="",val status:String="")
class ConnectHotspot(context:Context):AutoCloseable {
    private val manager=context.getSystemService(WifiManager::class.java)
    private var reservation:WifiManager.LocalOnlyHotspotReservation?=null
    private var generation=0L
    private val _state=MutableStateFlow(HotspotState())
    val state=_state.asStateFlow()
    fun start(){
        if(reservation!=null)return
        val tag=++generation
        _state.value=HotspotState(status="Starting Wi-Fi hotspot")
        try{
            manager.startLocalOnlyHotspot(object:WifiManager.LocalOnlyHotspotCallback(){
                override fun onStarted(value:WifiManager.LocalOnlyHotspotReservation){
                    if(tag!=generation){value.close();return}
                    reservation=value
                    val config=value.softApConfiguration
                    _state.value=HotspotState(true,config.ssid.orEmpty(),config.passphrase.orEmpty(),"Local Wi-Fi ready")
                }
                override fun onStopped(){if(tag==generation){reservation=null;_state.value=HotspotState(status="Hotspot stopped")}}
                override fun onFailed(reason:Int){if(tag==generation)_state.value=HotspotState(status="Hotspot unavailable ($reason)")}
            },Handler(Looper.getMainLooper()))
        }catch(_:Exception){_state.value=HotspotState(status="Cannot start Wi-Fi hotspot; use system settings")}
    }
    override fun close(){generation++;reservation?.close();reservation=null;_state.value=HotspotState()}
}
