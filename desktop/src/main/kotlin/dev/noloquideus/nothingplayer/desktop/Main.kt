package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.*
import dev.noloquideus.nothingplayer.remote.RemoteMusicClient
import kotlinx.coroutines.*
import java.io.File
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import javax.swing.filechooser.FileNameExtensionFilter

val Background=Color(0xff080808)
val Panel=Color(0xff181818)
val Border=Color(0xff323232)
val Muted=Color(0xffa3a3a3)
val LocalAccent=compositionLocalOf{Color(0xffff101b)}
val LocalBg=compositionLocalOf{Background}
val LocalPanel=compositionLocalOf{Panel}

fun main(args:Array<String>) {
    DesktopRuntime.initialize()
    if(args.contains("--self-test")) { DesktopSmoke.run(!args.contains("--no-device"));return }
    application {
        val store=remember{LibraryStore()}
        val playback=remember{DesktopPlayback(store)}
        val remote=remember{RemoteMusicClient(DesktopAccountStore(store.root))}
        val config=rememberWindowState(width=1360.dp,height=880.dp)
        Window(onCloseRequest={playback.close();store.close();exitApplication()},state=config,title="Nothing Player / Desktop",onKeyEvent={
            if(it.type==KeyEventType.KeyDown&&it.isCtrlPressed&&it.key==Key.Spacebar){playback.toggle();true}else false
        }){
            DesktopApp(store,playback,remote)
        }
    }
}

@Composable
fun DesktopApp(store:LibraryStore,playback:DesktopPlayback,remote:RemoteMusicClient) {
    val library by store.state.collectAsState()
    val playing by playback.state.collectAsState()
    val scope=rememberCoroutineScope()
    var page by remember{mutableStateOf("Library")}
    var notice by remember{mutableStateOf("Local music. Your sound.")}
    var busy by remember{mutableStateOf(false)}
    val accent=Color(library.prefs.accent)
    fun task(label:String, action:suspend ()->String){
        scope.launch{
            busy=true;notice=label
            try{notice=withContext(Dispatchers.IO){action()}}catch(e:Exception){notice=e.message?:"Operation failed"}finally{busy=false}
        }
    }
    fun importFiles(files:List<File>){task("Importing audio..."){
        val candidates=TrackImport.files(files);val old=store.state.value.tracks.map{it.address.lowercase()}.toSet()
        var imported=0;var failed=0;val batch=mutableListOf<DesktopTrack>()
        for(file in candidates){if(file.canonicalPath.lowercase() in old)continue;runCatching{TrackImport.probe(file,store)}.onSuccess{batch+=it;imported++;if(batch.size>=50){store.add(batch.toList());batch.clear()}}.onFailure{failed++}}
        if(batch.isNotEmpty())store.add(batch)
        "Imported "+imported+" tracks; "+failed+" unreadable or unsupported."
    }}
    CompositionLocalProvider(LocalAccent provides accent,LocalBg provides Color(library.prefs.background),LocalPanel provides Color(library.prefs.panel)){
        MaterialTheme(colorScheme=darkColorScheme(primary=accent,onPrimary=Color.White,background=LocalBg.current,surface=LocalPanel.current,onSurface=Color.White,onBackground=Color.White,secondary=Muted,outline=Border)){
            CompositionLocalProvider(LocalContentColor provides Color.White){
            Column(Modifier.fillMaxSize().background(LocalBg.current)){
                Row(Modifier.weight(1f).fillMaxWidth()){
                    Column(Modifier.width(220.dp).fillMaxHeight().background(Color(0xff101010)).padding(18.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
                        Text("NOTHING",fontFamily=FontFamily.Monospace,fontWeight=FontWeight.Bold,fontSize=25.sp,letterSpacing=3.sp)
                        Text("PLAYER / DESKTOP",fontFamily=FontFamily.Monospace,color=Muted,fontSize=11.sp,letterSpacing=1.5.sp)
                        Spacer(Modifier.height(18.dp))
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(3.dp)){
                        listOf("Library","Now playing","Queue","Studio","Online","Recognize","Library Doctor","Audio DNA","Acoustic Lab","Listening Wrapped","Settings").forEach{item->
                            val selected=page==item
                            Row(Modifier.fillMaxWidth().background(if(selected)Panel else Color.Transparent).clickable{page=item}.padding(horizontal=10.dp,vertical=11.dp),verticalAlignment=Alignment.CenterVertically){
                                Box(Modifier.width(3.dp).height(18.dp).background(if(selected)accent else Border))
                                Spacer(Modifier.width(10.dp));Text(item,fontWeight=if(selected)FontWeight.Bold else FontWeight.Medium,color=if(selected)Color.White else Muted,fontSize=14.sp)
                            }
                        }
                        }
                        Action("ADD MUSIC",enabled=!busy){chooseFiles(true,false){importFiles(it)}}
                        Text(library.tracks.size.toString()+" TRACKS",fontFamily=FontFamily.Monospace,color=Muted,fontSize=12.sp)
                    }
                    Column(Modifier.weight(1f).fillMaxHeight().padding(24.dp)){
                        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp),color=accent)
                        when(page){
                            "Library"->LibraryPage(library,store,playback,{chooseFiles(true,false){importFiles(it)}},{chooseFiles(false,true){importFiles(it)}},::task)
                            "Now playing"->NowPlayingPage(playing,library,store,playback,::task)
                            "Queue"->QueuePage(playing,library,playback)
                            "Studio"->StudioPage(library,playing,store,playback,::task)
                            "Online"->OnlinePage(library,store,remote,playback,::task)
                            "Recognize"->RecognitionPage(::task)
                            "Library Doctor"->DoctorPage(library,store,::task)
                            "Listening Wrapped"->WrappedPage(library)
                            "Audio DNA"->AudioDnaPage(library,store,::task)
                            "Acoustic Lab"->AcousticLabPage(library,store,::task)
                            "Settings"->SettingsPage(library,store,playback,::task)
                        }
                    }
                }
                HorizontalDivider(color=Border)
                Text(notice,Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=5.dp),color=Muted,fontSize=11.sp,maxLines=2)
                TransportBar(playing,library.prefs,playback,store,{page="Now playing"})
            }
            }
        }
    }
}

fun chooseFiles(multiple:Boolean=false,directory:Boolean=false,extensions:Array<String> = TrackImport.extensions.toTypedArray(),selected:(List<File>)->Unit){
    SwingUtilities.invokeLater{
        val chooser=JFileChooser()
        chooser.isMultiSelectionEnabled=multiple
        chooser.fileSelectionMode=if(directory)JFileChooser.DIRECTORIES_ONLY else JFileChooser.FILES_ONLY
        if(!directory&&extensions.isNotEmpty())chooser.fileFilter=FileNameExtensionFilter("Supported files",*extensions)
        if(chooser.showOpenDialog(null)==JFileChooser.APPROVE_OPTION)selected(if(multiple)chooser.selectedFiles.toList() else listOf(chooser.selectedFile))
    }
}
fun saveFile(name:String,selected:(File)->Unit){
    SwingUtilities.invokeLater{
        val chooser=JFileChooser();chooser.selectedFile=File(name)
        if(chooser.showSaveDialog(null)==JFileChooser.APPROVE_OPTION){val f=chooser.selectedFile;if(!f.exists()||javax.swing.JOptionPane.showConfirmDialog(null,"Replace existing file?","Confirm overwrite",javax.swing.JOptionPane.YES_NO_OPTION)==javax.swing.JOptionPane.YES_OPTION)selected(f)}
    }
}
typealias Work = (String,suspend ()->String)->Unit
