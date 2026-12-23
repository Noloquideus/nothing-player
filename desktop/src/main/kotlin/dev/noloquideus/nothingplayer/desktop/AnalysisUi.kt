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
    if(first==null){Text(t("Import local music first."),color=Muted);return}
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
        if(features==null)CardPanel(Modifier.fillMaxWidth()){Text(t("No analysis yet. Analyze the entire audio file to calculate its profile."),color=Muted)}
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
                    Text(t("Local estimates, not identified vocals, genre or ground truth."),color=Muted,fontSize=11.sp)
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
    var search by remember{mutableStateOf("")}
    var source by remember{mutableStateOf(DeviceCatalogSource.AUTO_EQ)}
    var results by remember{mutableStateOf<List<RemoteDeviceProfile>>(emptyList())}
    var compared by remember{mutableStateOf<String?>(null)}
    val catalog=remember{DeviceProfileCatalogRepository()}
    val p=library.prefs
    fun save(title:String,settings:EqualizerSettings,pairs:List<Pair<Float,Float>> = emptyList(),sourceName:String="USER"){
        val profile=DesktopDeviceProfile(p.endpoint,title,EqualizerSettingsCodec.encode(settings),frequencies=pairs.map{it.first},response=pairs.map{it.second},source=sourceName)
        store.prefs{it.copy(deviceProfiles=it.deviceProfiles+profile,activeDeviceProfile=profile.id,correctionEnabled=true)}
    }
    Header("ACOUSTIC LAB","Original AutoEQ optimizer / device catalog / measured response")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        CardPanel(Modifier.fillMaxWidth()){
            Label("DISCOVER DEVICE PROFILES")
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Choice("Catalog",source,DeviceCatalogSource.entries,{it.label}){source=it}
                OutlinedTextField(search,{search=it},label={Text(t("Headphone or speaker model"))},modifier=Modifier.weight(1f),singleLine=true)
                Action("SEARCH CATALOG",enabled=search.length>=2){work("Loading catalog..."){results=catalog.search(source,search);results.size.toString()+" profiles"}}
            }
            results.take(40).forEach{item->Row(verticalAlignment=Alignment.CenterVertically){Text(item.name+" / "+item.source.label,Modifier.weight(1f));Action("IMPORT"){work("Downloading correction profile..."){
                val raw=catalog.download(item)
                val parsed=DeviceProfileImporter.parse(item.name+" "+item.source.label,raw,AutoEqRustNative.Options(filters.toInt(),boost,48000,target,1000));save(parsed.name,parsed.settings,sourceName=item.source.name);"Imported verified filter format"
            }}}}
            Action("IMPORT PEQ / OPRA PRESET"){chooseFiles(extensions=arrayOf("txt","json")){files->work("Parsing preset..."){val f=files.first();require(f.length()<=4_000_000);val parsed=DeviceProfileImporter.parse(f.name,f.readText());save(parsed.name,parsed.settings,sourceName=parsed.source.name);"Preset imported"}}}
        }
        CardPanel(Modifier.fillMaxWidth()){
            Label("MEASURED FREQUENCY RESPONSE / TARGET")
            Text(t("Import a CSV or TXT with frequency (Hz) and measured dB columns. The native AutoEQ optimizer calculates parametric correction."),color=Muted)
            Action("SELECT RESPONSE FILE"){chooseFiles(extensions=arrayOf("csv","txt","frd","json")){file=it.first()}}
            Text(file?.name?:t("No measurement selected"),color=Muted)
            Choice("Target",target,AutoEqRustNative.Target.entries){target=it}
            ValueSlider("Filter count",filters,1f..16f){filters=it}
            ValueSlider("Maximum boost dB",boost,1f..12f){boost=it}
            Action("OPTIMIZE AND SAVE PROFILE",enabled=file!=null,filled=true){val selected=file?:return@Action;work("Running AutoEQ Rust optimizer..."){
                require(selected.length()<=8_000_000)
                val raw=selected.readText()
                val measurement=DeviceProfileImporter.parseMeasurementData(selected.name,raw,AutoEqRustNative.Options(filters.toInt(),boost,48000,target,1000))
                save(measurement.name,measurement.profile.settings,measurement.pairs)
                "AutoEQ created "+measurement.profile.settings.gains.size+" correction filters for selected output"
            }}
        }
        CardPanel(Modifier.fillMaxWidth()){
            Label("DEVICE PROFILES / INDEPENDENT CORRECTION")
            Toggle("Apply profile for selected Windows output",p.correctionEnabled){enabled->store.prefs{it.copy(correctionEnabled=enabled)}}
            if(p.deviceProfiles.isEmpty())Text(t("No saved correction profile."),color=Muted)
            p.deviceProfiles.forEach{profile->
                Text(profile.name+" / "+profile.source+" / "+if(profile.endpoint==p.endpoint)"selected output" else "other output")
                val eq=EqualizerSettingsCodec.decode(profile.eq)
                Text(eq.gains.size.toString()+" filters / preamp "+eq.preampDb+" dB",color=Muted)
                ValueSlider("Strength",profile.strength,0f..1f){v->store.prefs{it.copy(deviceProfiles=it.deviceProfiles.map{x->if(x.id==profile.id)x.copy(strength=v)else x})}}
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Action(if(p.activeDeviceProfile==profile.id)"ACTIVE" else "ACTIVATE",enabled=profile.endpoint==p.endpoint){store.prefs{it.copy(activeDeviceProfile=profile.id,correctionEnabled=true)}}
                    Action("BIND CURRENT OUTPUT"){store.prefs{it.copy(deviceProfiles=it.deviceProfiles.map{x->if(x.id==profile.id)x.copy(endpoint=it.endpoint)else x},activeDeviceProfile=profile.id)}}
                    Action("COMPARE CURVE"){compared=profile.id}
                    Action("EXPORT PEQ"){saveFile(profile.name.replace(Regex("[^A-Za-z0-9._ -]"),"_")+".txt"){out->work("Exporting PEQ..."){out.writeText("Preamp: "+eq.preampDb+" dB\n"+eq.gains.indices.joinToString("\n"){i->"Filter "+(i+1)+": "+(if(eq.bandEnabled[i])"ON"else "OFF")+" "+when(eq.filterTypes[i]){ParametricFilterType.LOW_SHELF->"LSC";ParametricFilterType.HIGH_SHELF->"HSC";else->"PK"}+" Fc "+eq.frequenciesHz[i]+" Hz Gain "+eq.gains[i]*12+" dB Q "+eq.q[i]});"Exported PEQ"}}}
                    Action("REMOVE PROFILE"){store.prefs{it.copy(deviceProfiles=it.deviceProfiles.filterNot{x->x.id==profile.id},activeDeviceProfile=it.activeDeviceProfile.takeUnless{x->x==profile.id})}}
                }
            }
        }
        p.deviceProfiles.firstOrNull{it.id==compared}?.let{pr->CardPanel(Modifier.fillMaxWidth()){
            Label("CORRECTION CURVE / "+pr.name)
            EqualizerCurve(EqualizerSettingsCodec.decode(pr.eq),MotionEffect.STUDIO_ACOUSTIC,Modifier.fillMaxWidth().height(100.dp))
            val eq=EqualizerSettingsCodec.decode(pr.eq);val color=LocalAccent.current
            Canvas(Modifier.fillMaxWidth().height(170.dp)){
                val n=200;var previous:Offset?=null
                for(i in 0..n){val hz=(20.0*Math.pow(1000.0,i.toDouble()/n)).toFloat();val db=FrequencyResponseCalculator.responseDb(eq,hz);val point=Offset(size.width*i/n,size.height*(.5f-db.coerceIn(-18f,18f)/36f));previous?.let{drawLine(color,it,point,strokeWidth=2.dp.toPx())};previous=point}
                drawLine(Color.Gray,Offset(0f,size.height/2),Offset(size.width,size.height/2))
                if(pr.frequencies.size==pr.response.size&&pr.frequencies.isNotEmpty()){
                    val min=pr.response.minOrNull()?:0f;val span=((pr.response.maxOrNull()?:min)-min).coerceAtLeast(1f)
                    var old:Offset?=null;pr.frequencies.zip(pr.response).forEach{(hz,db)->val point=Offset((kotlin.math.log10(hz/20f)/3f).coerceIn(0f,1f)*size.width,size.height*(1f-(db-min)/span));old?.let{drawLine(Color.White,it,point,strokeWidth=1.dp.toPx())};old=point}
                }
            }
            Text("Accent: EQ response / white: saved measurement normalized for display",color=Muted,fontSize=11.sp)
        }}
    }
}
