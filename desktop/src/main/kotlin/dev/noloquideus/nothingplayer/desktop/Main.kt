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
import kotlinx.coroutines.flow.receiveAsFlow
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

internal fun loadAppIcon(): java.awt.image.BufferedImage =
    checkNotNull(object {}.javaClass.getResourceAsStream("/app-icon.png")).use {
        checkNotNull(javax.imageio.ImageIO.read(it))
    }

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
        val appIcon=remember{BitmapPainter(loadAppIcon().toComposeImageBitmap())}
        val prefs by store.state.collectAsState()
        var visible by remember{mutableStateOf(true)}
        val appScope=rememberCoroutineScope()
        val browserNavigation=remember{ kotlinx.coroutines.channels.Channel<String>(1,onBufferOverflow=kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST) }
        var bridge by remember{mutableStateOf<BrowserBridgeServer?>(null)}
        fun quit(){bridge?.close();playback.close();store.close();exitApplication()}
        DisposableEffect(prefs.prefs.browserBridgeEnabled,qaMode){
            val instance=if(prefs.prefs.browserBridgeEnabled&&!qaMode)runCatching{
                val commands=BrowserBridgeCommands(store,playback){page->appScope.launch{config.isMinimized=false;visible=true;browserNavigation.trySend(page)}}
                BrowserBridgeServer(store.root,commands::dispatch)
            }.onFailure{System.err.println("Browser connection not started: "+it.javaClass.simpleName)}.getOrNull()else null
            bridge=instance
            onDispose{instance?.close()}
        }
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
            Tray(icon=appIcon,tooltip="Nothing Player",onAction={visible=true},menu={
                Item("Show player",onClick={visible=true})
                Item("Play / pause",onClick={playback.toggle()})
                Item("Previous",onClick={playback.previous()})
                Item("Next",onClick={playback.next()})
                Separator()
                Item("Quit",onClick={quit()})
            })
        }
        Window(onCloseRequest={if(prefs.prefs.trayOnClose&&java.awt.SystemTray.isSupported())visible=false else quit()},visible=visible,state=config,title="Nothing Player / Desktop",icon=appIcon,onKeyEvent={
            if(it.type!=KeyEventType.KeyDown||!it.isCtrlPressed)false else when(it.key){
                Key.Spacebar->{playback.toggle();true}
                Key.DirectionLeft->{playback.previous();true}
                Key.DirectionRight->{playback.next();true}
                else->false
            }
        }){
            LaunchedEffect(window){ window.minimumSize=java.awt.Dimension(900,620) }
            DesktopApp(store,playback,remote,if(qaMode)({quit()})else null,browserNavigation=browserNavigation.receiveAsFlow())
        }
    }
}

@Composable
fun DesktopApp(store: LibraryStore, playback: DesktopPlayback, remote: RemoteMusicClient, qaDone: (() -> Unit)? = null,
    initialPage: String = "Library", previewPlayback: DesktopPlaybackState? = null, browserNavigation: kotlinx.coroutines.flow.Flow<String>? = null) {
    val library by store.state.collectAsState()
    val scope = rememberCoroutineScope()
    val connect = remember(store,playback) { DesktopConnect(store,playback,scope) }
    DisposableEffect(connect) { onDispose { connect.close() } }
    val browse = remember(store) { DesktopBrowseSession(library.prefs, store::prefs) }
    val pageStates = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    var history by remember { mutableStateOf(DesktopNavigationHistory().open(initialPage)) }
    var onlineQuery by remember { mutableStateOf("") }
    var onlineImportMode by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("Local music. Your sound.") }
    var pendingJobs by remember { mutableIntStateOf(0) }
    val workMutex = remember { kotlinx.coroutines.sync.Mutex() }
    val busy = pendingJobs > 0
    fun navigate(page: String) { if(page=="Online")onlineImportMode=false;history = history.open(page) }

    LaunchedEffect(browserNavigation){ browserNavigation?.collect{navigate(it)} }

    LaunchedEffect(qaDone != null) {
        if (qaDone != null) {
            for (name in desktopPages) {
                navigate(name)
                delay(800)
                println("UI mounted: " + name)
            }
            history = history.previous()
            delay(300)
            check(history.page == desktopPages[desktopPages.lastIndex - 1])
            history = history.next()
            delay(300)
            check(history.page == desktopPages.last())
            qaDone()
        }
    }

    // Work launched from different pages is serialized, so imports and metadata
    // writes cannot race and one operation cannot hide the progress of another.
    fun task(label: String, action: suspend () -> String) {
        scope.launch {
            pendingJobs++
            try {
                workMutex.lock()
                try {
                    notice = label
                    notice = withContext(Dispatchers.IO) { action() }
                } finally {
                    workMutex.unlock()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                notice = error.message ?: "Operation failed"
            } finally {
                pendingJobs--
            }
        }
    }
    fun importFiles(files: List<File>) = task("Importing audio...") {
        val candidates = TrackImport.files(files)
        val old = store.state.value.tracks.map { it.address.lowercase(java.util.Locale.ROOT) }.toMutableSet()
        var imported = 0
        var failed = 0
        val batch = mutableListOf<DesktopTrack>()
        for (file in candidates) {
            if (!old.add(file.canonicalPath.lowercase(java.util.Locale.ROOT))) continue
            runCatching { TrackImport.probe(file, store) }.onSuccess {
                batch += it
                imported++
                if (batch.size >= 50) { store.add(batch.toList()); batch.clear() }
            }.onFailure { failed++ }
        }
        if (batch.isNotEmpty()) store.add(batch)
        "Imported " + imported + " tracks; " + failed + " unreadable or unsupported."
    }

    val accent = Color(library.prefs.accent)
    CompositionLocalProvider(
        LocalAccent provides accent, LocalBg provides Color(library.prefs.background),
        LocalPanel provides Color(library.prefs.panel), LocalDesign provides library.prefs.design,
        LocalDesktopLanguage provides library.prefs.language,
    ) {
        MaterialTheme(colorScheme = darkColorScheme(primary = accent, onPrimary = readable(accent), background = LocalBg.current,
            surface = LocalPanel.current, onSurface = Color(library.prefs.design.text),
            onBackground = Color(library.prefs.design.text), secondary = Color(library.prefs.design.muted),
            outline = Color(library.prefs.design.border))) {
            CompositionLocalProvider(LocalContentColor provides Color(library.prefs.design.text),
                LocalMotionSettings provides library.prefs.motionSettings.copy(systemAllowsMotion = library.prefs.motion),
                LocalUpdateMotionSettings provides { settings -> store.prefs { it.copy(motionSettings = settings) } }) {
                BoxWithConstraints(Modifier.fillMaxSize().background(LocalBg.current).onPreviewKeyEvent { key ->
                    if (key.type != KeyEventType.KeyDown || !key.isAltPressed) false else when (key.key) {
                        Key.DirectionLeft -> { history = history.previous(); true }
                        Key.DirectionRight -> { history = history.next(); true }
                        else -> false
                    }
                }) {
                    val compact = maxWidth < 1120.dp
                    Column(Modifier.fillMaxSize()) {
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            DesktopSidebar(history.page, library, compact, busy, ::navigate)
                            Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = if (compact) 14.dp else 24.dp, vertical = 13.dp)) {
                                DesktopPageTrail(history, busy, notice, { history = history.previous() }, { history = history.next() })
                                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = accent)
                                val motion = LocalMotionSettings.current
                                AnimatedContent(
                                    targetState = history.page,
                                    transitionSpec = {
                                        val effect = when (targetState) {
                                            "Now playing" -> MotionEffect.PLAYER_EXPAND
                                            "Settings", "Theme Studio", "Motion Lab" -> MotionEffect.SETTINGS_PAGE
                                            else -> if (sectionFor(initialState) != sectionFor(targetState)) MotionEffect.NAV_TABS else MotionEffect.PAGE
                                        }
                                        if (!motion.enabled(effect)) EnterTransition.None togetherWith ExitTransition.None
                                        else {
                                            val direction = if (desktopPages.indexOf(targetState) >= desktopPages.indexOf(initialState)) 1 else -1
                                            (fadeIn(motion.tween(effect)) + slideInHorizontally(motion.tween(effect)) { direction * (it / 18).coerceAtMost(36) }) togetherWith
                                                (fadeOut(motion.tween(effect, 150)) + slideOutHorizontally(motion.tween(effect, 150)) { -direction * (it / 24).coerceAtMost(24) })
                                        }
                                    },
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    label = "navigation",
                                ) { page ->
                                    pageStates.SaveableStateProvider(page) {
                                        CompositionLocalProvider(LocalPage provides page) {
                                            Column(Modifier.fillMaxSize()) {
                                                DesktopPageContent(page, library, store, playback, remote, browse, ::task,
                                                    ::importFiles, onlineQuery, previewPlayback, connect, onlineImportMode,
                                                    { navigate("Online");onlineImportMode=true }, ::navigate) { onlineQuery = it; navigate("Online") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = Color(library.prefs.design.border))
                        if (!busy && notice != "Local music. Your sound.") {
                            Text(notice, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                color = Color(library.prefs.design.muted), fontSize = 11.sp, maxLines = 1)
                        }
                        LiveDesktopTransport(library.prefs, playback, store, previewPlayback) { navigate("Now playing") }
                    }
                }
            }
        }
    }
}

private val playbackPages = setOf("Now playing", "Queue", "Queue builder", "Studio", "Audio Lab", "DSP Performance",
    "Mixer", "Pure Audio", "Glyph Studio", "Lyrics Studio")

@Composable
private fun DesktopPageContent(page: String, library: DesktopLibrary, store: LibraryStore, playback: DesktopPlayback,
    remote: RemoteMusicClient, browse: DesktopBrowseSession, work: Work, importFiles: (List<File>) -> Unit,
    onlineQuery: String, previewPlayback: DesktopPlaybackState?, connect: DesktopConnect, onlineImportMode:Boolean,
    openPlaylistImport:()->Unit, navigate:(String)->Unit, searchOnline: (String) -> Unit) {
    // The full audio-analysis stream is observed only by screens that render it.
    // Library rows and navigation do not recompose at the visualization FPS.
    val playing = previewPlayback ?: if (page in playbackPages) playback.state.collectAsState().value else playback.state.value
    when (page) {
        "Add music" -> AddMusicPage(library, store, remote, playback, work, { chooseFiles(true, false) { importFiles(it) } }, { chooseFiles(false, true) { importFiles(it) } })
        "Library", "Queue" -> LibraryPage(library, store, playback, { chooseFiles(true, false) { importFiles(it) } }, { chooseFiles(false, true) { importFiles(it) } }, work, browse, openPlaylistImport,
            openNowPlaying = { navigate("Now playing") }, openQueueBuilder = { navigate("Queue builder") },
            queuePage = page == "Queue", openLibrary = { navigate("Library") }, previewPlayback = previewPlayback)
        "Now playing" -> NowPlayingPage(playing, library, store, playback, work)
        "Queue builder" -> QueueBuilderPage(library, playing, playback, store, { navigate("Queue") })
        "Smart search" -> SmartSearchPage(library, playback, store)
        "Music network" -> NetworkPage(library, playback, store)
        "Connect" -> ConnectPage(connect)
        "Studio" -> StudioPage(library, playing, store, playback, work)
        "Audio Lab" -> AudioLabPage(playing)
        "DSP Performance" -> DspPerformancePage(playing)
        "Mixer" -> MixerPage(library, playing, store)
        "Pure Audio" -> PureAudioPage(playback, playing, library)
        "Glyph Studio" -> GlyphPage(library.prefs, playing, store)
        "Motion Lab" -> MotionLabPage(store, library.prefs)
        "Online" -> OnlinePage(library, store, remote, playback, work, onlineQuery, if(onlineImportMode)"Import playlists" else "Sources")
        "Recognize" -> RecognitionPage(library, store, work, searchOnline)
        "Lyrics Studio" -> LyricsStudioPage(library, playing, store, playback, work)
        "Library Doctor" -> DoctorPage(library, store, work)
        "Listening Wrapped" -> WrappedPage(library)
        "Audio DNA" -> AudioDnaPage(library, store, work)
        "Acoustic Lab" -> AcousticLabPage(library, store, work)
        "Theme Studio" -> ThemeStudioPage(library.prefs, store)
        "Settings" -> SettingsPage(library, store, playback, work)
    }
}

@Composable
private fun LiveDesktopTransport(prefs: DesktopPrefs, player: DesktopPlayback, store: LibraryStore, previewPlayback: DesktopPlaybackState?, open: () -> Unit) {
    val playing = previewPlayback ?: player.state.collectAsState().value
    TransportBar(playing, prefs, player, store, open)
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
