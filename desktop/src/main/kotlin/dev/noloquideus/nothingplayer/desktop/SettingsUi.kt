package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.glyph.AudioAnalysisFrame
import dev.noloquideus.nothingplayer.progress.ProgressBarStyle
import dev.noloquideus.nothingplayer.progress.ProgressReactionMode
import java.io.File
import kotlin.math.sin

@Composable fun SettingsPage(library:DesktopLibrary,store:LibraryStore,player:DesktopPlayback,work:Work){
    val p=library.prefs
    var devices by remember{mutableStateOf(listOf(AudioEndpoint("","System default")))}
    var colorText by remember(p.accent){mutableStateOf("%06X".format(p.accent and 0xffffff))}
    var bgText by remember(p.background){mutableStateOf("%06X".format(p.background and 0xffffff))}
    var panelText by remember(p.panel){mutableStateOf("%06X".format(p.panel and 0xffffff))}
    var themeName by remember{mutableStateOf("")}
    LaunchedEffect(Unit){devices=runCatching{WindowsAudio.devices()}.getOrDefault(devices)}
    Header("SETTINGS","Windows configuration / previews / backup")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp)){
            CardPanel(Modifier.weight(1f)){
                Label("PLAYBACK")
                Choice("Output",devices.firstOrNull{it.id==p.endpoint}?:devices.first(),devices,{it.name}){device->
                    store.prefs{it.copy(endpoint=device.id)};player.state.value.track?.takeIf{!it.radio}?.let{player.seek(player.state.value.positionMs)}
                }
                Action("REFRESH DEVICES"){devices=runCatching{WindowsAudio.devices()}.getOrDefault(devices)}
                ValueSlider("Crossfade seconds",p.crossfadeMs/1000f,0f..12f){v->store.prefs{it.copy(crossfadeMs=(v*1000).toLong())}}
                Choice("Repeat",p.repeat,listOf("Off","All","Track")){v->store.prefs{it.copy(repeat=v)}}
                Toggle("Shuffle",p.shuffle){v->store.prefs{it.copy(shuffle=v)}}
                Text("Speed / Pitch",color=Muted)
                var speed by remember(p.speed){mutableStateOf(p.speed)}
                var pitch by remember(p.pitch){mutableStateOf(p.pitch)}
                ValueSlider("Speed",speed,.5f..2f){speed=it}
                ValueSlider("Pitch semitones",pitch,-12f..12f){pitch=it}
                Action("APPLY SPEED / PITCH"){player.setSpeedPitch(speed,pitch)}
                Action("RESET SPEED"){player.setSpeedPitch(1f,0f)}
            }
            CardPanel(Modifier.weight(1f)){
                Label("APPEARANCE")
                OutlinedTextField(colorText,{colorText=it},label={Text("Accent RGB HEX")},singleLine=true)
                Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){Action("APPLY",enabled=colorText.removePrefix("#").matches(Regex("[0-9a-fA-F]{6}"))){store.prefs{it.copy(accent=colorText.removePrefix("#").toInt(16) or 0xff000000.toInt())}}
                    Action("RED"){store.prefs{it.copy(accent=0xffff101b.toInt())}}
                    Action("WHITE"){store.prefs{it.copy(accent=0xffdddddd.toInt())}}
                }
                OutlinedTextField(bgText,{bgText=it},label={Text("Background RGB HEX")},singleLine=true)
                OutlinedTextField(panelText,{panelText=it},label={Text("Panel RGB HEX")},singleLine=true)
                Action("APPLY SURFACES",enabled=bgText.removePrefix("#").matches(Regex("[0-9a-fA-F]{6}"))&&panelText.removePrefix("#").matches(Regex("[0-9a-fA-F]{6}"))){store.prefs{it.copy(background=bgText.removePrefix("#").toInt(16) or 0xff000000.toInt(),panel=panelText.removePrefix("#").toInt(16) or 0xff000000.toInt())}}
                OutlinedTextField(themeName,{themeName=it},label={Text("Theme preset name")},singleLine=true)
                Action("SAVE THEME",enabled=themeName.isNotBlank()){val name=themeName.trim();store.prefs{it.copy(themes=it.themes.filterNot{t->t.name==name}+DesktopTheme(name,it.accent,it.background,it.panel,it.progressStyle,it.reactionMode,it.reactionIntensity,it.liveCover,it.coverLighting,it.motion))};themeName=""}
                if(p.themes.isNotEmpty())Choice("Theme","Choose",listOf("Choose")+p.themes.map{it.name}){name->p.themes.firstOrNull{it.name==name}?.let{t->store.prefs{it.copy(accent=t.accent,background=t.background,panel=t.panel,progressStyle=t.progressStyle,reactionMode=t.reactionMode,reactionIntensity=t.intensity,liveCover=t.liveCover,coverLighting=t.coverLighting,motion=t.motion)}}}
                Action("RESET THEME"){store.prefs{it.copy(accent=0xffff101b.toInt(),background=0xff080808.toInt(),panel=0xff181818.toInt(),progressStyle="WAVEFORM",reactionMode="PLAYED",reactionIntensity=1f,liveCover=true,coverLighting=true,motion=true)}}
            }
        }
        CardPanel(Modifier.fillMaxWidth()){
            Label("MOTION AND VISUALS / PREVIEW")
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Choice("Progress",p.progressStyle,ProgressBarStyle.entries.map{it.name}){v->store.prefs{it.copy(progressStyle=v)}}
                Choice("Reaction",p.reactionMode,ProgressReactionMode.entries.map{it.name}){v->store.prefs{it.copy(reactionMode=v)}}
            }
            ValueSlider("Intensity",p.reactionIntensity,.5f..2f){v->store.prefs{it.copy(reactionIntensity=v)}}
            Toggle("Live cover",p.liveCover){v->store.prefs{it.copy(liveCover=v)}}
            Toggle("Cover lighting",p.coverLighting){v->store.prefs{it.copy(coverLighting=v)}}
            Toggle("Animate cover and preview",p.motion){v->store.prefs{it.copy(motion=v)}}
            val demo=DesktopPlaybackState(DesktopTrack("preview","","Preview",durationMs=10000),true,5500,signal=AudioAnalysisFrame(
                spectrum=List(48){(.5f+.4f*sin(it*.6f)).coerceIn(0f,1f)},waveform=List(96){.5f*sin(it*.26f)},rms=.4f,bass=.6f))
            AudioCanvas(demo,p,Modifier.fillMaxWidth().height(100.dp))
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
            CardPanel(Modifier.weight(1f)){
                Label("BACKUP AND TRANSFER")
                Text("JSON saves library metadata and presets, or ZIP contains local media files. Credentials are excluded.")
                Action("EXPORT METADATA"){saveFile("nothing-library.json"){file->work("Exporting metadata..."){store.export(file);"Exported "+file.name}}}
                Action("IMPORT METADATA"){chooseFiles(extensions=arrayOf("json")){files->work("Importing metadata..."){store.importManifest(files.first());"Metadata imported"}}}
                Action("EXPORT PORTABLE ZIP"){saveFile("nothing-library.zip"){file->work("Packing local media..."){BackupArchive.export(store,file);"Library archive saved"}}}
                Action("IMPORT PORTABLE ZIP"){chooseFiles(extensions=arrayOf("zip")){files->work("Restoring library..."){val n=BackupArchive.import(store,files.first());"Restored "+n+" local tracks"}}}
                Text("Data folder: "+store.root.absolutePath,color=Muted)
                Action("OPEN DATA FOLDER"){java.awt.Desktop.getDesktop().open(store.root)}
            }
            CardPanel(Modifier.weight(1f)){
                Label("DIAGNOSTICS")
                Text("Nothing Player Desktop 0.1.0 / Windows x64")
                Text("Native runtime: "+DesktopRuntime.directory.name,color=Muted)
                Text("WASAPI shared / FFmpeg decoder / JVM core")
                Action("PROJECT ON GITHUB"){java.awt.Desktop.getDesktop().browse(java.net.URI("https://github.com/Noloquideus/nothing-player"))}
                Text("Phone Glyph hardware, Android AudioFX and Android permission settings are not available on Windows.",color=Muted)
            }
        }
    }
}
