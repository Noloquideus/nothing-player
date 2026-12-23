package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.data.LibraryDoctorPolicy
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsCodec
import dev.noloquideus.nothingplayer.lyrics.LrcParser
import java.io.File
import java.time.LocalDate

@Composable fun LibraryPage(library:DesktopLibrary,store:LibraryStore,player:DesktopPlayback,onAdd:()->Unit,onFolder:()->Unit,work:Work){
    var query by remember{mutableStateOf("")}
    var sort by remember{mutableStateOf("Title")}
    var mode by remember{mutableStateOf("Tracks")}
    var filter by remember{mutableStateOf("")}
    var edit by remember{mutableStateOf<DesktopTrack?>(null)}
    var newPlaylist by remember{mutableStateOf(false)}
    var playlistName by remember{mutableStateOf("")}
    var editPlaylist by remember{mutableStateOf<String?>(null)}
    var artistCover by remember{mutableStateOf<String?>(null)}
    Header("LIBRARY",library.tracks.size.toString()+" tracks / "+library.playlists.size+" playlists")
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
        OutlinedTextField(query,{query=it},label={Text(t("Search title, artist, album"))},singleLine=true,modifier=Modifier.weight(1f).heightIn(min=48.dp))
        Choice("Sort",sort,listOf("Title","Artist","Album","Recently added","Most played")){sort=it}
        Action("FILES",filled=true,onClick=onAdd)
        Action("FOLDER",onClick=onFolder)
        Action("M3U"){chooseFiles(extensions=arrayOf("m3u","m3u8")){files->work("Importing playlist..."){
            val f=files.first();val tracks=TrackImport.playlist(f).mapNotNull{runCatching{TrackImport.probe(it,store)}.getOrNull()}
            store.add(tracks)
            val actual=tracks.mapNotNull{t->store.state.value.tracks.firstOrNull{it.address.equals(t.address,true)}?.id}
            store.update{it.copy(playlists=it.playlists+DesktopPlaylist(name=f.nameWithoutExtension,tracks=actual))}
            "Playlist imported: "+actual.size
        }}}
    }
    Row(Modifier.padding(vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        listOf("Tracks","Albums","Artists","Playlists").forEach{m->Action(m,filled=mode==m){mode=m;filter=""}}
        if(mode=="Playlists")Action("+ Playlist"){newPlaylist=true}
        if(filter.isNotBlank())Action("Clear "+(library.playlists.firstOrNull{it.id==filter}?.name?:filter)){filter=""}
    }
    val raw=library.tracks.filter{query.isBlank()||listOf(it.title,it.artist,it.album,it.genre).any{v->v.contains(query,true)}}
    if(mode!="Tracks"&&filter.isBlank()){
        val groups=when(mode){
            "Albums"->raw.groupBy{it.album.ifBlank{"Unknown album"}}
            "Artists"->raw.groupBy{it.artist.ifBlank{"Unknown artist"}}
            else->library.playlists.associate{p->p.id to p.tracks.mapNotNull{id->library.tracks.firstOrNull{it.id==id}}}
        }
        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){
            items(groups.entries.toList(),key={it.key}){entry->Row(Modifier.fillMaxWidth().background(LocalPanel.current).clickable{filter=entry.key}.padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                val playlist=if(mode=="Playlists")library.playlists.firstOrNull{it.id==entry.key}else null
                val art=if(mode=="Artists")library.artistCovers[entry.key] else playlist?.cover
                Cover(entry.value.firstOrNull()?.let{if(art!=null)it.copy(cover=art)else it}?:art?.let{DesktopTrack("art","","",cover=it)},Modifier.size(54.dp));Spacer(Modifier.width(14.dp));Column(Modifier.weight(1f)){Text(playlist?.name?:entry.key,fontWeight=FontWeight.Bold);Text(entry.value.size.toString()+" tracks",color=Muted,fontSize=12.sp)}
                Action("PLAY",enabled=entry.value.isNotEmpty()){player.play(entry.value.first(),entry.value,overrides=playlist?.overrides.orEmpty())}
                if(playlist!=null)Action("EDIT PLAYLIST"){editPlaylist=playlist.id}
                if(mode=="Artists")Action("ARTIST COVER"){artistCover=entry.key}
            }}
        }
    }else{
        val selected=when(mode){
            "Albums"->raw.filter{it.album.ifBlank{"Unknown album"}==filter}
            "Artists"->raw.filter{it.artist.ifBlank{"Unknown artist"}==filter}
            "Playlists"->library.playlists.firstOrNull{it.id==filter}?.tracks?.mapNotNull{id->raw.firstOrNull{it.id==id}}.orEmpty()
            else->raw
        }
        val ordered=if(mode=="Playlists")selected else when(sort){
            "Artist"->selected.sortedBy{it.artist.lowercase()}
            "Album"->selected.sortedBy{it.album.lowercase()}
            "Recently added"->selected.sortedByDescending{it.addedAt}
            "Most played"->selected.sortedByDescending{it.totalPlayedMs}
            else->selected.sortedBy{it.title.lowercase()}
        }
        if(ordered.isEmpty()) Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){Text(t("NO TRACKS"),fontFamily=FontFamily.Monospace,fontSize=21.sp,color=Muted);Text(t("Import a folder or select music files."),color=Muted);Spacer(Modifier.height(12.dp));Action("IMPORT FILES",filled=true,onClick=onAdd)}}
        else {
            Row(Modifier.padding(bottom=7.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)){Action("PLAY ALL",filled=true){player.play(ordered.first(),ordered,overrides=library.playlists.firstOrNull{it.id==filter}?.overrides.orEmpty())};Text(ordered.size.toString()+" visible",color=Muted,modifier=Modifier.align(Alignment.CenterVertically))}
            LazyColumn(verticalArrangement=Arrangement.spacedBy(3.dp)){
                items(ordered,key={it.id}){track->TrackRow(track,{player.play(track,ordered,overrides=library.playlists.firstOrNull{it.id==filter}?.overrides.orEmpty())},{player.enqueue(track.id,true)},{edit=track},Modifier.animateItem(fadeInSpec=LocalMotionSettings.current.tween(MotionEffect.LIST_INSERT),fadeOutSpec=LocalMotionSettings.current.tween(MotionEffect.LIST_REMOVE),placementSpec=LocalMotionSettings.current.tween(MotionEffect.LIST_MOVE)))}
            }
        }
    }
    if(newPlaylist)AlertDialog(onDismissRequest={newPlaylist=false},title={Text(t("New playlist"))},text={OutlinedTextField(playlistName,{playlistName=it},label={Text(t("Name"))})},confirmButton={TextButton(onClick={if(playlistName.isNotBlank()){store.update{it.copy(playlists=it.playlists+DesktopPlaylist(name=playlistName.trim()))};newPlaylist=false;playlistName=""}}){Text(t("Create"))}},dismissButton={TextButton(onClick={newPlaylist=false}){Text(t("Cancel"))}})
    edit?.let{TrackEditor(it,library,store,player,work){edit=null}}
    editPlaylist?.let{id->library.playlists.firstOrNull{it.id==id}?.let{PlaylistEditor(it,library,store,work){editPlaylist=null}}}
    artistCover?.let{artist->ArtworkCropDialog(store,library.artistCovers[artist],work,{path->store.update{it.copy(artistCovers=if(path==null)it.artistCovers-artist else it.artistCovers+(artist to path))};artistCover=null},{artistCover=null})}

}

@Composable fun TrackRow(track:DesktopTrack,onPlay:()->Unit,onNext:()->Unit,onEdit:()->Unit,modifier:Modifier=Modifier){
    Row(modifier.fillMaxWidth().background(LocalPanel.current).clickable(onClick=onPlay).padding(horizontal=10.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
        Cover(track,Modifier.size(48.dp))
        Column(Modifier.weight(1f)){Text(track.title,fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis);Text(listOf(track.artist,track.album).filter(String::isNotBlank).joinToString(" / "),color=Muted,fontSize=12.sp,maxLines=1)}
        Text(time(track.durationMs),fontFamily=FontFamily.Monospace,color=Muted,fontSize=12.sp)
        Action("NEXT",onClick=onNext);Action("EDIT",onClick=onEdit)
    }
}
@Composable fun TrackEditor(track:DesktopTrack,library:DesktopLibrary,store:LibraryStore,player:DesktopPlayback,work:Work,close:()->Unit){
    var title by remember(track.id){mutableStateOf(track.title)}
    var artist by remember(track.id){mutableStateOf(track.artist)}
    var album by remember(track.id){mutableStateOf(track.album)}
    var lyrics by remember(track.id){mutableStateOf(track.lyrics)}
    var lrc by remember(track.id){mutableStateOf(track.lrc)}
    var cover by remember(track.id){mutableStateOf(track.cover)}
    var crop by remember{mutableStateOf(false)}
    var remove by remember{mutableStateOf(false)}
    var perEq by remember{mutableStateOf(track.eq!=null)}
    var crossfade by remember{mutableStateOf(track.crossfadeOverride?:-1L)}
    var progressOverride by remember{mutableStateOf(track.progressOverride?:"Global")}
    var glyph by remember{mutableStateOf(track.glyphMode?:"Global")}
    var glyphIntensity by remember{mutableStateOf(track.glyphIntensity?:.75f)}
    AlertDialog(onDismissRequest=close,title={Text(t("Edit track"))},text={
        Column(Modifier.heightIn(max=530.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Cover(track.copy(cover=cover),Modifier.size(90.dp))
                Column{Action("Choose / crop cover"){crop=true}
                    Action("Remove cover"){cover=null}}
            }
            OutlinedTextField(title,{title=it},label={Text(t("Title"))},modifier=Modifier.fillMaxWidth())
            OutlinedTextField(artist,{artist=it},label={Text(t("Artist"))},modifier=Modifier.fillMaxWidth())
            OutlinedTextField(album,{album=it},label={Text(t("Album"))},modifier=Modifier.fillMaxWidth())
            OutlinedTextField(lyrics,{lyrics=it},label={Text(t("Lyrics"))},modifier=Modifier.fillMaxWidth().height(100.dp))
            OutlinedTextField(lrc,{lrc=it},label={Text(t("Synced LRC"))},modifier=Modifier.fillMaxWidth().height(100.dp))
            Label("AUDIO VARIANTS")
            Text(if(File(track.address).isFile)File(track.address).name else "No attached audio",color=Muted)
            Action("ATTACH AUDIO FILE"){chooseFiles{files->work("Validating audio variant..."){val latest=store.state.value.tracks.firstOrNull{it.id==track.id}?:track;val updated=AudioVariants.add(latest,files.first(),store);store.edit(updated);player.refreshTrack(updated);"Audio variant attached"}};close()}
            track.variants.forEach{variant->
                Row(verticalAlignment=Alignment.CenterVertically){Text(variant.label,Modifier.weight(1f),fontSize=12.sp);Action(if(variant.id==track.activeVariantId)"ACTIVE" else "SELECT",enabled=variant.id!=track.activeVariantId){work("Switching audio variant..."){val updated=AudioVariants.activate(track,variant.id);store.edit(updated);player.refreshTrack(updated);"Variant selected"};close()}}
            }
            Toggle("Use current EQ for this track",perEq){perEq=it}
            Toggle("Override crossfade",crossfade>=0){crossfade=if(it)library.prefs.crossfadeMs else -1L}
            if(crossfade>=0)ValueSlider("Crossfade seconds",crossfade/1000f,0f..12f){crossfade=(it*1000).toLong()}
            Choice("Progress",progressOverride,listOf("Global")+dev.noloquideus.nothingplayer.progress.ProgressBarStyle.entries.map{it.name}){progressOverride=it}
            Choice("Glyph pattern",glyph,listOf("Global")+dev.noloquideus.nothingplayer.glyph.GlyphMode.entries.map{it.name}){glyph=it}
            if(glyph!="Global")ValueSlider("Glyph intensity",glyphIntensity,0f..1f){glyphIntensity=it}
            if(library.playlists.isNotEmpty())Choice("Add to","Select",listOf("Select")+library.playlists.map{it.name}){name->
                if(name!="Select")store.update{lib->lib.copy(playlists=lib.playlists.map{if(it.name==name)it.copy(tracks=(it.tracks+track.id).distinct())else it})}
            }
            Action("Find lyrics"){work("Searching LRCLIB..."){val t=MetadataServices.lyrics(track.copy(title=title,artist=artist,album=album));store.edit(t);"Lyrics saved"};close()}
            Action("Find cover"){work("Searching artwork..."){store.edit(MetadataServices.artwork(track.copy(title=title,artist=artist,album=album),store));"Cover saved"};close()}
            Action("Remove from library"){remove=true}
        }},confirmButton={TextButton(onClick={if(title.isNotBlank()){store.edit(track.copy(title=title,artist=artist,album=album,lyrics=lyrics,lrc=lrc,cover=cover,eq=if(perEq)library.prefs.eq else null,crossfadeOverride=crossfade.takeIf{it>=0},progressOverride=progressOverride.takeUnless{it=="Global"},glyphMode=glyph.takeUnless{it=="Global"},glyphIntensity=glyphIntensity.takeUnless{glyph=="Global"}));close()}}){Text(t("Save"))}},dismissButton={TextButton(onClick=close){Text(t("Cancel"))}})
    if(crop)ArtworkCropDialog(store,cover,work,{cover=it;crop=false},{crop=false})
    if(remove)AlertDialog(onDismissRequest={remove=false},title={Text(t("Remove track?"))},text={Text(t("The original audio file stays untouched."))},confirmButton={TextButton(onClick={store.remove(track.id);player.removeFromQueue(track.id);remove=false;close()}){Text(t("Remove"))}},dismissButton={TextButton(onClick={remove=false}){Text(t("Cancel"))}})
}

@Composable fun NowPlayingPage(state:DesktopPlaybackState,library:DesktopLibrary,store:LibraryStore,player:DesktopPlayback,work:Work){
    val track=state.track
    Header("NOW PLAYING",if(state.playing)state.outputDescription else "Paused or idle")
    if(track==null){Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text(t("Choose music in Library"),color=Muted)};return}
    val actual=library.tracks.firstOrNull{it.id==track.id}?:track
    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(22.dp)){
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Box(Modifier.fillMaxWidth().aspectRatio(1f)){
                Cover(actual,Modifier.fillMaxSize())
                LiveCoverOverlay(state,library.prefs,Modifier.fillMaxSize())
            }
            Text(actual.title,fontSize=24.sp,fontWeight=FontWeight.Bold,maxLines=2)
            Text(actual.artist+" / "+actual.album,color=Muted,fontSize=13.sp)
            AudioCanvas(state,library.prefs,Modifier.fillMaxWidth().height(130.dp),player::seek)
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                Action("A "+(state.loop.startMs?.let(::time)?:"-")){player.setLoopStart()}
                Action("B "+(state.loop.endMs?.let(::time)?:"-")){player.setLoopEnd()}
                Action("CLEAR LOOP"){player.clearLoop()}
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight().background(LocalPanel.current).padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Label("LYRICS")
            val lines=remember(actual.lrc){LrcParser.parse(actual.lrc)}
            val active=LrcParser.lineAt(lines,state.positionMs)
            if(lines.isNotEmpty()){
                val listState=rememberLazyListState()
                val motion=LocalMotionSettings.current
                LaunchedEffect(active){if(active>=0){if(motion.enabled(MotionEffect.LYRICS_SCROLL))listState.animateScrollToItem((active-2).coerceAtLeast(0))else listState.scrollToItem((active-2).coerceAtLeast(0))}}
                LazyColumn(Modifier.weight(1f),state=listState,verticalArrangement=Arrangement.spacedBy(14.dp)){
                    itemsIndexed(lines){i,line->val tint by animateColorAsState(if(i==active)LocalAccent.current else Muted,motion.tween(MotionEffect.LYRICS_HIGHLIGHT));Text(line.text,color=tint,fontSize=if(i==active)23.sp else 17.sp,fontWeight=if(i==active)FontWeight.Bold else FontWeight.Normal,modifier=Modifier.clickable{player.seek(line.timeMs)})}
                }
            }else{
                Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())){Text(actual.lyrics.ifBlank{"No lyrics yet."},color=Muted,fontSize=17.sp,lineHeight=27.sp)}
                Action("FIND SYNCED LYRICS"){work("Searching lyrics..."){store.edit(MetadataServices.lyrics(actual));"Lyrics saved"}}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Action("MEASURE AUDIO",enabled=!actual.remote){work("Analyzing full track..."){val measured=MetadataServices.measure(actual);store.edit(measured);"Measured "+measured.lufs+" LUFS, peak "+measured.truePeak+" dBTP"}}
                Action("ARTWORK"){work("Finding cover..."){store.edit(MetadataServices.artwork(actual,store));"Artwork saved"}}
            }
            Text("Measured LUFS: "+(actual.lufs?.toString()?:"not measured")+" / True peak: "+(actual.truePeak?.toString()?:"-"),color=Muted,fontSize=12.sp)
        }
    }
}

@Composable fun QueuePage(state:DesktopPlaybackState,library:DesktopLibrary,player:DesktopPlayback){
    Header("QUEUE",state.queue.size.toString()+" tracks")
    LazyColumn(verticalArrangement=Arrangement.spacedBy(5.dp)){
        items(state.queue,key={it}){id->val t=library.tracks.firstOrNull{it.id==id}?:state.track?.takeIf{it.id==id}
            if(t!=null)Row(Modifier.fillMaxWidth().background(LocalPanel.current).padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                Cover(t,Modifier.size(40.dp));Text(t.title,Modifier.weight(1f),color=if(id==state.track?.id)LocalAccent.current else Color.White)
                Action("PLAY"){player.play(t,state.queue.mapNotNull{x->library.tracks.firstOrNull{it.id==x}})}
                Action("UP"){player.moveQueue(id,-1)};Action("DOWN"){player.moveQueue(id,1)};Action("NEXT"){player.enqueue(id,true)};Action("REMOVE",enabled=id!=state.track?.id){player.removeFromQueue(id)}
            }
        }
    }
}

@Composable fun DoctorPage(library:DesktopLibrary,store:LibraryStore,work:Work){
    var scans by remember{mutableStateOf<List<LibraryDoctorPolicy.Probe>>(emptyList())}
    var selected by remember{mutableStateOf<Set<String>>(emptySet())}
    var confirm by remember{mutableStateOf(false)}
    Header("LIBRARY DOCTOR","Conservative checks: source files are never deleted.")
    Action("SCAN LIBRARY",filled=true){work("Hashing and validating files..."){scans=TrackImport.doctor(library.tracks);"Library scan complete"}}
    val duplicates=LibraryDoctorPolicy.exactDuplicates(scans)
    val missing=scans.filter{it.status!=LibraryDoctorPolicy.AudioStatus.READABLE}
    val empty=library.tracks.filter{it.cover==null||it.lyrics.isBlank()&&it.lrc.isBlank()}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        CardPanel(Modifier.fillMaxWidth()){
            Label("EXACT DUPLICATES / "+duplicates.sumOf{it.extras.size})
            duplicates.forEach{group->Text("Keep: "+group.keep.title,color=Muted);group.extras.forEach{t->Row(verticalAlignment=Alignment.CenterVertically){Checkbox(t.uri in selected,{b->selected=if(b)selected+t.uri else selected-t.uri});Text(t.title)}}}
            Action("REMOVE SELECTED RECORDS",enabled=selected.isNotEmpty()){confirm=true}
        }
        CardPanel(Modifier.fillMaxWidth()){Label("MISSING OR UNREADABLE / "+missing.size);missing.take(100).forEach{Text(it.track.title,color=Muted)}}
        CardPanel(Modifier.fillMaxWidth()){
            Label("MISSING ART / LYRICS / "+empty.size)
            Action("FILL MISSING ASSETS",enabled=empty.isNotEmpty()){work("Looking up missing assets..."){
                var fixed=0;empty.take(100).forEach{t->var current=t
                    if(current.cover==null)current=runCatching{MetadataServices.artwork(current,store)}.getOrDefault(current)
                    if(current.lyrics.isBlank()&&current.lrc.isBlank())current=runCatching{MetadataServices.lyrics(current)}.getOrDefault(current)
                    if(current!=t){store.edit(current);fixed++}}
                "Updated "+fixed+" tracks"
            }}
            empty.take(50).forEach{Text(it.title+" / "+if(it.cover==null)"cover missing" else "lyrics missing",color=Muted)}
        }
        CardPanel(Modifier.fillMaxWidth()){
            Label("TAG REPAIR")
            val unknown=library.tracks.filter{LibraryDoctorPolicy.unknownTitle(it.title)||LibraryDoctorPolicy.unknownArtist(it.artist)}
            Text(unknown.size.toString()+" missing or invalid tags")
            Action("REPAIR FROM LOCAL TAGS",enabled=unknown.isNotEmpty()){work("Reading embedded metadata..."){
                var fixed=0;unknown.filterNot{it.remote}.forEach{old->runCatching{TrackImport.probe(File(old.address),store)}.getOrNull()?.let{new->
                    val candidate=LibraryDoctorPolicy.tagFix(LibraryDoctorPolicy.Probe(old.core(),LibraryDoctorPolicy.AudioStatus.READABLE,embeddedTitle=new.title,embeddedArtist=new.artist))
                    if(candidate!=null){store.edit(old.copy(title=candidate.title,artist=candidate.artist));fixed++}}}
                "Repaired "+fixed+" track labels"
            }}
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(t("Remove duplicate records?"))},text={Text(t("Only library entries will be removed. Audio files will stay."))},confirmButton={TextButton(onClick={selected.forEach(store::remove);selected=emptySet();scans=emptyList();confirm=false}){Text(t("Remove"))}},dismissButton={TextButton(onClick={confirm=false}){Text(t("Cancel"))}})
}

@Composable fun WrappedPage(library:DesktopLibrary){
    var range by remember{mutableStateOf("All")}
    val today=LocalDate.now()
    val from=when(range){"Week"->today.minusDays(6);"Month"->today.withDayOfMonth(1);"Year"->today.withDayOfYear(1);else->LocalDate.MIN}
    val history=library.history.filter{runCatching{LocalDate.parse(it.date)>=from}.getOrDefault(false)}
    val stats=history.groupBy{it.id}.mapValues{(_,rows)->rows.sumOf{it.milliseconds}}
    val ranked=library.tracks.filter{(stats[it.id]?:0)>0}.sortedByDescending{stats[it.id]}
    Header("LISTENING WRAPPED","Your listening stays on this PC.")
    Choice("Period",range,listOf("Week","Month","Year","All")){range=it}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
            CardPanel(Modifier.weight(1f)){Label("LISTENED");Text("%.1f h".format(history.sumOf{it.milliseconds}/3600000.0),fontSize=30.sp)}
            CardPanel(Modifier.weight(1f)){Label("PLAYS");Text(history.sumOf{it.starts}.toString(),fontSize=30.sp)}
            CardPanel(Modifier.weight(1f)){Label("ACTIVE DAYS");Text(history.map{it.date}.distinct().size.toString(),fontSize=30.sp)}
        }
        val days=history.groupBy{it.date}.toSortedMap().values.map{r->r.sumOf{it.milliseconds}}
        val max=days.maxOrNull()?.coerceAtLeast(1L)?:1L
        CardPanel(Modifier.fillMaxWidth()){Label("LISTENING HISTORY");Canvas(Modifier.fillMaxWidth().height(110.dp)){days.forEachIndexed{i,ms->val x=(i+.5f)*size.width/days.size;drawLine(Color(0xffff101b),Offset(x,size.height),Offset(x,size.height-size.height*(ms.toFloat()/max)),strokeWidth=(size.width/days.size*.55f).coerceAtLeast(2f))}}}
        CardPanel(Modifier.fillMaxWidth()){Label("TOP TRACKS");ranked.take(12).forEachIndexed{i,t->Text((i+1).toString()+". "+t.title+" / "+time(stats[t.id]?:0),color=Muted)}}
        CardPanel(Modifier.fillMaxWidth()){Label("TOP ARTISTS");ranked.groupBy{it.artist.ifBlank{"Unknown artist"}}.mapValues{(_,t)->t.sumOf{stats[it.id]?:0}}.entries.sortedByDescending{it.value}.take(10).forEach{Text(it.key+" / "+time(it.value))}}
        CardPanel(Modifier.fillMaxWidth()){Label("GENRES");ranked.filter{it.genre.isNotBlank()}.groupBy{it.genre}.mapValues{(_,t)->t.sumOf{stats[it.id]?:0}}.entries.sortedByDescending{it.value}.take(10).forEach{Text(it.key+" / "+time(it.value))}}
    }
}
