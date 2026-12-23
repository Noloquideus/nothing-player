package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.equalizer.*
import java.io.File
import kotlin.random.Random

@Composable fun StudioPage(library:DesktopLibrary,playing:DesktopPlaybackState,store:LibraryStore,player:DesktopPlayback,work:Work){
    val prefs=library.prefs
    val eq=remember(prefs.eq){EqualizerSettingsCodec.decode(prefs.eq)}
    val statuses by DspRuntimeStatusRegistry.statuses.collectAsState()
    val monitor by DspPerformanceMonitor.snapshot.collectAsState()
    var presetName by remember{mutableStateOf("")}
    var a by remember{mutableStateOf<EqualizerSettings?>(null)}
    var b by remember{mutableStateOf<EqualizerSettings?>(null)}
    var answer by remember{mutableStateOf<Boolean?>(null)}
    var score by remember{mutableStateOf(0)}
    var attempts by remember{mutableStateOf(0)}
    var advanced by remember{mutableStateOf(false)}
    fun update(next:EqualizerSettings){player.setEq(next)}
    Header("STUDIO","Native PCM processing / independent audio engines")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)){
        CardPanel(Modifier.fillMaxWidth()){
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
                Text(t("DSP ENGINE"),modifier=Modifier.weight(1f),fontFamily=FontFamily.Monospace,color=LocalAccent.current)
                Choice("Engine",eq.engine,AudioEngineType.entries.filter{it!=AudioEngineType.ANDROID_AUDIO_FX},{it.displayName}){update(eq.withEngine(it))}
                Switch(eq.enabled,{update(eq.copy(enabled=it))})
            }
            Text((statuses[eq.engine]?.state?.name?:"IDLE")+" / "+(statuses[eq.engine]?.message?:"Waiting for PCM"),color=Muted,fontSize=12.sp)
            Text(t("Android AudioFX is Android-only. Windows uses native DSP and WASAPI output."),color=Muted,fontSize=12.sp)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Choice("Preset",eq.preset,EqualizerPreset.entries){preset->update(eq.copy(preset=preset,gains=preset.defaultGains(),frequenciesHz=DEFAULT_FREQUENCIES_HZ,q=List(10){1f},filterTypes=List(10){ParametricFilterType.BELL},bandEnabled=List(10){true}))}
                Action("RESET"){update(EqualizerSettings().withEngine(eq.engine))}
                Action(if(advanced)"SIMPLE" else "PARAMETRIC"){advanced=!advanced}
                Action("+ FILTER",enabled=eq.gains.size<eq.engine.maxFilters){update(eq.copy(preset=EqualizerPreset.CUSTOM,gains=eq.gains+0f,frequenciesHz=eq.frequenciesHz+1000f,q=eq.q+1f,filterTypes=eq.filterTypes+ParametricFilterType.BELL,bandEnabled=eq.bandEnabled+true))}
            }
            EqualizerCurve(eq,MotionEffect.STUDIO_EQ,Modifier.fillMaxWidth().height(100.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)){
                eq.gains.indices.forEach{index->
                    fun replaceFloat(values:List<Float>,value:Float)=values.toMutableList().apply{set(index,value)}
                    Column(Modifier.width(if(advanced)180.dp else 110.dp).background(Color(0xff202020)).padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        Text("%.0f Hz".format(eq.frequenciesHz.getOrElse(index){1000f}),fontFamily=FontFamily.Monospace,fontSize=11.sp)
                        Text("%+.1f dB".format(eq.gains[index]*12),fontSize=12.sp)
                        Slider(eq.gains[index],{v->update(eq.copy(preset=EqualizerPreset.CUSTOM,gains=replaceFloat(eq.gains,v)))},valueRange=-1f..1f)
                        Row(verticalAlignment=Alignment.CenterVertically){Checkbox(eq.bandEnabled.getOrElse(index){true},{v->update(eq.copy(bandEnabled=eq.bandEnabled.toMutableList().apply{set(index,v)}))});Text(t("On"),fontSize=11.sp)}
                        if(advanced){
                            Choice("Type",eq.filterTypes[index],ParametricFilterType.entries){v->update(eq.copy(filterTypes=eq.filterTypes.toMutableList().apply{set(index,v)}))}
                            Text("Q "+"%.2f".format(eq.q[index]),color=Muted,fontSize=11.sp)
                            Slider(eq.q[index],{v->update(eq.copy(q=replaceFloat(eq.q,v)))},valueRange=.1f..10f)
                            Text(t("Frequency"),color=Muted,fontSize=11.sp)
                            Slider(kotlin.math.ln(eq.frequenciesHz[index].coerceIn(20f,20000f)),{v->update(eq.copy(frequenciesHz=replaceFloat(eq.frequenciesHz,kotlin.math.exp(v))))},valueRange=kotlin.math.ln(20f)..kotlin.math.ln(20000f))
                            Action("REMOVE",enabled=eq.gains.size>1){update(eq.copy(gains=eq.gains.filterIndexed{i,_->i!=index},frequenciesHz=eq.frequenciesHz.filterIndexed{i,_->i!=index},q=eq.q.filterIndexed{i,_->i!=index},filterTypes=eq.filterTypes.filterIndexed{i,_->i!=index},bandEnabled=eq.bandEnabled.filterIndexed{i,_->i!=index}))}
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
            CardPanel(Modifier.weight(1f)){
                Label("EFFECTS")
                ValueSlider("Preamp dB",eq.preampDb,-12f..6f){update(eq.copy(preampDb=it))}
                ValueSlider("Bass boost dB",eq.bassBoostDb,0f..12f){update(eq.copy(bassBoostDb=it))}
                ValueSlider("Stereo width",eq.stereoWidth,0f..2f){update(eq.copy(stereoWidth=it))}
                Toggle("Loudness",eq.loudnessEnabled){update(eq.copy(loudnessEnabled=it))}
                Toggle("Dynamic bass",eq.dynamicBassEnabled){update(eq.copy(dynamicBassEnabled=it))}
                Toggle("Clarity",eq.clarityEnabled){update(eq.copy(clarityEnabled=it))}
                Toggle("Compressor",eq.compressorEnabled){update(eq.copy(compressorEnabled=it))}
                if(eq.compressorEnabled){
                    ValueSlider("Threshold",eq.compressorThresholdDb,-36f..0f){update(eq.copy(compressorThresholdDb=it))}
                    ValueSlider("Ratio",eq.compressorRatio,1f..6f){update(eq.copy(compressorRatio=it))}
                }
                Toggle("Limiter",eq.limiterEnabled){update(eq.copy(limiterEnabled=it))}
            }
            CardPanel(Modifier.weight(1f)){
                Label("FIR / CONVOLUTION")
                Text(prefs.firPath?.let{File(it).name}?:"No imported impulse",color=Muted)
                Action("IMPORT IMPULSE WAV"){chooseFiles(extensions=arrayOf("wav")){files->work("Loading impulse..."){player.importFir(files.first());"FIR loaded"}}}
                Action("CLEAR IMPULSE",enabled=prefs.firPath!=null){player.clearFir()}
                Label("SMART GAIN")
                Choice("Mode",if(prefs.smartGain)prefs.smartGainMode else "OFF",listOf("OFF","TRACK","ALBUM")){v->store.prefs{it.copy(smartGain=v!="OFF",smartGainMode=if(v=="OFF")"TRACK" else v)}}
                Toggle("Automatic DSP headroom",prefs.smartHeadroom){v->store.prefs{it.copy(smartHeadroom=v)}}
                Text(t("Album mode requires complete hash-verified loudness measurements; otherwise falls back to track gain."),color=Muted,fontSize=11.sp)
                Text("Guarding: "+playing.smartGainState.guarding+" / reserve %.1f dB".format(playing.smartGainState.reserveDb),color=Muted,fontSize=12.sp)
                ValueSlider("Target LUFS",prefs.smartTarget,-24f..-10f){v->store.prefs{it.copy(smartTarget=v)}}
                Text("Current gain: %+.1f dB".format(playing.gainDb),fontFamily=FontFamily.Monospace)
                Action("MEASURE CURRENT TRACK",enabled=playing.track?.remote==false){val track=playing.track?:return@Action;work("Measuring full song..."){val t=MetadataServices.measure(track);store.edit(t);"Measured "+t.lufs+" LUFS"}}
                Action("MEASURE ALL LOCAL TRACKS"){work("Measuring unmeasured tracks..."){
                    var count=0;store.state.value.tracks.filter{!it.remote&&File(it.address).isFile&&it.measurementHash==null}.forEach{t->runCatching{MetadataServices.measure(t)}.onSuccess{store.edit(it);count++}}
                    "Measured "+count+" tracks"
                }}
                Label("SAVED EQ PRESETS")
                OutlinedTextField(presetName,{presetName=it},label={Text(t("Preset name"))},singleLine=true)
                Action("SAVE",enabled=presetName.isNotBlank()){val name=presetName.trim();store.prefs{it.copy(presets=it.presets.filterNot{p->p.name==name}+EqPreset(name,EqualizerSettingsCodec.encode(eq)))};presetName=""}
                if(prefs.presets.isNotEmpty())Choice("Load","Choose",listOf("Choose")+prefs.presets.map{it.name}){name->prefs.presets.firstOrNull{it.name==name}?.let{update(EqualizerSettingsCodec.decode(it.value))}}
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
            CardPanel(Modifier.weight(1f)){
                Label("DSP BATTLE / BLIND A-B-X")
                Text(t("Capture two EQ/engine configurations. Compare live, then guess X. Match levels before judging timbre."),color=Muted,fontSize=12.sp)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){Action("CAPTURE A"){a=eq};Action("CAPTURE B"){b=eq};Action("A",enabled=a!=null){a?.let(::update)};Action("B",enabled=b!=null){b?.let(::update)}}
                Action("PLAY X",enabled=a!=null&&b!=null){val x=Random.nextBoolean();answer=x;update(if(x)a!! else b!!)}
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    Action("X IS A",enabled=answer!=null){if(answer==true)score++;attempts++;answer=null}
                    Action("X IS B",enabled=answer!=null){if(answer==false)score++;attempts++;answer=null}
                };Text("Correct "+score+" / "+attempts)
            }
            CardPanel(Modifier.weight(1f)){
                Label("SIGNAL PATH")
                Text("FFmpeg decoder > Float32 > "+eq.engine.displayName+" > WASAPI shared > device",color=Muted)
                Text("Peak %.1f dBFS / RMS %.1f dBFS".format(20*kotlin.math.log10(playing.peak.coerceAtLeast(.000001f)),20*kotlin.math.log10(playing.rms.coerceAtLeast(.000001f))),fontFamily=FontFamily.Monospace)
                LinearProgressIndicator(playing.peak.coerceIn(0f,1f),Modifier.fillMaxWidth(),color=if(playing.peak>1f)LocalAccent.current else Color.White)
                Text("DSP P95 %.2f ms / buffer %.2f ms".format(monitor.p95Ms,monitor.budgetMs),color=Muted)
                Text("Latency "+("%.2f".format(monitor.latencyMs))+" ms / filters "+monitor.activeFilters)
                AudioCanvas(playing,prefs,Modifier.fillMaxWidth().height(80.dp))
                Action("BYPASS DSP"){update(eq.copy(enabled=false));store.prefs{it.copy(smartGain=false)}}
                Text(t("WASAPI shared mode is not a guarantee of bit-perfect output."),color=Muted,fontSize=11.sp)
            }
        }
    }
}

@Composable fun ValueSlider(label:String,value:Float,range:ClosedFloatingPointRange<Float>,change:(Float)->Unit){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f),fontSize=12.sp);Text("%.2f".format(value),color=Muted,fontFamily=FontFamily.Monospace,fontSize=12.sp)}
    Slider(value.coerceIn(range.start,range.endInclusive),change,valueRange=range,modifier=Modifier.fillMaxWidth().height(30.dp))
}

@Composable fun EqualizerCurve(eq:EqualizerSettings,effect:MotionEffect,modifier:Modifier){
    val values=remember(eq){List(96){i->FrequencyResponseCalculator.responseDb(eq,(20.0*Math.pow(1000.0,i/95.0)).toFloat()).coerceIn(-24f,24f)}}
    val motion=LocalMotionSettings.current
    val phase=remember{Animatable(1f)}
    var from by remember{mutableStateOf(values)};var to by remember{mutableStateOf(values)}
    LaunchedEffect(values){from=from.zip(to).map{(a,b)->a+(b-a)*phase.value};to=values;phase.snapTo(0f);phase.animateTo(1f,motion.tween(effect))}
    val tint=LocalAccent.current
    Canvas(modifier.background(LocalPanel.current)){
        drawLine(Color.Gray,Offset(0f,size.height/2),Offset(size.width,size.height/2),1.dp.toPx())
        val path=Path()
        from.indices.forEach{i->val v=from[i]+(to[i]-from[i])*phase.value;val x=size.width*i/(from.size-1);val y=size.height*(.5f-v/48f);if(i==0)path.moveTo(x,y)else path.lineTo(x,y)}
        drawPath(path,tint,style=Stroke(2.dp.toPx()))
    }
}
