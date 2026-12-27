package dev.noloquideus.nothingplayer.connect

import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlin.math.abs

/** Platform audio adapters own the output and expose media time, not device-clock time. */
interface ConnectAudio {
    fun load(download: ConnectDownload, positionMs: Long)
    fun positionMs(): Long
    fun isReady(): Boolean
    fun seek(positionMs: Long)
    fun setPlaying(playing: Boolean)
    fun setRate(rate: Float)
    fun setVolume(volume: Float)
    fun stop()
}

data class ConnectRoomState(
    val invitation: String? = null,
    val peers: List<ConnectPeer> = emptyList(),
    val joined: Boolean = false,
    val listening: Boolean = false,
    val current: ConnectPlayback = ConnectPlayback(),
    val catalog: List<ConnectTrack> = emptyList(),
    val rttMs: Long? = null,
    val driftMs: Long? = null,
    val volume: Float = .7f,
    val delayMs: Int = 0,
    val status: String = "Idle",
    val transfer: Boolean = false,
    val transferStatus: String = "",
    val working: Boolean = false,
)

/** Main-thread lifecycle; I/O and certificate creation never run on the UI thread. */
class ConnectSession(
    parent: CoroutineScope,
    private val cache: File,
    private val name: String,
    private val audio: ConnectAudio,
    private val importFile: suspend (ConnectDownload) -> Boolean,
    private val stopLocalPlayback: () -> Unit,
) : AutoCloseable {
    private val scope = CoroutineScope(parent.coroutineContext + SupervisorJob(parent.coroutineContext[Job]))
    private val _state = MutableStateFlow(ConnectRoomState())
    val state = _state.asStateFlow()
    private var host: ConnectHost? = null
    private var guest: ConnectClient? = null
    private var control: Job? = null
    private var transfer: Job? = null
    private var cached: ConnectDownload? = null
    private var prefetched: ConnectDownload? = null
    private var prefetchJob: Job? = null
    private var prefetchId: String? = null
    private var loadedId: String? = null
    private var lastSeek = 0L
    private var generation = 0L
    private var lastPlaying = false

    fun startHost(address: String, provider: ConnectProvider) {
        if (_state.value.working || host != null || guest != null) return
        val version = ++generation
        _state.update { it.copy(working=true,status="Opening room") }
        control = scope.launch {
            var opened: ConnectHost? = null
            try {
                withContext(Dispatchers.IO) { opened = ConnectHost(address,provider) }
                if(version != generation) return@launch
                host = opened
                _state.update { it.copy(invitation=opened!!.invite.encode(),working=false,status="Hosting") }
                while(isActive) {
                    _state.update { it.copy(peers=opened!!.peers(),current=provider.playback()) }
                    delay(500)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if(version==generation) _state.update { it.copy(working=false,status="Cannot open network room") } }
            finally { opened?.close(); if (host === opened) host = null }
        }
    }

    fun join(invitation: String) {
        if (_state.value.working || host != null || guest != null) return
        val version=++generation
        _state.update { it.copy(working=true,status="Connecting") }
        control=scope.launch {
            var opened: ConnectClient? = null
            try {
                opened=ConnectClient(ConnectInvite.parse(invitation),name)
                guest=opened
                val initial=withContext(Dispatchers.IO){ opened.state() to opened.catalog() }
                if(version!=generation) return@launch
                _state.update { it.copy(joined=true,working=false,status="Connected",current=initial.first.state,catalog=initial.second,rttMs=initial.first.rttMs) }
                while(isActive) {
                    val timed=withContext(Dispatchers.IO){opened.state()}
                    _state.update { it.copy(current=timed.state,rttMs=timed.rttMs) }
                    if(_state.value.listening) synchronize(opened,timed) else stopGuestAudio()
                    delay(if(_state.value.listening) 100 else 750)
                }
            } catch(e: CancellationException) { throw e }
            catch(_: Exception) { if(version==generation) { stopGuestAudio(); clearPrefetch(); transfer?.cancel(); _state.update { it.copy(joined=false,listening=false,working=false,transfer=false,status="Connection lost or invitation invalid",catalog=emptyList()) } } }
            finally {
                opened?.close()
                if(guest===opened) guest=null
            }
        }
    }
    fun setListening(enabled: Boolean) {
        if(!_state.value.joined) return
        if(enabled) stopLocalPlayback()
        _state.update { it.copy(listening=enabled,status=if(enabled)"Synchronizing" else "Connected") }
        if(!enabled) { stopGuestAudio(); clearPrefetch() }
    }
    fun volume(value: Float) { val v=value.coerceIn(0f,1f); audio.setVolume(v); _state.update { it.copy(volume=v) } }
    fun delayMs(value: Int) { _state.update { it.copy(delayMs=value.coerceIn(-1000,1000)) }; lastSeek=0L }
    fun revoke(id: String) { host?.revoke(id); _state.update { it.copy(peers=it.peers.filterNot { p->p.id==id }) } }
    fun refreshCatalog() {
        val client=guest ?: return
        scope.launch { runCatching { withContext(Dispatchers.IO){ client.catalog() } }.onSuccess { list -> if(guest===client) _state.update { it.copy(catalog=list) } } }
    }
    fun receive(ids: List<String>) {
        val client=guest ?: return
        if(_state.value.transfer) return
        val allowed=state.value.catalog.map { it.id }.toSet()
        val selected=ids.distinct().filter { it in allowed }
        if(selected.isEmpty()) return
        _state.update { it.copy(transfer=true,transferStatus="Receiving ${selected.size} tracks") }
        transfer=scope.launch {
            var imported=0; var skipped=0; var failures=0
            try {
                for((index,id) in selected.withIndex()) {
                    try {
                        var downloaded: ConnectDownload?=null
                        try {
                            withContext(Dispatchers.IO){downloaded=client.download(id,false,cache)}
                            if(importFile(requireNotNull(downloaded))) imported++ else skipped++
                        } finally { downloaded?.close() }
                    } catch(e:CancellationException){throw e}
                    catch(_:Exception){failures++}
                    _state.update { it.copy(transferStatus="Received ${index+1}/${selected.size}") }
                }
                _state.update { it.copy(transferStatus="Imported $imported · skipped $skipped · failed $failures") }
            } finally { if(guest===client)_state.update { it.copy(transfer=false) } }
        }
    }
    private suspend fun synchronize(client: ConnectClient, timing: ConnectTimedPlayback) {
        val clock=timing
        val track=clock.state.track
        if(track==null){stopGuestAudio();clearPrefetch();_state.update{it.copy(driftMs=null,status="Host is idle")};return}
        if(cached?.metadata?.track?.id!=track.id) {
            stopGuestAudio()
            val received=prefetched?.takeIf{it.metadata.track.id==track.id}
            if(received==null){
                // Keep the control channel alive while compressed media is downloaded.
                prefetch(client,track)
                if(!_state.value.transfer)_state.update{it.copy(status="Buffering "+track.title)}
                return
            }
            prefetched=null;clearPrefetch()
            try {
                cached=received;loadedId=track.id
                audio.load(received,clock.position(delayMs=state.value.delayMs))
                audio.setVolume(state.value.volume)
                lastSeek=System.nanoTime()-700_000_000L;lastPlaying=false
            }catch(_:Exception){stopGuestAudio();_state.update{it.copy(status="Track unavailable on this device")};return}
        }
        if(!_state.value.listening || loadedId != clock.state.track?.id) {stopGuestAudio();return}
        val position=clock.position(delayMs=state.value.delayMs)
        val drift=position-audio.positionMs()
        val ready=audio.isReady()
        // Correct large offsets discreetly, nudge speed for smaller drift.
        val now=System.nanoTime()
        if(ready && (abs(drift)>140 || (clock.state.playing && !lastPlaying && abs(drift)>80)) && now-lastSeek>700_000_000L) {
            audio.seek(position);lastSeek=now
        }
        if(!clock.state.playing && ready && abs(drift)>100 && now-lastSeek>700_000_000L) {
            audio.seek(position);lastSeek=now
        }
        val correction=if(clock.state.playing && abs(drift) in 25..140) (drift/6000f).coerceIn(-.025f,.025f) else 0f
        audio.setRate((clock.state.speed*(1+correction)).coerceIn(.5f,2f))
        audio.setPlaying(clock.state.playing&&audio.isReady());lastPlaying=clock.state.playing&&audio.isReady()
        prefetch(client,clock.state.nextTrack?.takeIf{it.id!=track.id})
        _state.update { it.copy(current=clock.state,driftMs=if(ready)drift else null,status=if(it.transfer)it.status else if(!ready)"Buffering" else if(clock.state.playing)"Listening" else "Paused") }
    }
    private fun prefetch(client: ConnectClient, track: ConnectTrack?) {
        if(track==null){clearPrefetch();return}
        if(prefetchId==track.id)return
        clearPrefetch();prefetchId=track.id
        prefetchJob=scope.launch {
            var candidate:ConnectDownload?=null
            try {
                withContext(Dispatchers.IO){candidate=client.download(track.id,true,cache)}
                if(guest===client && state.value.listening && prefetchId==track.id){prefetched=candidate;candidate=null}
            }catch(e:CancellationException){throw e}catch(_:Exception){delay(1500);if(prefetchId==track.id)prefetchId=null}finally{candidate?.close()}
        }
    }
    private fun clearPrefetch(){prefetchJob?.cancel();prefetchJob=null;prefetchId=null;prefetched?.close();prefetched=null}
    private fun stopGuestAudio() {
        if(loadedId!=null || cached!=null) audio.stop()
        cached?.close();cached=null;loadedId=null;lastPlaying=false
    }
    fun leave() {
        ++generation
        val client=guest
        guest=null; host?.close();host=null
        client?.close()
        control?.cancel();control=null;transfer?.cancel();transfer=null
        stopGuestAudio();clearPrefetch()
        val before=state.value
        _state.value=ConnectRoomState(volume=before.volume,delayMs=before.delayMs)
    }
    override fun close(){leave();scope.cancel()}
}
