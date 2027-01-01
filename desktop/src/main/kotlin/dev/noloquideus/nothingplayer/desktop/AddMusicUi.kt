package dev.noloquideus.nothingplayer.desktop
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.remote.*
import dev.noloquideus.nothingplayer.download.SoundCloudImportUrl
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

object AudioVariants {
    fun add(track:DesktopTrack,file:File,store:LibraryStore):DesktopTrack {
        val candidate=TrackImport.probe(file,store);val hash=TrackImport.hash(file)
        val current=track.variants.toMutableList()
        if(!track.remote&&File(track.address).isFile&&current.none{it.address==track.address})current+=DesktopAudioVariant(label="Original",address=track.address,durationMs=track.durationMs,hash=TrackImport.hash(File(track.address)))
        require(current.none{it.hash==hash}){"This audio already exists in this track"}
        val variant=DesktopAudioVariant(label=file.name,address=candidate.address,durationMs=candidate.durationMs,hash=hash);current+=variant
        return track.copy(address=candidate.address,durationMs=candidate.durationMs,remote=false,radio=false,variants=current,activeVariantId=variant.id,lufs=null,truePeak=null,measurementHash=null,dna=null,cover=track.cover?:candidate.cover,lyrics=track.lyrics.ifBlank{candidate.lyrics},lrc=track.lrc.ifBlank{candidate.lrc})
    }
    fun activate(track:DesktopTrack,id:String):DesktopTrack {
        val variant=track.variants.first{it.id==id}
        require(File(variant.address).isFile&&TrackImport.hash(File(variant.address))==variant.hash){"Variant audio changed or is missing"}
        return track.copy(address=variant.address,durationMs=variant.durationMs,activeVariantId=id,lufs=null,truePeak=null,measurementHash=null,dna=null)
    }
}
@Composable fun AddMusicPage(library:DesktopLibrary,store:LibraryStore,client:RemoteMusicClient,player:DesktopPlayback,work:Work,onFiles:()->Unit,onFolder:()->Unit){
    var tab by remember{mutableStateOf("Files")}
    var query by remember{mutableStateOf("")}
    var direct by remember{mutableStateOf("")}
    var authorized by remember(direct){mutableStateOf(false)}
    val soundCloud = remember(direct) { SoundCloudImportUrl.parse(direct) }
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    var openFailed by remember(direct) { mutableStateOf(false) }
    var enrich by remember{mutableStateOf(true)}
    var metadata by remember{mutableStateOf<List<MetadataServices.MusicMetadata>>(emptyList())}
    var sources by remember{mutableStateOf(setOf("audius"))}
    var results by remember{mutableStateOf<List<RemoteTrack>>(emptyList())}
    var errors by remember{mutableStateOf(emptyList<String>())}
    val accounts=client.accounts
    val choices=(listOf("audius")+accounts.map{it.id}).distinct()
    fun label(id:String)=accounts.firstOrNull{it.id==id}?.name?:id
    Header("ADD MUSIC","Choose source / review metadata / save local audio")
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("Files","Direct link","Track details","Audio search").forEach{item->Action(item,filled=tab==item){tab=item}}}
    Spacer(Modifier.height(12.dp))
    when(tab){
        "Files"->CardPanel(Modifier.fillMaxWidth()){Text(t("Import existing music files or a whole folder. Source files are not changed."));Action("SELECT FILES",filled=true,onClick=onFiles);Action("SELECT FOLDER",onClick=onFolder)}
        "Direct link"->CardPanel(Modifier.fillMaxWidth()){Text(t("Only a direct public HTTPS audio file you are entitled to download. Streaming links and protected media are not converted."),color=Muted)
            OutlinedTextField(direct,{direct=it},label={Text(t("Audio link"))},modifier=Modifier.fillMaxWidth(),singleLine=true)
            if (soundCloud != null) {
                SoundCloudTrackPreviewCard(soundCloud)
                Text(t(SoundCloudImportUrl.MANUAL_DOWNLOAD_MESSAGE), color = Muted)
                Action("OPEN SOUNDCLOUD", filled = true) { openFailed = runCatching { uriHandler.openUri(soundCloud) }.isFailure }
                Action("CHOOSE DOWNLOADED FILE", onClick = onFiles)
                if (openFailed) Text(t("Could not open the link"), color = MaterialTheme.colorScheme.error)
            } else {
            Toggle("I have permission to download this audio",authorized){authorized=it}
            Toggle("Find missing cover and lyrics",enrich){enrich=it}
            Action("DOWNLOAD AND IMPORT",enabled=authorized&&direct.isNotBlank(),filled=true){work("Downloading audio..."){
                var t=MetadataServices.directAudio(direct,store){}
                if(enrich){if(t.cover==null)t=runCatching{MetadataServices.artwork(t,store)}.getOrDefault(t);if(t.lyrics.isBlank()&&t.lrc.isBlank())t=runCatching{MetadataServices.lyrics(t)}.getOrDefault(t)}
                store.add(listOf(t));direct="";"Downloaded "+t.title
            }}
            }
        }
        "Track details"->Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){OutlinedTextField(query,{query=it},label={Text(t("Song or artist"))},modifier=Modifier.weight(1f),singleLine=true);Action("SEARCH",enabled=query.isNotBlank()){work("Searching metadata..."){metadata=MetadataServices.searchMetadata(query);"Found "+metadata.size+" tracks"}}}
            LazyColumn(verticalArrangement=Arrangement.spacedBy(5.dp)){items(metadata){m->CardPanel(Modifier.fillMaxWidth()){Text(m.title,fontSize=17.sp);Text(m.artist+" / "+m.album,color=Muted)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){Action("SAVE DETAILS"){work("Creating metadata entry..."){val id=UUID.randomUUID().toString();var t=DesktopTrack(id,"metadata:"+id,m.title,m.artist,m.album,m.durationMs);t=runCatching{MetadataServices.artwork(t,store)}.getOrDefault(t);t=runCatching{MetadataServices.lyrics(t)}.getOrDefault(t);store.add(listOf(t));"Saved details; attach audio from Edit track"}}
                    Action("FIND AUDIO"){query=m.artist+" "+m.title;tab="Audio search"}
                }}}}
        }
        else->Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){choices.forEach{id->FilterChip(id in sources,onClick={sources=if(id in sources)sources-id else sources+id},label={Text(label(id))})}}
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){OutlinedTextField(query,{query=it},label={Text(t("Track or artist"))},modifier=Modifier.weight(1f),singleLine=true);Action("SEARCH SOURCES",enabled=query.isNotBlank()&&sources.isNotEmpty(),filled=true){work("Searching selected sources..."){
                val found=coroutineScope{sources.map{id->async{ id to runCatching{client.tracks(id,query.trim(),0,50)} }}.awaitAll()}
                results=found.flatMap{it.second.getOrNull()?.tracks.orEmpty()};errors=found.filter{it.second.isFailure}.map{label(it.first)+": "+(it.second.exceptionOrNull()?.message?:"Unavailable")}
                "Found "+results.size+" tracks"
            }}}
            errors.forEach{Text(it,color=Muted,fontSize=11.sp)}
            LazyColumn(verticalArrangement=Arrangement.spacedBy(5.dp)){items(results,key={it.accountId+":"+it.id}){r->CardPanel(Modifier.fillMaxWidth()){
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){Column(Modifier.weight(1f)){Text(r.title);Text(r.artist+" / "+label(r.accountId)+" / "+time(r.durationMs),color=Muted,fontSize=12.sp)};Action("PLAY"){player.playRemote(r,accounts.firstOrNull{it.id==r.accountId})};Action("DOWNLOAD",enabled=r.downloadAllowed){work("Downloading authorized audio..."){var t=MetadataServices.download(client,r,store){};if(t.cover==null)t=runCatching{MetadataServices.artwork(t,store)}.getOrDefault(t);if(t.lyrics.isBlank()&&t.lrc.isBlank())t=runCatching{MetadataServices.lyrics(t)}.getOrDefault(t);store.add(listOf(t));"Imported "+t.title}}}
            }}}
        }
    }
}
