package dev.noloquideus.nothingplayer.desktop

import dev.noloquideus.nothingplayer.equalizer.*
import dev.noloquideus.nothingplayer.glyph.AudioAnalysisFrame
import dev.noloquideus.nothingplayer.glyph.LiveCoverBands
import dev.noloquideus.nothingplayer.playback.*
import dev.noloquideus.nothingplayer.remote.RemoteTrack
import dev.noloquideus.nothingplayer.remote.RemoteAccount
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.*

data class DesktopPlaybackState(
    val track:DesktopTrack?=null,val playing:Boolean=false,val positionMs:Long=0,val queue:List<String> = emptyList(),
    val error:String?=null,val signal:AudioAnalysisFrame=AudioAnalysisFrame(),val loop:TrackLoop=TrackLoop(),
    val peak:Float=0f,val rms:Float=0f,val gainDb:Float=0f,val crossfade:Float?=null,val outputDescription:String="WASAPI shared / 48 kHz float",val inputMetrics:DesktopSignalMetrics=DesktopSignalMetrics(),val outputMetrics:DesktopSignalMetrics=DesktopSignalMetrics(),val smartGainState:SmartGainLiveState=SmartGainLiveState()
)

class DesktopPlayback(private val library:LibraryStore):AutoCloseable {
    private val worker=Executors.newSingleThreadExecutor{Thread(it,"windows-pcm").apply{isDaemon=true}}
    private val records=Executors.newSingleThreadExecutor{Thread(it,"listening-history").apply{isDaemon=true}}
    private val generation=AtomicLong()
    private val _state=MutableStateFlow(DesktopPlaybackState())
    val state=_state.asStateFlow()
    @Volatile private var runningDecoder:PcmDecoder?=null
    @Volatile private var runningSecondary:PcmDecoder?=null
    @Volatile private var paused=false
    @Volatile private var currentEq=EqualizerSettingsCodec.decode(library.state.value.prefs.eq)
    @Volatile private var currentEqEncoded=library.state.value.prefs.eq
    @Volatile private var currentFirPath=library.state.value.prefs.firPath
    @Volatile private var currentFir:ConvolutionImpulseResponse?=null
    @Volatile private var closed=false
    private val _pureRequested=MutableStateFlow(false)
    val pureRequested=_pureRequested.asStateFlow()
    private val _pureStatus=MutableStateFlow("Normal playback")
    val pureStatus=_pureStatus.asStateFlow()
    fun requestPure(enabled:Boolean){if(enabled&&_state.value.playing)return;_pureRequested.value=enabled;_pureStatus.value=if(enabled)"Waiting for a local file" else "Normal playback";if((paused||(!enabled&&_state.value.playing))&&_state.value.track!=null)seek(_state.value.positionMs)}
    @Volatile private var nextQueue:List<String> = emptyList()
    init { library.state.value.prefs.firPath?.let{path->currentFir=runCatching{File(path).inputStream().use(ConvolutionWav::read)}.getOrNull()} }
    fun setEq(value:EqualizerSettings) { currentEq=value;currentEqEncoded=EqualizerSettingsCodec.encode(value); library.prefs{it.copy(eq=currentEqEncoded)} }
    fun importFir(path:File) { val impulse=path.inputStream().use(ConvolutionWav::read);currentFir=impulse;currentFirPath=path.absolutePath;library.prefs{it.copy(firPath=path.absolutePath)} }
    fun clearFir(){currentFir=null;currentFirPath=null;library.prefs{it.copy(firPath=null)}}
    private fun settingsFor(track:DesktopTrack):EqualizerSettings {
        val prefs=library.state.value.prefs
        if(currentEqEncoded!=prefs.eq){currentEq=EqualizerSettingsCodec.decode(prefs.eq);currentEqEncoded=prefs.eq}
        if(currentFirPath!=prefs.firPath){currentFir=runCatching{prefs.firPath?.let{File(it).inputStream().use(ConvolutionWav::read)}}.getOrNull();currentFirPath=prefs.firPath}
        val eq=(playlistOverrides[track.id]?.eq?: (library.state.value.tracks.firstOrNull{it.id==track.id}?:track).eq)?.let(EqualizerSettingsCodec::decode)?:currentEq
        val engine=if(eq.engine==AudioEngineType.ANDROID_AUDIO_FX)eq.withEngine(AudioEngineType.NOTHING_DSP) else eq
        val profile=prefs.deviceProfiles.firstOrNull{it.endpoint==prefs.endpoint&&prefs.correctionEnabled&&(prefs.activeDeviceProfile==null||it.id==prefs.activeDeviceProfile)}
        val corrected=profile?.let{pr->
            val correction=EqualizerSettingsCodec.decode(pr.eq)
            val base=if(engine.enabled)engine else engine.copy(gains=emptyList(),frequenciesHz=emptyList(),q=emptyList(),bandEnabled=emptyList(),filterTypes=emptyList(),preampDb=0f,bassBoostDb=0f)
            if(base.gains.size+correction.gains.size>engine.engine.maxFilters)engine
            else base.copy(enabled=true,gains=base.gains+correction.gains.map{it*pr.strength},frequenciesHz=base.frequenciesHz+correction.frequenciesHz,q=base.q+correction.q,bandEnabled=base.bandEnabled+correction.bandEnabled,filterTypes=base.filterTypes+correction.filterTypes,preampDb=(base.preampDb+correction.preampDb*pr.strength).coerceIn(-12f,6f))
        }?:engine
        return corrected.copy(externalImpulse=currentFir.takeIf{engine.engine==AudioEngineType.FIR_CONVOLUTION_ENGINE&&engine.enabled})
    }
    @Volatile private var playlistOverrides:Map<String,PlaylistOverride> = emptyMap()
    private val remoteTracks=ConcurrentHashMap<String,DesktopTrack>()
    private val sources=ConcurrentHashMap<String,Pair<String,RemoteAccount?>>()
    private fun resolve(id:String?)=library.state.value.tracks.firstOrNull{it.id==id}?.let{playlistOverrides[it.id]?.applyTo(it)?:it}?:id?.let(remoteTracks::get)
    @Synchronized fun playRemote(item:RemoteTrack,account:RemoteAccount?,radio:Boolean=false) {
        val id="remote:"+item.accountId+":"+dev.noloquideus.nothingplayer.remote.remoteTrackKey(item.id)
        val track=DesktopTrack(id,id,item.title,item.artist,item.album,item.durationMs,remote=true,radio=radio)
        remoteTracks[id]=track;sources[id]=item.streamUrl to account
        play(track,listOf(track))
    }
    private fun available(track:DesktopTrack)=track.remote||File(track.address).isFile
    @Synchronized fun play(track:DesktopTrack,list:List<DesktopTrack> = library.state.value.tracks,pos:Long=0L,overrides:Map<String,PlaylistOverride> = emptyMap()) {
        playlistOverrides=overrides
        if(!available(track)){_state.value=_state.value.copy(error="Audio file is missing. Attach an audio variant in Edit track.");return}
        nextQueue=list.filter(::available).map{it.id}.distinct().let{if(track.id in it)it else listOf(track.id)+it}
        start(overrides[track.id]?.applyTo(track)?:track,pos,TrackLoop())
    }
    @Synchronized private fun start(track:DesktopTrack,pos:Long,loop:TrackLoop, initiallyPaused:Boolean=false, countStart:Boolean=true) {
        if(closed)return
        val token=generation.incrementAndGet()
        runningDecoder?.close();runningSecondary?.close()
        paused=initiallyPaused
        val position=pos.coerceIn(0L,track.durationMs.takeIf{it>0}?:Long.MAX_VALUE)
        _state.value=DesktopPlaybackState(track,!initiallyPaused,position,nextQueue,loop=loop)
        savePosition(token,track.id,position,!initiallyPaused)
        worker.submit{run(token,track,position,countStart)}
    }
    private fun savePosition(token:Long,id:String,position:Long,playing:Boolean){
        if(!records.isShutdown)runCatching{records.execute{if(token==generation.get())runCatching{library.prefs{it.copy(lastTrack=id,lastPosition=position,lastWasPlaying=playing)}}}}
    }
    @Synchronized private fun publish(token:Long,transform:(DesktopPlaybackState)->DesktopPlaybackState){
        if(token==generation.get()&&!closed)_state.value=transform(_state.value)
    }
    @Synchronized fun toggle() {
        val s=_state.value
        if(s.track==null){ val last=resolve(library.state.value.prefs.lastTrack)?.takeIf(::available)?:library.state.value.tracks.firstOrNull(::available)?:return;play(last,pos=library.state.value.prefs.lastPosition.takeIf{last.id==library.state.value.prefs.lastTrack}?:0);return }
        if(!s.playing && !paused){start(s.track,if(s.track.durationMs>0&&s.positionMs>=s.track.durationMs-100)0 else s.positionMs,s.loop);return}
        paused=!paused
        _state.value=s.copy(playing=!paused)
        savePosition(generation.get(),s.track.id,s.positionMs,!paused)
    }
    fun setSpeedPitch(speed:Float,pitch:Float){
        library.prefs{it.copy(speed=speed.coerceIn(.5f,2f),pitch=pitch.coerceIn(-12f,12f))}
        val current=_state.value
        if(current.track?.radio==false)seek(current.positionMs)
    }
    fun resumePrevious(){val p=library.state.value.prefs;if(p.resumeAfterRestart&&p.lastWasPlaying){resolve(p.lastTrack)?.takeIf(::available)?.let{play(it,pos=p.lastPosition)}}}
    @Synchronized fun selectEndpoint(id:String){
        if(library.state.value.prefs.endpoint==id)return
        library.prefs{it.copy(endpoint=id)}
        val current=_state.value
        if(current.playing||paused)current.track?.let{start(it,if(it.radio)0 else current.positionMs,current.loop,initiallyPaused=paused,countStart=false)}
    }
    @Synchronized fun seek(position:Long){
        val s=_state.value;val t=s.track?:return;if(t.radio||t.durationMs<=0)return
        val target=position.coerceIn(0,t.durationMs)
        if(s.playing||paused)start(t,target,s.loop,initiallyPaused=paused,countStart=false)
        else { _state.value=s.copy(positionMs=target);savePosition(generation.get(),t.id,target,false) }
    }
    @Synchronized fun next(){ val s=_state.value;val next=chooseNext(s.track?.id,false)?:return;start(next,0,TrackLoop()) }
    @Synchronized fun previous(){val s=_state.value;if(s.positionMs>3000&&!((s.track?.radio)?:false)){seek(0);return};val i=nextQueue.indexOf(s.track?.id);for(at in i-1 downTo 0){resolve(nextQueue[at])?.takeIf(::available)?.let{start(it,0,TrackLoop());return}};if(library.state.value.prefs.repeat=="All")nextQueue.asReversed().mapNotNull(::resolve).firstOrNull(::available)?.let{start(it,0,TrackLoop())}}
    fun queueTrack(id:String):DesktopTrack?=resolve(id)
    @Synchronized fun playQueueItem(id:String):Boolean {
        if(id !in nextQueue)return false
        val track=resolve(id)?.takeIf(::available)?:return false
        if(_state.value.track?.id==id){if(!_state.value.playing)toggle();return true}
        start(track,0,TrackLoop())
        return true
    }
    @Synchronized fun enqueue(id:String,next:Boolean=false){
        val s=_state.value; if(id==s.track?.id||resolve(id)?.let(::available)!=true)return
        val order=nextQueue.filterNot{it==id}.toMutableList()
        val at=if(next)(order.indexOf(s.track?.id)+1).coerceIn(0,order.size) else order.size
        order.add(at,id);nextQueue=order;_state.value=s.copy(queue=order)
    }
    @Synchronized fun refreshTrack(updated:DesktopTrack){val current=_state.value;if(current.track?.id==updated.id){val effective=playlistOverrides[updated.id]?.applyTo(updated)?:updated;if(current.track.address!=effective.address){if(current.playing||paused)start(effective,0,TrackLoop(),initiallyPaused=paused,countStart=false)else _state.value=current.copy(track=effective,positionMs=0)}else _state.value=current.copy(track=effective)}}
    @Synchronized fun moveQueue(id:String,direction:Int){val index=nextQueue.indexOf(id);val to=(index+direction).coerceIn(0,(nextQueue.size-1).coerceAtLeast(0));if(index>=0&&index!=to){nextQueue=nextQueue.toMutableList().apply{add(to,removeAt(index))};_state.value=_state.value.copy(queue=nextQueue)}}
    @Synchronized fun removeFromQueue(id:String){if(id==_state.value.track?.id)return;nextQueue=nextQueue.filterNot{it==id};_state.value=_state.value.copy(queue=nextQueue)}
    @Synchronized fun removeLibraryTrack(id:String){
        val selected=_state.value.track?.id==id
        if(selected)stop()
        nextQueue=nextQueue.filterNot{it==id}
        _state.value=if(selected)DesktopPlaybackState(queue=nextQueue)else _state.value.copy(queue=nextQueue)
    }
    @Synchronized fun setLoopStart(){val s=_state.value;if(s.track?.radio==false)_state.value=s.copy(loop=s.loop.setStart(s.track.id,s.positionMs))}
    @Synchronized fun setLoopEnd(){val s=_state.value;if(s.track?.radio==false)_state.value=s.copy(loop=s.loop.setEnd(s.track.id,s.positionMs))}
    @Synchronized fun clearLoop(){_state.value=_state.value.copy(loop=TrackLoop())}
    @Synchronized fun stop(){val token=generation.incrementAndGet();runningDecoder?.close();runningSecondary?.close();paused=false;_state.value=_state.value.copy(playing=false,positionMs=0,signal=AudioAnalysisFrame(),peak=0f,rms=0f,gainDb=0f,crossfade=null,error=null);_state.value.track?.let{savePosition(token,it.id,0,false)}}
    private fun chooseNext(id:String?,automatic:Boolean):DesktopTrack? {
        val prefs=library.state.value.prefs
        if(automatic&&prefs.repeat=="Track")return resolve(id)
        val options=nextQueue.filter{it!=id}.mapNotNull(::resolve).filter(::available)
        if(prefs.shuffle&&options.isNotEmpty())return options.random()
        val index=nextQueue.indexOf(id)
        for(i in index+1 until nextQueue.size){resolve(nextQueue[i])?.takeIf(::available)?.let{return it}}
        return if(prefs.repeat=="All")nextQueue.mapNotNull(::resolve).firstOrNull(::available) else null
    }
    private class Chain(val track:DesktopTrack,val decoder:PcmDecoder,val dsp:NativeRealtimeDspRouter,val safety:SmartGainSafetyController,
                        val measurement:LoudnessSample?,val albumMeasurement:LoudnessSample?,val speed:Float,var settings:EqualizerSettings,var protected:EqualizerSettings?=null,var consumed:Long=0,var gain:Float=1f):AutoCloseable{
        val inputMeter=DesktopSignalMeter();val outputMeter=DesktopSignalMeter()
        var smart=SmartGainLiveState()
        override fun close(){decoder.close();dsp.close();inputMeter.close();outputMeter.close()}
    }
    private fun chain(track:DesktopTrack,position:Long):Chain {
        val settings=settingsFor(track)
        val measure=if(track.lufs!=null&&track.truePeak!=null&&track.measurementHash!=null&&!track.remote&&
            runCatching{TrackImport.hash(File(track.address))==track.measurementHash}.getOrDefault(false))
            LoudnessSample(track.lufs,track.truePeak,track.durationMs) else null
        val album=library.state.value.tracks.filter{!it.remote&&it.album.isNotBlank()&&it.album==track.album&&it.artist==track.artist}
        val albumSamples=if(library.state.value.prefs.smartGainMode=="ALBUM"&&album.isNotEmpty())album.mapNotNull{t->if(t.lufs!=null&&t.truePeak!=null&&t.measurementHash!=null&&runCatching{TrackImport.hash(File(t.address))==t.measurementHash}.getOrDefault(false))LoudnessSample(t.lufs,t.truePeak,t.durationMs)else null}else emptyList()
        val albumMeasurement=if(albumSamples.isNotEmpty()&&albumSamples.size==album.size)SmartGainMath.album(albumSamples)else null
        val source=sources[track.id]
        val proxy=source?.takeUnless{track.radio&&it.second==null}?.let{RemoteTransport(it.first,it.second)}
        val prefs=library.state.value.prefs
        val speed=if(track.radio)1f else prefs.speed.coerceIn(.5f,2f)
        val pitch=if(track.radio)0f else prefs.pitch.coerceIn(-12f,12f)
        val decoder=PcmDecoder(proxy?.address?:source?.first?:track.address,position,resource=proxy,speed=speed,pitch=pitch)
        try {
            val dsp=NativeRealtimeDspRouter(PcmOwnership(),publishGlobalStatus=true)
            dsp.configure(48000,2)
            val chain=Chain(track,decoder,dsp,SmartGainSafetyController(),measure,albumMeasurement,speed,settings)
            dsp.settingsReadyForAudio={next->!library.state.value.prefs.smartGain||chain.protected==next}
            dsp.setSettings(settings)
            return chain
        } catch(e:Exception){decoder.close();throw e}
    }
    private fun processed(c:Chain,input:FloatArray):FloatArray {
        val settings=settingsFor(c.track)
        if(settings!=c.settings){c.settings=settings;c.dsp.setSettings(settings)}
        val prefs=library.state.value.prefs
        c.inputMeter.feed(input)
        val mode=if(!prefs.smartGain)SmartGainMode.OFF else runCatching{SmartGainMode.valueOf(prefs.smartGainMode)}.getOrDefault(SmartGainMode.TRACK)
        val normalization=SmartGainSettings(mode,prefs.smartTarget,prefs.smartHeadroom)
        val album=if(mode==SmartGainMode.ALBUM)c.albumMeasurement else null
        val source=if(album!=null)SmartGainSource.ALBUM else if(mode==SmartGainMode.ALBUM)SmartGainSource.TRACK_FALLBACK else SmartGainSource.TRACK
        val plan=SmartGainMath.plan(normalization,album?:c.measurement,SmartGainMath.headroom(settings,48000),source)
            .copy(plannedEqualizer=settings,plannedPreferences=normalization)
        val command=c.safety.command(plan,normalization,settings,c.dsp.gainConfiguration(),48000)
        // Apply protective attenuation immediately; smooth ordinary gain recovery.
        val target=minOf(command.targetMultiplier,command.ceilingMultiplier)
        val safe=minOf(c.gain,command.ceilingMultiplier)
        var gain=safe
        for(i in input.indices step 2){
            gain += (target-gain)*.006f
            input[i]*=gain; input[i+1]*=gain
        }
        c.gain=gain;c.protected=command.protectedConfiguration;c.smart=SmartGainLiveState(20*log10(gain.coerceAtLeast(.000001f)),command.ceilingDb,command.reserveDb,command.guarding,mode!=SmartGainMode.OFF)
        c.consumed+=input.size/2
        val before=System.nanoTime();val result=c.dsp.process(input);DspPerformanceMonitor.recordProcess(48000,input.size/2,System.nanoTime()-before,c.dsp.activeFilterCount(),c.dsp.fifoOccupancy(),c.dsp.latencySamples());return result
    }
    private fun run(token:Long,first:DesktopTrack,offset:Long,countStart:Boolean) {
        if(token!=generation.get()||closed)return
        if(_pureRequested.value){if(runPure(token,first,offset,countStart)||token!=generation.get()||closed)return;_pureRequested.value=false;publish(token){it.copy(playing=!paused,outputDescription="WASAPI shared / 48 kHz float")}}
        var c:Chain?=null;var secondary:Chain?=null
        var positionBase=offset;var written=0L;var recordedFrames=0L
        var previousReport=0L; var visualFps=0; var visualPacer=dev.noloquideus.nothingplayer.progress.VisualizationFramePacer(30); var started=!countStart
        fun valid()=token==generation.get()&&!closed
        fun report(force:Boolean=false){
            val current=c?:return
            val elapsed=(written-recordedFrames).coerceAtLeast(0)
            if(elapsed>0&&(force||elapsed>=240000)){
                recordedFrames=written
                val id=current.track.id;val ms=elapsed*1000/48000;val start=!started
                started=true;records.execute{runCatching{library.record(id,ms,start)}}
            }
        }
        try {
            WindowsAudio.open(library.state.value.prefs.endpoint).use { sink ->
                c=chain(first,offset);runningDecoder=c!!.decoder
                while(valid()){
                    val current=c?:break
                    if(paused){
                        sink.pause(true)
                        while(valid()&&paused)Thread.sleep(20)
                        if(!valid())break
                        sink.pause(false)
                    }
                    val pos=(positionBase+((written-sink.padding()).coerceAtLeast(0)*1000.0/48000*current.speed).toLong()).coerceAtLeast(0)
                    val loop=_state.value.loop
                    val loopTarget=loop.seekTarget(current.track.id,pos)
                    if(loopTarget!=null){
                        synchronized(this){if(valid())start(current.track,loopTarget,loop,countStart=false)}
                        break
                    }
                    val prefs=library.state.value.prefs
                    val fadeDuration=(current.track.crossfadeOverride?:prefs.crossfadeMs).coerceIn(0L,12000L)
                    val remaining=current.track.durationMs-pos
                    if(secondary==null&&!loop.isActiveFor(current.track.id)&&fadeDuration>0&&remaining in 1..fadeDuration&&!current.track.radio){
                        val next=chooseNext(current.track.id,true)
                        if(next!=null&&next.id!=current.track.id&&!next.radio){
                            secondary=runCatching{chain(next,0)}.getOrNull()
                            runningSecondary=secondary?.decoder
                        }
                    }
                    val input=current.decoder.read()
                    if(input==null) {
                        val tail=current.dsp.drain()
                        if(tail.isNotEmpty()&&secondary==null&&valid()){scale(tail,prefs.volume);written+=sink.write(tail)}
                        report(true)
                        val incoming=secondary
                        if(incoming!=null){
                            current.close();c=incoming;secondary=null;runningDecoder=incoming.decoder;runningSecondary=null
                            positionBase=(incoming.consumed*1000.0/48000*incoming.speed).toLong();written=0;recordedFrames=0;started=false
                            publish(token){DesktopPlaybackState(incoming.track,!paused,positionBase,nextQueue)}
                            continue
                        }
                        val next=chooseNext(current.track.id,true)
                        if(next!=null&&valid()){
                            current.close();c=chain(next,0);runningDecoder=c!!.decoder;positionBase=0;written=0;recordedFrames=0;started=false
                            publish(token){DesktopPlaybackState(next,!paused,queue=nextQueue)};continue
                        }
                        while(valid()&&sink.padding()>0)Thread.sleep(8)
                        break
                    }
                    var output=processed(current,input)
                    val incoming=secondary
                    var overlap:Float?=null
                    if(incoming!=null&&output.isNotEmpty()){
                        try {
                            val otherInput=incoming.decoder.read(output.size/2)
                            if(otherInput!=null){
                                val other=processed(incoming,otherInput)
                                val progress=(1f-remaining.toFloat()/fadeDuration).coerceIn(0f,1f)
                                overlap=progress
                                val curve=runCatching{CrossfadePreset.valueOf(prefs.crossfadeCurve)}.getOrDefault(CrossfadePreset.EQUAL_POWER)
                                val (a,b,headroom)=crossfadeGains(curve,progress)
                                for(i in output.indices)output[i]=(output[i]*a+other.getOrElse(i){0f}*b)*headroom
                            }
                        } catch(_:Exception){incoming.close();secondary=null;runningSecondary=null}
                    }
                    if(output.isNotEmpty()&&valid()){
                        val peak=output.maxOf{abs(it)}; val rms=sqrt(output.sumOf{(it*it).toDouble()}/output.size).toFloat()
                        current.outputMeter.feed(output)
                        scale(output,prefs.volume)
                        written+=sink.write(output)
                        val now=System.nanoTime()
                        val targetFps=dev.noloquideus.nothingplayer.progress.VisualizationFrameRate.normalize(prefs.motionSettings.visualizationFps)
                        if(targetFps!=visualFps){visualFps=targetFps; visualPacer=dev.noloquideus.nothingplayer.progress.VisualizationFramePacer(targetFps)}
                        if(visualPacer.accepts(now)){
                            val played=(positionBase+((written-sink.padding()).coerceAtLeast(0)*1000.0/48000*current.speed).toLong())
                            val frame=analyze(output,played)
                            publish(token){it.copy(positionMs=played.coerceAtMost(current.track.durationMs.takeIf{it>0}?:Long.MAX_VALUE),
                                signal=frame,peak=peak,rms=rms,gainDb=20*log10(current.gain.coerceAtLeast(.000001f)),crossfade=overlap,inputMetrics=current.inputMeter.metrics,outputMetrics=current.outputMeter.metrics,smartGainState=current.smart)}
                        }
                        report()
                        if(now-previousReport>=5_000_000_000L){previousReport=now;savePosition(token,current.track.id,_state.value.positionMs,!paused)}
                    }
                }
            }
        } catch(e:Exception){publish(token){it.copy(playing=false,error=e.message?:"Audio playback failed")}}
        finally { report(true);runCatching{c?.close()};runCatching{secondary?.close()};synchronized(this){if(valid()){runningDecoder=null;runningSecondary=null;paused=false;publish(token){it.copy(playing=false,signal=AudioAnalysisFrame(),crossfade=null)};_state.value.track?.let{savePosition(token,it.id,_state.value.positionMs,false)}}}}
    }
    // Exclusive mode is session-only and bypasses every software gain, EQ and crossfade.
    // Fallback happens only before any samples have been submitted, never replays a partially audible track.
    private fun runPure(token:Long,track:DesktopTrack,offset:Long,countStart:Boolean):Boolean{
        fun valid()=token==generation.get()&&!closed
        var written=0L
        var rate=48000
        var recorded=0L
        var started=!countStart
        var accepted=false
        var completed=false
        fun report(){val ms=(written-recorded)*1000/rate;if(ms>0){recorded=written;val start=!started;started=true;records.execute{runCatching{library.record(track.id,ms,start)}}}}
        try{
            val format=pureFormat(track)
            rate=format.rate
            WindowsAudio.open(library.state.value.prefs.endpoint,rate,format.channels,true).use{sink->
                PcmDecoder(track.address,offset,rate,channels=format.channels,pcm16=true).use{decoder->
                    runningDecoder=decoder;accepted=true
                    _pureStatus.value="Exclusive PCM accepted / "+rate+" Hz / "+format.channels+" ch / 16-bit"
                    publish(token){it.copy(outputDescription=_pureStatus.value)}
                    var last=0L
                    while(valid()){
                        if(paused){sink.pause(true);while(valid()&&paused)Thread.sleep(20);if(!valid())break;sink.pause(false)}
                        val pos=offset+((written-sink.padding()).coerceAtLeast(0)*1000/rate)
                        val loop=_state.value.loop
                        val seek=loop.seekTarget(track.id,pos)
                        if(seek!=null){synchronized(this){if(valid())start(track,seek,loop,countStart=false)};break}
                        val pcm=decoder.read()?:break
                        if(!valid())break
                        written+=sink.write(pcm)
                        val now=System.nanoTime()
                        if(now-last>50_000_000L){last=now;val played=offset+((written-sink.padding()).coerceAtLeast(0)*1000/rate)
                            val stereo=if(format.channels==2)pcm else FloatArray(pcm.size*2){pcm[it/2]}
                            publish(token){it.copy(positionMs=played.coerceAtMost(track.durationMs.takeIf{it>0}?:Long.MAX_VALUE),signal=analyze(stereo,played),peak=pcm.maxOf{abs(it)},rms=sqrt(pcm.sumOf{(it*it).toDouble()}/pcm.size).toFloat())}
                        }
                        if(written-recorded>=rate*5)report()
                    }
                    if(valid()){while(valid()&&sink.padding()>0)Thread.sleep(8);val next=chooseNext(track.id,true);if(next!=null&&valid())synchronized(this){if(valid())start(next,0,TrackLoop())}}
                }
            }
            completed=true
            return true
        }catch(e:Exception){
            if(valid()){
                _pureStatus.value="Exclusive unavailable: "+(e.message?:"format or endpoint rejected")+". Normal playback restored."
                _pureRequested.value=false
                if(accepted&&written>0)publish(token){it.copy(error=_pureStatus.value,playing=false)}
            }
            return accepted&&written>0
        }finally{
            report()
            synchronized(this){if(valid()){runningDecoder=null;if(accepted&&(completed||written>0)){paused=false;publish(token){it.copy(playing=false,signal=AudioAnalysisFrame())};savePosition(token,track.id,_state.value.positionMs,false)}}}
        }
    }
    private fun scale(output:FloatArray,volume:Float){val gain=volume.coerceIn(0f,1f);for(i in output.indices)output[i]=(output[i]*gain).takeIf(Float::isFinite)?.coerceIn(-1f,1f)?:0f}
    override fun close(){val old=_state.value;closed=true;stop();worker.shutdown();worker.awaitTermination(3,java.util.concurrent.TimeUnit.SECONDS);records.shutdown();records.awaitTermination(2,java.util.concurrent.TimeUnit.SECONDS);library.prefs{it.copy(lastTrack=old.track?.id?:it.lastTrack,lastPosition=if(old.track!=null)old.positionMs else it.lastPosition,lastWasPlaying=old.playing)}}
}

internal fun analyze(pcm:FloatArray,pos:Long):AudioAnalysisFrame {
    val n=minOf(1024,pcm.size/2)
    if(n==0)return AudioAnalysisFrame(positionMs=pos)
    val wave=List(96){ i->val j=(i*n/96).coerceAtMost(n-1);(pcm[j*2]+pcm[j*2+1])*.5f }
    val rms=sqrt(wave.sumOf{(it*it).toDouble()}/wave.size).toFloat()
    val fftSize=1024
    val real=DoubleArray(fftSize);val imag=DoubleArray(fftSize)
    for(j in 0 until n)real[j]=(pcm[j*2]+pcm[j*2+1])*.5*(.5-.5*cos(2*PI*j/n))
    var reverse=0
    for(i in 1 until fftSize){
        var bit=fftSize shr 1
        while((reverse and bit) != 0){reverse=reverse xor bit;bit=bit shr 1}
        reverse=reverse xor bit
        if(i<reverse){val v=real[i];real[i]=real[reverse];real[reverse]=v}
    }
    var length=2
    while(length<=fftSize){
        val angle=-2*PI/length;val stepR=cos(angle);val stepI=sin(angle)
        for(base in 0 until fftSize step length){
            var wr=1.0;var wi=0.0
            for(j in 0 until length/2){
                val a=base+j;val b=a+length/2
                val tr=wr*real[b]-wi*imag[b];val ti=wr*imag[b]+wi*real[b]
                real[b]=real[a]-tr;imag[b]=imag[a]-ti;real[a]+=tr;imag[a]+=ti
                val nextR=wr*stepR-wi*stepI;wi=wr*stepI+wi*stepR;wr=nextR
            }
        }
        length*=2
    }
    val spectrum=List(48){i->
        val k=(1.0+(fftSize/2-1)*((i+1)/48.0).pow(2.2)).toInt().coerceIn(1,fftSize/2)
        (hypot(real[k],imag[k])*8/n).toFloat().coerceIn(0f,1f)
    }
    val bass=spectrum.take(6).average().toFloat();val mid=spectrum.subList(6,23).average().toFloat();val high=spectrum.drop(23).average().toFloat()
    return AudioAnalysisFrame(spectrum,wave,bass,mid,high,rms,pcm.maxOf{abs(it)},bass>.3f,positionMs=pos,timestampNs=System.nanoTime(),coverBands=LiveCoverBands(bass,mid,high))
}
