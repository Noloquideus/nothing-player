package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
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
    val qaMode=args.contains("--ui-smoke")
    val qaRoot=if(qaMode)java.nio.file.Files.createTempDirectory("nothing-ui-smoke").toFile()else null
    application {
        val store=remember{if(qaRoot!=null)LibraryStore(qaRoot).also{seedUiSmoke(it)}else LibraryStore()}
        val playback=remember{DesktopPlayback(store)}
        val remote=remember{RemoteMusicClient(DesktopAccountStore(store.root))}
        val config=rememberWindowState(width=1360.dp,height=880.dp)
        val prefs by store.state.collectAsState()
        var visible by remember{mutableStateOf(true)}
        fun quit(){playback.close();store.close();exitApplication()}
        LaunchedEffect(Unit){
            playback.resumePrevious()
        }
        // Scheduled backup stays entirely local and uses a user-selected destination.
        LaunchedEffect(prefs.prefs.autoBackupEnabled,prefs.prefs.autoBackupFolder){
            val p=prefs.prefs;val folder=p.autoBackupFolder?.let(::File)
            if(p.autoBackupEnabled&&folder?.isDirectory==true){
                val today=java.time.LocalDate.now().toString()
                if(p.lastAutoBackupDay!=today)withContext(Dispatchers.IO){
                    runCatching{AndroidBackup.export(store,folder)}.onSuccess{store.prefs{it.copy(lastAutoBackupDay=today)}}
                }
            }
        }
        if(prefs.prefs.trayOnClose&&java.awt.SystemTray.isSupported()){
            val icon=remember{val image=java.awt.image.BufferedImage(48,48,java.awt.image.BufferedImage.TYPE_INT_ARGB);val g=image.createGraphics();g.color=java.awt.Color(15,15,15);g.fillRoundRect(0,0,48,48,10,10);g.color=java.awt.Color(255,24,34);g.fillOval(15,15,18,18);g.dispose();BitmapPainter(image.toComposeImageBitmap())}
            Tray(icon=icon,tooltip="Nothing Player",onAction={visible=true},menu={
                Item("Show player",onClick={visible=true})
                Item("Play / pause",onClick={playback.toggle()})
                Item("Previous",onClick={playback.previous()})
                Item("Next",onClick={playback.next()})
                Separator()
                Item("Quit",onClick={quit()})
            })
        }
        Window(onCloseRequest={if(prefs.prefs.trayOnClose&&java.awt.SystemTray.isSupported())visible=false else quit()},visible=visible,state=config,title="Nothing Player / Desktop",onKeyEvent={
            if(it.type!=KeyEventType.KeyDown||!it.isCtrlPressed)false else when(it.key){
                Key.Spacebar->{playback.toggle();true}
                Key.DirectionLeft->{playback.previous();true}
                Key.DirectionRight->{playback.next();true}
                else->false
            }
        }){
            DesktopApp(store,playback,remote,if(qaMode)({quit()})else null)
        }
    }
}

@Composable
fun DesktopApp(store:LibraryStore,playback:DesktopPlayback,remote:RemoteMusicClient,qaDone:(()->Unit)?=null) {
    val library by store.state.collectAsState()
    val playing by playback.state.collectAsState()
    val scope=rememberCoroutineScope()
    var page by remember{mutableStateOf("Library")}
    LaunchedEffect(qaDone!=null){
        if(qaDone!=null){for(name in desktopPages){page=name;delay(800);println("UI mounted: "+name)};qaDone()}
    }
    var onlineQuery by remember{mutableStateOf("")}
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
    CompositionLocalProvider(LocalAccent provides accent,LocalBg provides Color(library.prefs.background),LocalPanel provides Color(library.prefs.panel),LocalDesign provides library.prefs.design,LocalDesktopLanguage provides library.prefs.language){
        MaterialTheme(colorScheme=darkColorScheme(primary=accent,onPrimary=readable(accent),background=LocalBg.current,surface=LocalPanel.current,onSurface=Color(library.prefs.design.text),onBackground=Color(library.prefs.design.text),secondary=Color(library.prefs.design.muted),outline=Color(library.prefs.design.border))){
            CompositionLocalProvider(LocalContentColor provides Color(library.prefs.design.text),LocalMotionSettings provides library.prefs.motionSettings.copy(systemAllowsMotion=library.prefs.motion),LocalUpdateMotionSettings provides {settings->store.prefs{it.copy(motionSettings=settings)}}){
            Column(Modifier.fillMaxSize().background(LocalBg.current)){
                Row(Modifier.weight(1f).fillMaxWidth()){
                    Column(Modifier.width(220.dp).fillMaxHeight().background(Color(library.prefs.design.navColor)).padding(18.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
                        Text("NOTHING",fontFamily=FontFamily.Monospace,fontWeight=FontWeight.Bold,fontSize=25.sp,letterSpacing=3.sp)
                        Text("PLAYER / DESKTOP",fontFamily=FontFamily.Monospace,color=Muted,fontSize=11.sp,letterSpacing=1.5.sp)
                        Spacer(Modifier.height(18.dp))
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(3.dp)){
                        desktopPages.filter{library.prefs.design.tiles[it]?.visible!=false||it in setOf("Library","Settings","Theme Studio")}.sortedBy{library.prefs.design.tiles[it]?.order?:desktopPages.indexOf(it)}.forEach{item->
                            val tile=library.prefs.design.tiles[item]?:DesktopTileDesign()
                            val selected=page==item
                            val localMotion=LocalMotionSettings.current
                            val indicator by animateDpAsState(if(selected)4.dp else 2.dp,localMotion.tween(MotionEffect.NAV_INDICATOR))
                            val navText by animateColorAsState(if(selected)Color(library.prefs.design.text)else Color(library.prefs.design.muted),localMotion.tween(MotionEffect.NAV_ICON))
                            Row(Modifier.fillMaxWidth().background(Color(tile.color?:if(selected)library.prefs.panel else library.prefs.design.navColor).copy(alpha=tile.alpha.coerceIn(.15f,1f)),androidx.compose.foundation.shape.RoundedCornerShape(tile.radius.coerceIn(0f,48f).dp)).clickable{page=item}.padding(horizontal=10.dp,vertical=11.dp),verticalAlignment=Alignment.CenterVertically){
                                Box(Modifier.width(indicator).height(18.dp).background(if(selected)Color(tile.accent?:library.prefs.accent) else Color(library.prefs.design.border)))
                                Spacer(Modifier.width(10.dp));Text(t(tile.title.ifBlank{item}),fontWeight=if(selected)FontWeight.Bold else FontWeight.Medium,color=navText,fontSize=(14*library.prefs.design.bodyScale).sp)
                            }
                        }
                        }
                        Action("ADD MUSIC",enabled=!busy){page="Add music"}
                        Text(library.tracks.size.toString()+" TRACKS",fontFamily=FontFamily.Monospace,color=Muted,fontSize=12.sp)
                    }
                    Column(Modifier.weight(1f).fillMaxHeight().padding(24.dp)){
                        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp),color=accent)
                        val motion=LocalMotionSettings.current
                        AnimatedContent(page,transitionSpec={val effect=when(targetState){"Now playing"->MotionEffect.PLAYER_EXPAND;"Settings","Theme Studio","Motion Lab"->MotionEffect.SETTINGS_PAGE;else->if(initialState in listOf("Library","Online","Studio")&&targetState in listOf("Library","Online","Studio"))MotionEffect.NAV_TABS else MotionEffect.PAGE};fadeIn(motion.tween(effect)) togetherWith fadeOut(motion.tween(effect))},modifier=Modifier.fillMaxSize(),label="navigation"){visiblePage->
                        CompositionLocalProvider(LocalPage provides visiblePage){
                        when(visiblePage){
                            "Add music"->AddMusicPage(library,store,remote,playback,::task,{chooseFiles(true,false){importFiles(it)}},{chooseFiles(false,true){importFiles(it)}})
                            "Library"->LibraryPage(library,store,playback,{chooseFiles(true,false){importFiles(it)}},{chooseFiles(false,true){importFiles(it)}},::task)
                            "Now playing"->NowPlayingPage(playing,library,store,playback,::task)
                            "Queue"->QueuePage(playing,library,playback)
                            "Queue builder"->QueueBuilderPage(library,playing,playback,store)
                            "Smart search"->SmartSearchPage(library,playback,store)
                            "Music network"->NetworkPage(library,playback,store)
                            "Studio"->StudioPage(library,playing,store,playback,::task)
                            "Audio Lab"->AudioLabPage(playing)
                            "DSP Performance"->DspPerformancePage(playing)
                            "Mixer"->MixerPage(library,playing,store)
                            "Pure Audio"->PureAudioPage(playback,playing,library)
                            "Glyph Studio"->GlyphPage(library.prefs,playing,store)
                            "Motion Lab"->MotionLabPage(store,library.prefs)
                            "Online"->OnlinePage(library,store,remote,playback,::task,onlineQuery)
                            "Recognize"->RecognitionPage(library,store,::task){onlineQuery=it;page="Online"}
                            "Lyrics Studio"->LyricsStudioPage(library,playing,store,playback,::task)
                            "Library Doctor"->DoctorPage(library,store,::task)
                            "Listening Wrapped"->WrappedPage(library)
                            "Audio DNA"->AudioDnaPage(library,store,::task)
                            "Acoustic Lab"->AcousticLabPage(library,store,::task)
                            "Theme Studio"->ThemeStudioPage(library.prefs,store)
                            "Settings"->SettingsPage(library,store,playback,::task)
                        }
                        }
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

private fun seedUiSmoke(store:LibraryStore){
    val f=File(store.root,"fixture.wav")
    val format=javax.sound.sampled.AudioFormat(48000f,16,2,true,false)
    javax.sound.sampled.AudioInputStream(ByteArray(48000*2*2*3).inputStream(),format,48000L*3).use{javax.sound.sampled.AudioSystem.write(it,javax.sound.sampled.AudioFileFormat.Type.WAVE,f)}
    val track=TrackImport.probe(f,store).copy(title="UI fixture",artist="Test artist",album="Test album",lrc="[00:01.00]Test line",lyrics="Test line")
    store.add(listOf(track));store.update{it.copy(playlists=listOf(DesktopPlaylist(name="Fixture playlist",tracks=listOf(track.id))))}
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
