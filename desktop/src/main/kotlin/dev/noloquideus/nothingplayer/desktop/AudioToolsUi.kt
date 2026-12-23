package dev.noloquideus.nothingplayer.desktop

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.playback.CrossfadePreset
import dev.noloquideus.nothingplayer.playback.crossfadeGains

@Composable fun MixerPage(library:DesktopLibrary,playing:DesktopPlaybackState,store:LibraryStore){
    val p=library.prefs
    val curve=runCatching{CrossfadePreset.valueOf(p.crossfadeCurve)}.getOrDefault(CrossfadePreset.EQUAL_POWER)
    Header("MIXER","Crossfade / independent stream overlap")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        CardPanel(Modifier.fillMaxWidth()){
            Toggle("Crossfade",p.crossfadeMs>0){store.prefs{it.copy(crossfadeMs=if(it.crossfadeMs==0L)5000L else 0L)}}
            ValueSlider("Duration seconds",p.crossfadeMs/1000f,0f..12f){v->store.prefs{it.copy(crossfadeMs=(v*1000).toLong())}}
            Choice("Curve",curve,CrossfadePreset.entries,{it.title}){store.prefs{p->p.copy(crossfadeCurve=it.name)}}
            val accent=LocalAccent.current
            val progress by animateFloatAsState(playing.crossfade?:0f,LocalMotionSettings.current.tween(MotionEffect.STUDIO_CROSSFADE))
            Canvas(Modifier.fillMaxWidth().height(220.dp).background(Color(0xff080808))){
                for(i in 0..4)drawLine(Muted.copy(alpha=.20f),Offset(0f,size.height*i/4f),Offset(size.width,size.height*i/4f))
                val a=Path();val b=Path()
                for(i in 0..100){val x=size.width*i/100f;val (out,incoming,headroom)=crossfadeGains(curve,i/100f);val y1=size.height*(1f-out*headroom);val y2=size.height*(1f-incoming*headroom);if(i==0){a.moveTo(x,y1);b.moveTo(x,y2)}else{a.lineTo(x,y1);b.lineTo(x,y2)}}
                drawPath(a,Color.White,style=Stroke(2.dp.toPx()));drawPath(b,accent,style=Stroke(2.dp.toPx()))
                if(playing.crossfade!=null)drawLine(accent,Offset(progress*size.width,0f),Offset(progress*size.width,size.height),2.dp.toPx())
            }
            Text("White: outgoing / accent: incoming / actual overlap: "+(playing.crossfade?.let{"%.0f%%".format(it*100)}?:"idle"),color=Muted)
            Text("Per-track override: "+(playing.track?.crossfadeOverride?.let{time(it)}?:"global"),color=Muted)
        }
    }
}
@Composable fun PureAudioPage(player:DesktopPlayback,playing:DesktopPlaybackState,library:DesktopLibrary){
    val requested by player.pureRequested.collectAsState()
    val status by player.pureStatus.collectAsState()
    var confirm by remember{mutableStateOf(false)}
    var probe by remember{mutableStateOf("")}
    val scope=rememberCoroutineScope()
    Header("PURE AUDIO","WASAPI exclusive / exact decoded PCM")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)){
        CardPanel(Modifier.fillMaxWidth()){
            Label(if(requested)"EXCLUSIVE REQUESTED" else "NORMAL PLAYBACK")
            Text(status,fontSize=20.sp)
            Text(playing.outputDescription,color=Muted)
            Action("CHECK ENDPOINT / FORMAT",enabled=playing.track?.remote==false){
                scope.launch{probe=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
                    runCatching{val f=pureFormat(playing.track!!);if(WindowsAudio.exclusiveSupported(library.prefs.endpoint,f.rate,f.channels))"Exact format is supported: "+f.rate+" Hz / "+f.channels+" ch"else "Endpoint rejected the exact format"}.getOrElse{it.message?:"Unsupported"}
                }}
            }
            if(probe.isNotBlank())Text(probe,color=Muted)
            Text("Endpoint: "+(runCatching{WindowsAudio.devices().firstOrNull{it.id==library.prefs.endpoint}?.name}.getOrNull()?:"System default"))
            Action(if(requested)"RETURN TO SHARED AUDIO" else "ENABLE PURE AUDIO",enabled=requested||!playing.playing,filled=true){if(requested)player.requestPure(false)else confirm=true}
            if(playing.playing&&!requested)Text(t("Pause playback to enable the mode."),color=Muted)
        }
        CardPanel(Modifier.fillMaxWidth()){
            Label("WHAT CHANGES")
            Text(t("Only exact source-rate mono/stereo 16-bit PCM formats accepted by WASAPI exclusive mode are eligible."))
            Text(t("Nothing DSP, EQ, device correction, Smart Gain, app volume, speed/pitch and crossfade are bypassed. The settings remain saved."))
            Text(t("If format or endpoint is incompatible, normal shared playback is restored. The source-to-16-bit decoder conversion and processing inside your DAC are not guaranteed bit-perfect."),color=Muted)
            Text(t("Hardware volume may be the only available volume control."),color=Color(0xffff737c))
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(t("Enable exclusive output?"))},text={Text(t("Lower the physical amplifier or device volume before proceeding. Application volume and processing will be bypassed."))},confirmButton={TextButton(onClick={player.requestPure(true);confirm=false}){Text(t("Enable"))}},dismissButton={TextButton(onClick={confirm=false}){Text(t("Cancel"))}})
}
