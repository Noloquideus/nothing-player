package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.dna.*
import dev.noloquideus.nothingplayer.equalizer.*
import java.io.File

@Composable fun AudioDnaPage(library:DesktopLibrary,store:LibraryStore,work:Work){
    val tracks=library.tracks.filterNot{it.remote}
    var firstId by remember{mutableStateOf(tracks.firstOrNull()?.id?:"")}
    var secondId by remember{mutableStateOf("")}
    val first=tracks.firstOrNull{it.id==firstId}?:tracks.firstOrNull()
    val second=tracks.firstOrNull{it.id==secondId}
    Header("AUDIO DNA","Shared Nothing Player offline analysis / measured loudness and estimated features")
    if(first==null){Text("Import local music first.",color=Muted);return}
    val choices=tracks.map{it.id}
    Choice("Track",first.id,choices,{id->tracks.firstOrNull{it.id==id}?.title?:id}){firstId=it}
    Row(Modifier.padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Action("ANALYZE TRACK",filled=true){work("Analyzing original PCM..."){val t=MetadataServices.measure(first);store.edit(t);"Audio DNA stored"}}
        Action("ANALYZE MISSING"){work("Analyzing up to 100 unmeasured tracks..."){
            var done=0;tracks.filter{it.dna==null}.take(100).forEach{t->runCatching{MetadataServices.measure(t)}.onSuccess{store.edit(it);done++}}
            "Analyzed "+done+" tracks"
        }}
        Choice("Compare",secondId,listOf("")+choices.filter{it!=first.id},{id->tracks.firstOrNull{it.id==id}?.title?:"None"}){secondId=it}
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
        val features=first.dna
        if(features==null)CardPanel(Modifier.fillMaxWidth()){Text("No analysis yet. Analyze the entire audio file to calculate its profile.",color=Muted)}
        else{
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                CardPanel(Modifier.weight(1f)){Label("TEMPO");Text(if(features.bpm>0)features.bpm.toString()+" BPM" else "Unknown",fontSize=26.sp);Text("Estimated confidence: %.0f%%".format(features.bpmConfidence*100),color=Muted)}
                CardPanel(Modifier.weight(1f)){Label("KEY");Text(features.musicalKey.ifBlank{"Unknown"},fontSize=26.sp);Text("Estimated confidence: %.0f%%".format(features.keyConfidence*100),color=Muted)}
                CardPanel(Modifier.weight(1f)){Label("MEASURED LOUDNESS");Text(features.integratedLufsMeasured?.let{"%.1f LUFS".format(it)}?:"Unavailable",fontSize=22.sp);Text("True peak "+(features.truePeakDbtpMeasured?.toString()?:"unknown")+" / LRA "+(features.loudnessRangeLuMeasured?.toString()?:"unknown"),color=Muted)}
            }
            CardPanel(Modifier.fillMaxWidth()){Label("WAVEFORM / ORIGINAL PCM");val bars=features.waveformBars();Canvas(Modifier.fillMaxWidth().height(100.dp)){bars.forEachIndexed{i,v->val x=(i+.5f)*size.width/bars.size;val h=size.height*v.coerceIn(0,100)/100f;drawLine(Color(0xffff101b),Offset(x,size.height/2-h/2),Offset(x,size.height/2+h/2),strokeWidth=(size.width/bars.size*.55f).coerceAtLeast(1f))}}}
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                CardPanel(Modifier.weight(1f)){Label("FEATURES / ESTIMATED")
                    listOf("Energy" to features.energy,"Bass" to features.bass,"Brightness" to features.brightness,"Warmth" to features.warmth,"Dynamics" to features.dynamic,"Rhythm" to features.rhythmic,"Atmosphere" to features.atmospheric).forEach{(n,v)->Text(n+" / "+v,color=Muted,fontSize=12.sp);LinearProgressIndicator(progress={v.coerceIn(0,100)/100f},modifier=Modifier.fillMaxWidth(),color=LocalAccent.current)}
                }
                CardPanel(Modifier.weight(1f)){
                    Label("EXTENDED TRAITS / HEURISTIC")
                    Text(features.mood,fontSize=18.sp)
                    listOf("Acousticness" to features.acousticness,"Danceability" to features.danceability,"Instrumentalness" to features.instrumentalness,"Liveness" to features.liveness,"Speechiness" to features.speechiness,"Valence" to features.valence).forEach{(n,v)->Text(n+" / "+v,color=Muted,fontSize=12.sp)}
                    Text("Local estimates, not identified vocals, genre or ground truth.",color=Muted,fontSize=11.sp)
                }
            }
            second?.dna?.let{other->val comparison=compareAudioDna(features,other)
                CardPanel(Modifier.fillMaxWidth()){Label("COMPARISON / "+second.title)
                    Text("Similarity %.0f%% / coverage %.0f%%".format(comparison.similarity,comparison.coverage*100),fontSize=25.sp)
                    Text("Harmonic compatibility: "+if(comparison.harmonicKnown)"%.0f%%".format(comparison.harmonicCompatibility*100) else "unknown")
                    Text("Tempo difference: "+if(comparison.tempoKnown)comparison.tempoDifference.toString()+" BPM" else "unknown",color=Muted)
                    comparison.metricDifferences.take(12).forEach{metric->Text(metric.metric+" / %.2f vs %.2f".format(metric.firstValue,metric.secondValue),color=Muted)}
                }
            }
            if(second!=null&&second.dna==null)Action("ANALYZE SECOND TRACK"){work("Analyzing comparison track..."){store.edit(MetadataServices.measure(second));"Comparison ready"}}
        }
    }
}

@Composable fun AcousticLabPage(library:DesktopLibrary,store:LibraryStore,work:Work){
    var file by remember{mutableStateOf<File?>(null)}
    var target by remember{mutableStateOf(AutoEqRustNative.Target.HEADPHONES)}
    var filters by remember{mutableStateOf(10f)}
    var boost by remember{mutableStateOf(6f)}
    val p=library.prefs
    Header("ACOUSTIC LAB","Original AutoEQ optimizer / output-specific correction")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        CardPanel(Modifier.fillMaxWidth()){
            Label("MEASURED FREQUENCY RESPONSE")
            Text("Import a CSV or TXT with frequency (Hz) and measured dB columns. The native AutoEQ optimizer calculates parametric correction.",color=Muted)
            Action("SELECT RESPONSE FILE"){chooseFiles(extensions=arrayOf("csv","txt")){file=it.first()}}
            Text(file?.name?:"No measurement selected",color=Muted)
            Choice("Target",target,AutoEqRustNative.Target.entries){target=it}
            ValueSlider("Filter count",filters,1f..16f){filters=it}
            ValueSlider("Maximum boost dB",boost,1f..12f){boost=it}
            Action("OPTIMIZE AND SAVE PROFILE",enabled=file!=null,filled=true){val selected=file?:return@Action;work("Running AutoEQ Rust optimizer..."){
                val rows=selected.readLines().mapNotNull{line->val values=line.trim().split(Regex("[,;\\s]+"));val hz=values.getOrNull(0)?.toFloatOrNull();val db=values.getOrNull(1)?.toFloatOrNull();if(hz!=null&&db!=null&&hz.isFinite()&&db.isFinite()&&hz in 20f..20000f)hz to db else null}.distinctBy{it.first}.sortedBy{it.first}
                require(rows.size in 10..10000){"Expected frequency/dB rows"}
                val result=AutoEqRustNative.optimize(rows.map{it.first}.toFloatArray(),rows.map{it.second}.toFloatArray(),AutoEqRustNative.Options(filters.toInt(),boost,48000,target,1000))?:error("Native AutoEQ rejected this response")
                require(result.isNotEmpty()&&result.size%3==0)
                val bands=result.toList().chunked(3)
                val eq=EqualizerSettings(enabled=true,preset=EqualizerPreset.CUSTOM,gains=bands.map{(it[1]/12f).coerceIn(-1f,1f)},frequenciesHz=bands.map{it[0]},q=bands.map{it[2].coerceIn(.1f,10f)},filterTypes=bands.map{ParametricFilterType.BELL},bandEnabled=bands.map{true},preampDb=0f)
                store.prefs{prefs->prefs.copy(deviceProfiles=prefs.deviceProfiles.filterNot{it.endpoint==prefs.endpoint}+DesktopDeviceProfile(prefs.endpoint,selected.nameWithoutExtension,EqualizerSettingsCodec.encode(eq)),correctionEnabled=true)}
                "AutoEQ created "+bands.size+" correction filters for selected output"
            }}
        }
        CardPanel(Modifier.fillMaxWidth()){
            Label("DEVICE PROFILES / INDEPENDENT CORRECTION")
            Toggle("Apply profile for selected Windows output",p.correctionEnabled){enabled->store.prefs{it.copy(correctionEnabled=enabled)}}
            if(p.deviceProfiles.isEmpty())Text("No saved correction profile.",color=Muted)
            p.deviceProfiles.forEach{profile->
                Text(profile.name+" / "+if(profile.endpoint==p.endpoint)"selected output" else "other output")
                val eq=EqualizerSettingsCodec.decode(profile.eq)
                Text(eq.gains.size.toString()+" filters",color=Muted)
                ValueSlider("Strength",profile.strength,0f..1f){v->store.prefs{it.copy(deviceProfiles=it.deviceProfiles.map{x->if(x.endpoint==profile.endpoint)x.copy(strength=v)else x})}}
                Action("REMOVE PROFILE"){store.prefs{it.copy(deviceProfiles=it.deviceProfiles.filterNot{x->x.endpoint==profile.endpoint})}}
            }
        }
    }
}
