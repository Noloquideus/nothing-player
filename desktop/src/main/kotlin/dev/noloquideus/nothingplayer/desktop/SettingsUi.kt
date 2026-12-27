package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.Alignment
import dev.noloquideus.nothingplayer.progress.ProgressSegmentStyle
import dev.noloquideus.nothingplayer.glyph.LiveCoverBands
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.glyph.AudioAnalysisFrame
import dev.noloquideus.nothingplayer.progress.ProgressBarStyle
import dev.noloquideus.nothingplayer.progress.ProgressReactionMode
import java.io.File
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@Composable fun SettingsPage(library:DesktopLibrary,store:LibraryStore,player:DesktopPlayback,work:Work){
    val p=library.prefs
    var devices by remember{mutableStateOf(listOf(AudioEndpoint("","System default")))}
    var colorText by remember(p.accent){mutableStateOf("%06X".format(p.accent and 0xffffff))}
    var bgText by remember(p.background){mutableStateOf("%06X".format(p.background and 0xffffff))}
    var panelText by remember(p.panel){mutableStateOf("%06X".format(p.panel and 0xffffff))}
    var themeName by remember{mutableStateOf("")}
    var restorePrefs by remember{mutableStateOf(false)}
    var release by remember{mutableStateOf<WindowsRelease?>(null)}
    val scope=rememberCoroutineScope()
    suspend fun refreshDevices(){val updated=withContext(Dispatchers.IO){runCatching{WindowsAudio.devices()}.getOrNull()};if(!updated.isNullOrEmpty())devices=updated}
    LaunchedEffect(Unit){refreshDevices()}
    Header("SETTINGS","Windows configuration / previews / backup")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp)){
            CardPanel(Modifier.weight(1f)){
                Choice("Language / Язык",p.language,listOf("EN","RU"),{if(it=="RU")"Русский"else "English"}){v->store.prefs{it.copy(language=v)}}
                Label("PLAYBACK")
                Toggle("Resume if previously playing",p.resumeAfterRestart){v->store.prefs{it.copy(resumeAfterRestart=v)}}
                Toggle("Keep playing in notification area when closed",p.trayOnClose){v->store.prefs{it.copy(trayOnClose=v)}}
                Choice("Output",devices.firstOrNull{it.id==p.endpoint}?:devices.first(),devices,{it.name}){device->
                    player.selectEndpoint(device.id)
                }
                Action("REFRESH DEVICES"){scope.launch{refreshDevices()}}
                ValueSlider("Crossfade seconds",p.crossfadeMs/1000f,0f..12f){v->store.prefs{it.copy(crossfadeMs=(v*1000).toLong())}}
                Choice("Repeat",p.repeat,listOf("Off","All","Track")){v->store.prefs{it.copy(repeat=v)}}
                Toggle("Shuffle",p.shuffle){v->store.prefs{it.copy(shuffle=v)}}
                Text(t("Speed / Pitch"),color=Muted)
                var speed by remember(p.speed){mutableStateOf(p.speed)}
                var pitch by remember(p.pitch){mutableStateOf(p.pitch)}
                ValueSlider("Speed",speed,.5f..2f){speed=it}
                ValueSlider("Pitch semitones",pitch,-12f..12f){pitch=it}
                Action("APPLY SPEED / PITCH"){player.setSpeedPitch(speed,pitch)}
                Action("RESET SPEED"){player.setSpeedPitch(1f,0f)}
            }
            CardPanel(Modifier.weight(1f)){
                Label("APPEARANCE")
                OutlinedTextField(colorText,{colorText=it},label={Text(t("Accent RGB HEX"))},singleLine=true)
                Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){Action("APPLY",enabled=colorText.removePrefix("#").matches(Regex("[0-9a-fA-F]{6}"))){store.prefs{it.copy(accent=colorText.removePrefix("#").toInt(16) or 0xff000000.toInt())}}
                    Action("RED"){store.prefs{it.copy(accent=0xffff101b.toInt())}}
                    Action("WHITE"){store.prefs{it.copy(accent=0xffdddddd.toInt())}}
                }
                OutlinedTextField(bgText,{bgText=it},label={Text(t("Background RGB HEX"))},singleLine=true)
                OutlinedTextField(panelText,{panelText=it},label={Text(t("Panel RGB HEX"))},singleLine=true)
                Action("APPLY SURFACES",enabled=bgText.removePrefix("#").matches(Regex("[0-9a-fA-F]{6}"))&&panelText.removePrefix("#").matches(Regex("[0-9a-fA-F]{6}"))){store.prefs{it.copy(background=bgText.removePrefix("#").toInt(16) or 0xff000000.toInt(),panel=panelText.removePrefix("#").toInt(16) or 0xff000000.toInt())}}
                OutlinedTextField(themeName,{themeName=it},label={Text(t("Theme preset name"))},singleLine=true)
                Action("SAVE THEME",enabled=themeName.isNotBlank()){val name=themeName.trim();store.prefs{it.copy(themes=it.themes.filterNot{t->t.name==name}+it.theme(name))};themeName=""}
                if(p.themes.isNotEmpty())Choice("Theme","Choose",listOf("Choose")+p.themes.map{it.name}){name->p.themes.firstOrNull{it.name==name}?.let{t->store.prefs{it.applyTheme(t)}}}
                Action("RESET THEME"){store.prefs{it.copy(accent=0xffff101b.toInt(),background=0xff080808.toInt(),panel=0xff181818.toInt(),progressStyle="WAVEFORM",reactionMode="PLAYED",reactionIntensity=1f,liveCover=true,coverLighting=true,motion=true)}}
            }
        }
        CardPanel(Modifier.fillMaxWidth()){
            Label("MOTION AND VISUALS / PREVIEW")
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Choice("Progress",p.progressStyle,ProgressBarStyle.entries.map{it.name}){v->store.prefs{it.copy(progressStyle=v)}}
                Choice("Reaction",p.reactionMode,ProgressReactionMode.entries.map{it.name}){v->store.prefs{it.copy(reactionMode=v)}}
                Choice("Segments",p.progressSegment,ProgressSegmentStyle.entries.map{it.name}){v->store.prefs{it.copy(progressSegment=v)}}
            }
            ValueSlider("Intensity",p.reactionIntensity,.5f..2f){v->store.prefs{it.copy(reactionIntensity=v)}}
            ColorPicker("Progress RGB",p.progressColor,store,p){v->store.prefs{it.copy(progressColor=v)}}
            Action("RESET PROGRESS"){store.prefs{it.copy(progressColor=0xffff101b.toInt(),progressSegment="DOT",progressStyle="WAVEFORM",reactionIntensity=1f,reactionMode="PLAYED")}}
            Toggle("Live cover",p.liveCover){v->store.prefs{it.copy(liveCover=v)}}
            Toggle("Cover lighting",p.coverLighting){v->store.prefs{it.copy(coverLighting=v)}}
            Toggle("Animate cover and preview",p.motion){v->store.prefs{it.copy(motion=v)}}
            Choice("Cover style",p.liveCoverStyle,listOf("OFF","PULSE","HALO","MATRIX")){v->store.prefs{it.copy(liveCoverStyle=v)}}
            Toggle("Synchronize with progress",p.syncCover){v->store.prefs{it.copy(syncCover=v)}}
            if(!p.syncCover){ValueSlider("Cover sensitivity",p.liveCoverSensitivity,.25f..2f){v->store.prefs{it.copy(liveCoverSensitivity=v)}};ColorPicker("Cover RGB",p.liveCoverColor,store,p){v->store.prefs{it.copy(liveCoverColor=v)}}}
            val phase=if(p.motion)rememberInfiniteTransition(label="preview").animateFloat(0f,6.283f,infiniteRepeatable(tween(1900,easing=LinearEasing)),label="demo").value else 0f
            val demo=DesktopPlaybackState(DesktopTrack("preview","","Preview",durationMs=10000),true,5500,signal=AudioAnalysisFrame(
                spectrum=List(48){(.5f+.4f*sin(it*.6f+phase)).coerceIn(0f,1f)},waveform=List(96){.5f*sin(it*.26f+phase)},rms=.4f,bass=.6f,coverBands=LiveCoverBands((.5f+.42f*sin(phase)).coerceIn(0f,1f),.5f,(.5f+.4f*sin(phase*2)).coerceIn(0f,1f))))
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Box(Modifier.size(120.dp)){Cover(demo.track,Modifier.fillMaxSize());LiveCoverOverlay(demo,p,Modifier.fillMaxSize())}
                AudioCanvas(demo,p,Modifier.weight(1f).height(110.dp))
            }
            Label("RECOGNITION BUTTON / PREVIEW")
            val recognition=RecognitionButtonStyle.fromStored(p.recognitionStyle)
            var previewStage by remember{mutableStateOf(RecognitionStage.LISTENING)}
            Choice("Style",recognition,RecognitionButtonStyle.entries,{it.title}){v->store.prefs{it.copy(recognitionStyle=v.name)}}
            Choice("Stage",previewStage,RecognitionStage.entries){previewStage=it}
            Box(Modifier.fillMaxWidth().height(170.dp),contentAlignment=Alignment.Center){RecognitionButton(recognition,previewStage,Modifier.size(155.dp),demo=true)}
            Action("RESET RECOGNITION"){store.prefs{it.copy(recognitionStyle="MATRIX")}}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
            CardPanel(Modifier.weight(1f)){
                Label("BACKUP AND TRANSFER")
                Text(t("JSON saves library metadata and presets, or ZIP contains local media files. Credentials are excluded."))
                Action("EXPORT METADATA"){saveFile("nothing-library.json"){file->work("Exporting metadata..."){store.export(file);"Exported "+file.name}}}
                Action("IMPORT METADATA"){chooseFiles(extensions=arrayOf("json")){files->work("Importing metadata..."){store.importManifest(files.first());"Metadata imported"}}}
                Action("EXPORT PORTABLE ZIP"){saveFile("nothing-library.zip"){file->work("Packing local media..."){BackupArchive.export(store,file);"Library archive saved"}}}
                Toggle("Restore appearance, DSP and other settings from ZIP",restorePrefs){restorePrefs=it}
                Action("IMPORT PORTABLE ZIP"){chooseFiles(extensions=arrayOf("zip")){files->work("Restoring library..."){val n=BackupArchive.import(store,files.first(),restorePrefs);"Restored "+n+" local tracks"}}}
                Toggle("Automatic daily backup while app is open",p.autoBackupEnabled){v->store.prefs{it.copy(autoBackupEnabled=v)}}
                Action("CHOOSE BACKUP DESTINATION"){chooseFiles(directory=true){files->store.prefs{it.copy(autoBackupFolder=files.first().absolutePath)}}}
                Text(p.autoBackupFolder?:"No backup destination",color=Muted)
                Label("ANDROID BACKUP FOLDER TRANSFER")
                Action("IMPORT ANDROID BACKUP"){chooseFiles(directory=true){files->work("Verifying Android backup..."){val n=AndroidBackup.import(store,files.first());"Imported or matched "+n+" tracks"}}}
                Action("EXPORT ANDROID BACKUP"){chooseFiles(directory=true){files->work("Writing Android-compatible backup folder..."){val out=AndroidBackup.export(store,files.first());"Backup saved: "+out.absolutePath}}}
                Text("Data folder: "+store.root.absolutePath,color=Muted)
                Action("OPEN DATA FOLDER"){java.awt.Desktop.getDesktop().open(store.root)}
            }
            CardPanel(Modifier.weight(1f)){
                Label("BROWSER CONNECTION")
                Text(t("Control the open Windows player from Chrome or Firefox. Connection is local and opt-in."),color=Muted,fontSize=12.sp)
                Text(t(if(p.browserBridgeEnabled)"Browser connection enabled" else "Browser connection disabled"))
                Action(if(p.browserBridgeEnabled)"REPAIR BROWSER REGISTRATION" else "ENABLE BROWSER CONNECTION",filled=!p.browserBridgeEnabled){work("Registering browser companion..."){BrowserBridgeRegistration.install(store.root);store.prefs{it.copy(browserBridgeEnabled=true)};"Browser connection enabled"}}
                if(p.browserBridgeEnabled)Action("DISABLE BROWSER CONNECTION"){store.prefs{it.copy(browserBridgeEnabled=false)}}
                Spacer(Modifier.height(8.dp))
                Label("DIAGNOSTICS")
                Text("Nothing Player Desktop "+WindowsUpdates.currentVersion+" / Windows x64")
                Text("Native runtime: "+DesktopRuntime.directory.name,color=Muted)
                Text(t("WASAPI shared / FFmpeg decoder / JVM core"))
                Action("CHECK FOR UPDATES"){work("Checking GitHub release..."){val info=WindowsUpdates.lookup();release=info;if(WindowsUpdates.newer(info.version,WindowsUpdates.currentVersion)&&info.installer!=null)"Windows update available: "+info.version else if(info.installer==null)"Latest release has no Windows installer yet" else "Installed version is current"}}
                release?.let{info->Text(info.version,color=Muted);Action("OPEN RELEASE"){java.awt.Desktop.getDesktop().browse(java.net.URI(info.url))};if(info.installer!=null&&WindowsUpdates.newer(info.version,WindowsUpdates.currentVersion)){Action("DOWNLOAD WINDOWS INSTALLER"){java.awt.Desktop.getDesktop().browse(java.net.URI(info.installer))};info.installerHash?.let{Text(it,color=Muted,fontSize=10.sp)}}}
                Action("EXPORT DIAGNOSTICS"){saveFile("nothing-diagnostics.txt"){file->work("Exporting diagnostic report..."){
                    val stats=dev.noloquideus.nothingplayer.equalizer.DspPerformanceMonitor.snapshot.value
                    file.writeText("Nothing Player "+WindowsUpdates.currentVersion+" / "+System.getProperty("os.name")+"\nJava "+System.getProperty("java.version")+"\nDSP p95="+stats.p95Ms+" ms; deadline misses="+stats.deadlineMisses+"; FIFO="+stats.fifoOccupancy+"; latency="+stats.latencyMs+" ms\nLibrary tracks="+library.tracks.size+"; playlists="+library.playlists.size+"\nOutput="+player.state.value.outputDescription+"\nNo credentials, local paths or song metadata included.")
                    "Diagnostics saved"
                }}}
                Action("PROJECT ON GITHUB"){java.awt.Desktop.getDesktop().browse(java.net.URI("https://github.com/Noloquideus/nothing-player"))}
                Text(t("Phone Glyph hardware, Android AudioFX and Android permission settings are not available on Windows."),color=Muted)
            }
        }
    }
}
