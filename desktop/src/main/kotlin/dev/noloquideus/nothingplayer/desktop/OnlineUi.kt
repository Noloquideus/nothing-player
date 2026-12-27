package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.remote.*
import dev.noloquideus.nothingplayer.radio.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.UUID

@Composable fun OnlinePage(library:DesktopLibrary,store:LibraryStore,client:RemoteMusicClient,player:DesktopPlayback,work:Work,initialQuery:String="",initialTab:String="Sources"){
    var tab by remember(initialTab){mutableStateOf(initialTab)}
    var selected by remember{mutableStateOf(RemoteService.AUDIUS)}
    var accounts by remember{mutableStateOf(client.accounts)}
    var accountId by remember{mutableStateOf("audius")}
    var query by remember(initialQuery){mutableStateOf(initialQuery)}
    var page by remember{mutableStateOf(RemotePage(emptyList(),false))}
    var offset by remember{mutableStateOf(0)}
    var server by remember{mutableStateOf("")}
    var username by remember{mutableStateOf("")}
    var password by remember{mutableStateOf("")}
    var secret by remember{mutableStateOf("")}
    var apiKey by remember{mutableStateOf(false)}
    var radioQuery by remember{mutableStateOf("")}
    var radioSource by remember{mutableStateOf(RadioSource.ALL)}
    var radioCountry by remember{mutableStateOf("")}
    var radioGenre by remember{mutableStateOf("")}
    val radios=remember{RadioSourcesRepository(RadioBrowserRepository())}
    var radioVariants by remember{mutableStateOf<List<RadioStation>?>(null)}
    var radioStations by remember{mutableStateOf<List<RadioStation>>(emptyList())}
    var radioUrl by remember{mutableStateOf("")}
    var radioName by remember{mutableStateOf("")}
    var playlistProvider by remember{mutableStateOf(ImportProvider.SPOTIFY)}
    var imported by remember{mutableStateOf<ImportedPlaylist?>(null)}
    var directClient by remember{mutableStateOf("")}
    var directToken by remember{mutableStateOf("")}
    var directLink by remember{mutableStateOf("")}
    var publicLink by remember{mutableStateOf("")}
    var publicPreview by remember{mutableStateOf<ImportedPlaylist?>(null)}
    var pasted by remember{mutableStateOf("")}
    var sourceAccount by remember{mutableStateOf("audius")}
    fun saveImports(list:List<ImportedPlaylist>){
        store.update{lib->lib.copy(imported=(lib.imported+list).distinctBy{it.id})}
    }
    fun updateSong(playlist:String,index:Int,transform:(ImportedSong)->ImportedSong){
        store.update{lib->lib.copy(imported=lib.imported.map{p->if(p.id==playlist)p.copy(songs=p.songs.mapIndexed{i,song->if(i==index)transform(song)else song})else p})}
    }
    suspend fun findOnline(song:ImportedSong):RemoteTrack? {
        val page=client.tracks(sourceAccount,song.searchQuery,0,50)
        return exactMatch(song,page.tracks)
    }
    fun localSong(song:ImportedSong):DesktopTrack? {
        val all=store.state.value.tracks.filterNot{it.remote}
        return all.firstOrNull{it.id==song.assets?.localUri}?:exactMatch(song,all.map{RemoteTrack(it.id,"local",it.title,it.artist,it.album,it.durationMs,streamUrl=it.address)})?.let{match->all.firstOrNull{it.id==match.id}}
    }
    Header("ONLINE","Connect your own services, browse public sources, transfer library metadata.")
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.padding(bottom=12.dp)){
        listOf("Sources","Radio","Import playlists").forEach{item->Action(item,filled=tab==item){tab=item}}
    }
    when(tab){
        "Sources"-> {
            Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Column(Modifier.width(310.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    CardPanel(Modifier.fillMaxWidth()){
                        Label("CONNECT SOURCE")
                        Choice("Service",selected,RemoteService.entries){selected=it;password="";secret="";username="";server=""}
                        if(selected in setOf(RemoteService.SUBSONIC,RemoteService.JELLYFIN,RemoteService.PLEX,RemoteService.WEBDAV))OutlinedTextField(server,{server=it},label={Text(t("Server URL"))},singleLine=true)
                        if(selected in setOf(RemoteService.SUBSONIC,RemoteService.JELLYFIN,RemoteService.WEBDAV,RemoteService.SOUNDCLOUD))OutlinedTextField(username,{username=it},label={Text(if(selected==RemoteService.SOUNDCLOUD)"Client ID" else "Username")},singleLine=true)
                        if(selected !in setOf(RemoteService.AUDIUS,RemoteService.INTERNET_ARCHIVE))OutlinedTextField(password,{password=it},label={Text(when(selected){RemoteService.JAMENDO->"Client ID";RemoteService.PLEX->"Plex token";RemoteService.SOUNDCLOUD->"Client secret";else->"Password or API key"})},visualTransformation=PasswordVisualTransformation(),singleLine=true)
                        if(selected==RemoteService.SUBSONIC)Toggle("API key",apiKey){apiKey=it}
                        if(selected==RemoteService.AUDIUS)OutlinedTextField(secret,{secret=it},label={Text(t("Optional Audius API key"))},visualTransformation=PasswordVisualTransformation(),singleLine=true)
                        Action("CONNECT",filled=true){work("Connecting source..."){
                            when(selected){
                                RemoteService.SUBSONIC->client.connectSubsonic(server,username,password,apiKey)
                                RemoteService.JELLYFIN->client.connectJellyfin(server,username,password)
                                RemoteService.AUDIUS->client.saveAudiusKey(secret)
                                RemoteService.JAMENDO->client.connectJamendo(password)
                                RemoteService.PLEX->client.connectPlex(server,password)
                                RemoteService.WEBDAV->client.connectWebDav(server,username,password)
                                RemoteService.INTERNET_ARCHIVE->client.connectInternetArchive()
                                RemoteService.SOUNDCLOUD->client.connectSoundCloud(username,password)
                            }
                            accounts=client.accounts;password="";secret="";accounts.lastOrNull()?.let{accountId=it.id};"Source connected. Credentials encrypted with Windows DPAPI."
                        }}
                        Text(t("Use your own authorized account. Keys never enter the exported library."),color=Muted,fontSize=11.sp)
                    }
                    CardPanel(Modifier.fillMaxWidth()){
                        Label("CONNECTED")
                        Action("Audius"){accountId="audius";offset=0}
                        accounts.forEach{a->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){TextButton(onClick={accountId=a.id;offset=0}){Text(a.name,maxLines=1,overflow=TextOverflow.Ellipsis)};Spacer(Modifier.weight(1f));TextButton(onClick={client.remove(a.id);accounts=client.accounts;accountId="audius"}){Text(t("X"))}}}
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Label("SEARCH / "+(accounts.firstOrNull{it.id==accountId}?.name?:"Audius"))
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
                        OutlinedTextField(query,{query=it},label={Text(t("Track or artist"))},modifier=Modifier.weight(1f),singleLine=true)
                        Action("SEARCH",filled=true){work("Searching source..."){offset=0;page=client.tracks(accountId,query,0,50);page.tracks.size.toString()+" results"}}
                    }
                    LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){
                        items(page.tracks,key={it.accountId+":"+it.id}){track->
                            Row(Modifier.fillMaxWidth().background(LocalPanel.current).padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                Column(Modifier.weight(1f)){Text(track.title,fontSize=14.sp,maxLines=1);Text(track.artist,color=Muted,fontSize=12.sp,maxLines=1)}
                                Text(time(track.durationMs),color=Muted,fontSize=12.sp)
                                Action("PLAY",filled=true){player.playRemote(track,accounts.firstOrNull{it.id==track.accountId})}
                                if(track.downloadAllowed)Action("DOWNLOAD"){work("Downloading authorized audio..."){store.add(listOf(MetadataServices.download(client,track,store){}));"Saved to local library"}}
                            }
                        }
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        Action("PREVIOUS",enabled=offset>0){work("Loading previous page..."){offset=(offset-50).coerceAtLeast(0);page=client.tracks(accountId,query,offset,50);"Page loaded"}}
                        Action("MORE",enabled=page.hasMore){work("Loading next page..."){offset+=50;page=client.tracks(accountId,query,offset,50);"Page loaded"}}
                    }
                }
            }
        }
        "Radio"->{
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                Choice("Source",radioSource,RadioSource.entries,{it.title}){radioSource=it}
                OutlinedTextField(radioCountry,{radioCountry=it},label={Text(t("Country"))},modifier=Modifier.width(125.dp),singleLine=true)
                OutlinedTextField(radioGenre,{radioGenre=it},label={Text(t("Genre"))},modifier=Modifier.width(145.dp),singleLine=true)
                Action("FEATURED"){work("Loading featured stations..."){radioStations=radios.featured(radioSource,100).getOrThrow();"Loaded "+radioStations.size+" stations"}}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                OutlinedTextField(radioQuery,{radioQuery=it},label={Text(t("Radio station"))},modifier=Modifier.weight(1f),singleLine=true)
                Action("SEARCH",filled=true){work("Searching radio..."){radioStations=radios.search(radioSource,radioQuery,radioCountry.takeIf{it.isNotBlank()},radioGenre.takeIf{it.isNotBlank()},100).getOrThrow();radioStations.size.toString()+" stations"}}
            }
            Row(Modifier.padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                OutlinedTextField(radioName,{radioName=it},label={Text(t("Station / stream name"))},modifier=Modifier.width(180.dp))
                OutlinedTextField(radioUrl,{radioUrl=it},label={Text(t("Authorized direct HTTP(S) audio URL"))},modifier=Modifier.weight(1f))
                Action("ADD STREAM"){work("Adding stream..."){
                    val url=radioUrl.trim().toHttpUrlOrNull()?:error("Enter HTTP(S) audio URL")
                    require(url.username.isEmpty()&&url.password.isEmpty()&&url.query==null){"Do not save credentials in a stream URL."}
                    val t=DesktopTrack(UUID.randomUUID().toString(),url.toString(),radioName.ifBlank{"Custom stream"},remote=true,radio=true)
                    store.add(listOf(t));player.play(t,listOf(t));"Stream added"
                }}
            }
            LazyColumn(verticalArrangement=Arrangement.spacedBy(5.dp)){
                items(radioStations,key={it.stationUuid}){station->Row(Modifier.fillMaxWidth().background(LocalPanel.current).padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Column(Modifier.weight(1f)){Text(station.cleanName);Text(listOfNotNull(station.country,station.codec).joinToString(" / "),color=Muted,fontSize=12.sp)}
                    Action("PLAY"){work("Resolving radio..."){val url=radios.resolveStream(station).getOrThrow()
                        val parsed=url.toHttpUrlOrNull()?:error("Unsupported stream URL")
                        require(parsed.username.isEmpty()&&parsed.password.isEmpty())
                        val remote=RemoteTrack(station.stationUuid,"radio",station.cleanName,station.country.orEmpty(),streamUrl=url)
                        player.playRemote(remote,null,true);"Radio playing"}}
                    Action("VARIANTS"){work("Finding station streams..."){radioVariants=radios.variants(station).getOrThrow();"Streams found"}}
                    Action("SAVE"){work("Saving station..."){val u=radios.resolveStream(station).getOrThrow().toHttpUrlOrNull()?:error("Invalid stream");require(u.username.isEmpty()&&u.password.isEmpty()&&u.query==null){"Do not save credentials in a stream URL."};store.add(listOf(DesktopTrack(UUID.randomUUID().toString(),u.toString(),station.cleanName,station.country.orEmpty(),remote=true,radio=true)));"Radio station saved"}}
                }}
            }
            radioVariants?.let{variants->AlertDialog(onDismissRequest={radioVariants=null},title={Text(t("Station formats"))},text={LazyColumn(Modifier.heightIn(max=400.dp)){items(variants){station->Row(verticalAlignment=Alignment.CenterVertically){Text(station.cleanName+" / "+station.codec+" / "+station.bitrate+" kbps",Modifier.weight(1f));Action("PLAY"){work("Selecting stream..."){val u=radios.resolveStream(station).getOrThrow();player.playRemote(RemoteTrack(station.stationUuid,"radio",station.cleanName,station.country.orEmpty(),streamUrl=u),null,true);radioVariants=null;"Playing"}}}}}},confirmButton={TextButton(onClick={radioVariants=null}){Text(t("Close"))}})}
        }
        else-> {
            CardPanel(Modifier.fillMaxWidth()){
                Label("IMPORT PLAYLISTS")
                Text(t("Import metadata from an authorized account or export file. Audio is downloaded only from a source that grants it."),color=Muted,fontSize=12.sp)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Choice("Provider",playlistProvider,ImportProvider.entries,{it.label}){playlistProvider=it;publicLink="";directLink="";directClient="";directToken=""}
                    Action("IMPORT EXPORT FILE",filled=true){chooseFiles(extensions=arrayOf("csv","json","zip","xml","html","txt")){files->work("Parsing export..."){
                        val list=files.flatMap{f->f.inputStream().use{ImportedLibraryParser.parse(playlistProvider,f.name,it)}}
                        saveImports(list);"Imported "+list.sumOf{it.songs.size}+" metadata entries"
                    }}}
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement=Arrangement.spacedBy(6.dp)){
                item { CardPanel(Modifier.fillMaxWidth()){
                    Label("IMPORT BY PUBLIC LINK")
                    Text(t("Paste a public playlist link. No account or API key is needed. Only visible song metadata is imported; private or incomplete lists require an export or official API."),color=Muted,fontSize=12.sp)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        listOf(ImportProvider.SPOTIFY,ImportProvider.YOUTUBE,ImportProvider.APPLE).forEach { provider ->
                            Action(provider.label,filled=playlistProvider==provider){
                                if(playlistProvider!=provider){playlistProvider=provider;publicLink="";directLink="";directClient="";directToken=""}
                            }
                        }
                    }
                    if(PublicPlaylistParser.supported(playlistProvider)){
                        OutlinedTextField(publicLink,{publicLink=it.take(2048)},label={Text(t("Public playlist URL"))},modifier=Modifier.fillMaxWidth(),singleLine=true)
                        Action("IMPORT BY PUBLIC LINK",enabled=publicLink.isNotBlank(),filled=true){
                            val provider=playlistProvider;val link=publicLink
                            work("Reading public playlist..."){
                                publicPreview=PublicPlaylistClient().importPlaylist(provider,link)
                                "Review the public playlist metadata before saving."
                            }
                        }
                    }
                    Text(t("Audio is not downloaded from the original service."),color=Muted,fontSize=12.sp)
                }}
                item { CardPanel(Modifier.fillMaxWidth()){
                    Label("OFFICIAL ACCOUNT IMPORT / PASTED PLAYLIST")
                    when(playlistProvider){
                        ImportProvider.SPOTIFY->{
                            Text("Register "+DesktopLibraryImport.SPOTIFY_REDIRECT+" as your Spotify application's redirect. Read-only PKCE authorization opens your browser.",color=Muted,fontSize=12.sp)
                            OutlinedTextField(directClient,{directClient=it},label={Text(t("Spotify Client ID"))},singleLine=true)
                            Action("AUTHORIZE AND IMPORT",enabled=directClient.isNotBlank()){work("Waiting for Spotify authorization..."){val result=DesktopLibraryImport.spotify(directClient.trim());saveImports(result.playlists);"Imported "+result.playlists.sumOf{it.songs.size}+" Spotify entries"}}
                        }
                        ImportProvider.APPLE->{
                            Text(t("MusicKit developer token and Music User Token for your authorized library. Neither token is saved."),color=Muted,fontSize=12.sp)
                            OutlinedTextField(directClient,{directClient=it},label={Text(t("Developer token"))},visualTransformation=PasswordVisualTransformation(),singleLine=true)
                            OutlinedTextField(directToken,{directToken=it},label={Text(t("Music User Token"))},visualTransformation=PasswordVisualTransformation(),singleLine=true)
                            Action("IMPORT APPLE LIBRARY",enabled=directClient.isNotBlank()&&directToken.isNotBlank()){work("Importing Apple Music library..."){val r=LibraryImportClient().importAppleLibrary(directClient.trim(),directToken.trim());saveImports(r.playlists);directClient="";directToken="";"Imported "+r.playlists.sumOf{it.songs.size}+" Apple Music entries"}}
                        }
                        ImportProvider.YOUTUBE->{
                            OutlinedTextField(directLink,{directLink=it},label={Text(t("Public YouTube Music playlist URL"))},singleLine=true)
                            OutlinedTextField(directToken,{directToken=it},label={Text(t("YouTube Data API key"))},visualTransformation=PasswordVisualTransformation(),singleLine=true)
                            Action("IMPORT YOUTUBE PLAYLIST",enabled=directLink.isNotBlank()&&directToken.isNotBlank()){work("Importing playlist..."){val pl=LibraryImportClient().importYouTubePlaylist(directLink,directToken);saveImports(listOf(pl));directToken="";"Imported "+pl.songs.size+" tracks"}}
                        }
                        else->Text(t("Use your provider's downloaded library export or paste the list below. Private browser cookies/sessions are not copied."),color=Muted,fontSize=12.sp)
                    }
                    OutlinedTextField(pasted,{pasted=it},label={Text(t("Paste track list or CSV: artist - title"))},modifier=Modifier.fillMaxWidth().height(80.dp))
                    Action("IMPORT PASTED LIST",enabled=pasted.isNotBlank()){work("Parsing list..."){val list=ImportedLibraryParser.parsePasted(playlistProvider,"Pasted library",pasted);saveImports(list);pasted="";"Imported "+list.sumOf{it.songs.size}+" entries"}}
                    Choice("Matching source",sourceAccount,(listOf("audius")+accounts.map{it.id}).distinct(),{id->accounts.firstOrNull{it.id==id}?.name?:id}){sourceAccount=it}
                }}

                items(library.imported,key={it.id}){p->CardPanel(Modifier.fillMaxWidth()){
                    Text(p.name+" / "+p.provider.label+" / "+p.songs.size+" tracks")
                    Text(p.songs.count{it.assets?.localUri!=null}.toString()+" local / "+p.songs.count{it.match!=null}.toString()+" online matches",color=Muted,fontSize=12.sp)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Action("VIEW"){imported=p};Action("MATCH LOCAL FILES"){work("Matching metadata..."){
                        val songs=p.songs.map{song->val local=localSong(song);if(local!=null)song.copy(assets=ImportedAssets(local.id,local.cover!=null,local.lyrics.isNotBlank()||local.lrc.isNotBlank()))else song}
                        val matches=songs.mapNotNull{it.assets?.localUri}
                        store.update{lib->lib.copy(imported=lib.imported.map{if(it.id==p.id)it.copy(songs=songs)else it},playlists=(lib.playlists.filterNot{it.id==p.id}+DesktopPlaylist(p.id,p.name,matches)).distinctBy{it.id})}
                        "Matched "+matches.size+" of "+p.songs.size+"; playlist saved"
                    }};Action("RESOLVE ONLINE (NEXT 30)"){work("Resolving authorized sources..."){
                        var count=0
                        p.songs.withIndex().filter{it.value.match==null&&localSong(it.value)==null}.take(30).forEach{(index,song)->
                            val remote=runCatching{findOnline(song)}.getOrNull()
                            if(remote!=null){val match=ImportedMatch(remote.accountId,remoteTrackKey(remote.id),remote.title,remote.artist);updateSong(p.id,index){it.copy(match=match,downloadMatch=match.takeIf{remote.downloadAllowed})};count++}
                        }
                        "Resolved "+count+" tracks"
                    }}}
                }}
            }
            publicPreview?.let { preview ->
                AlertDialog(onDismissRequest={publicPreview=null}, title={Text(t("Review library import"))},
                    text={
                        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Text(preview.name + " / " + preview.provider.label + " / " + preview.songs.size + " " + t("tracks"))
                            Text(t("Only tracks visible on the public page are included; the list may be incomplete."),color=Muted,fontSize=12.sp)
                            LazyColumn(Modifier.heightIn(max=300.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                items(preview.songs){song->Text(song.title + if(song.artist.isNotBlank()) " / " + song.artist else "",fontSize=12.sp)}
                            }
                        }
                    },confirmButton={TextButton(onClick={saveImports(listOf(preview));publicLink="";publicPreview=null}){Text(t("IMPORT"))}},
                    dismissButton={TextButton(onClick={publicPreview=null}){Text(t("CANCEL"))}})
            }
            imported?.let{selected->
                val p=library.imported.firstOrNull{it.id==selected.id}?:selected
                AlertDialog(onDismissRequest={imported=null},title={Text(p.name)},text={
                    LazyColumn(Modifier.heightIn(max=530.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                        itemsIndexed(p.songs){index,song->
                            val local=localSong(song)
                            CardPanel(Modifier.fillMaxWidth()){
                                Text(song.title+" / "+song.artist,fontSize=13.sp)
                                Text(if(local!=null)"Local audio / "+(if(local.cover!=null)"cover " else "")+(if(local.lyrics.isNotBlank()||local.lrc.isNotBlank())"lyrics" else "")else if(song.match!=null)"Online match" else "Not matched",color=Muted,fontSize=11.sp)
                                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                    Action("PLAY"){if(local!=null)player.play(local)else work("Finding online audio..."){val remote=findOnline(song)?:error("No exact authorized match");player.playRemote(remote,accounts.firstOrNull{it.id==remote.accountId});"Playing online"}}
                                    Action("DOWNLOAD",enabled=local==null){work("Finding authorized download..."){
                                        val remote=findOnline(song)?:error("No exact authorized source")
                                        require(remote.downloadAllowed){"This source has not granted downloads"}
                                        var t=MetadataServices.download(client,remote,store){}
                                        if(t.cover==null)t=runCatching{MetadataServices.artwork(t,store)}.getOrDefault(t)
                                        if(t.lyrics.isBlank()&&t.lrc.isBlank())t=runCatching{MetadataServices.lyrics(t)}.getOrDefault(t)
                                        store.add(listOf(t));updateSong(p.id,index){it.copy(assets=ImportedAssets(t.id,t.cover!=null,t.lyrics.isNotBlank()||t.lrc.isNotBlank()))};"Downloaded and matched assets"
                                    }}
                                    song.originalUrl(p.provider)?.let{url->Action("ORIGINAL"){java.awt.Desktop.getDesktop().browse(java.net.URI(url))}}
                                }
                                if(local!=null&&(local.cover==null||local.lyrics.isBlank()&&local.lrc.isBlank()))Action("FIND COVER / LYRICS"){work("Fetching missing metadata..."){
                                    var track=local
                                    if(track.cover==null)track=runCatching{MetadataServices.artwork(track,store)}.getOrDefault(track)
                                    if(track.lyrics.isBlank()&&track.lrc.isBlank())track=runCatching{MetadataServices.lyrics(track)}.getOrDefault(track)
                                    store.edit(track);updateSong(p.id,index){it.copy(assets=ImportedAssets(track.id,track.cover!=null,track.lyrics.isNotBlank()||track.lrc.isNotBlank()))};"Metadata updated"
                                }}
                            }
                        }
                    }
                },confirmButton={TextButton(onClick={imported=null}){Text(t("Close"))}})
            }
        }
    }
}

@Composable fun RecognitionPage(library:DesktopLibrary,store:LibraryStore,work:Work,openSearch:(String)->Unit){
    var key by remember{mutableStateOf("")}
    var found by remember{mutableStateOf<List<MetadataServices.Recognition>>(emptyList())}
    var stage by remember{mutableStateOf(RecognitionStage.IDLE)}
    var progress by remember{mutableStateOf(0f)}
    var levels by remember{mutableStateOf(emptyList<Float>())}
    val style=RecognitionButtonStyle.fromStored(library.prefs.recognitionStyle)
    Header("RECOGNIZE","Acoustic fingerprint / AcoustID")
    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(14.dp)){
        CardPanel(Modifier.weight(1f).verticalScroll(rememberScrollState())){
            Box(Modifier.fillMaxWidth().height(270.dp),contentAlignment=Alignment.Center){
                RecognitionButton(style,stage,Modifier.size(245.dp),levels,progress)
            }
            Text(t("Listen for 8 seconds with the default microphone. Only the fingerprint is sent; the temporary capture is deleted."),color=Muted)
            OutlinedTextField(key,{key=it},label={Text(t("Your AcoustID client key"))},visualTransformation=PasswordVisualTransformation(),singleLine=true)
            Action(if(stage==RecognitionStage.IDLE)"START RECOGNITION" else "LISTENING / MATCHING",enabled=key.isNotBlank()&&stage==RecognitionStage.IDLE,filled=true){
                stage=RecognitionStage.LISTENING;progress=0f;levels=emptyList();found=emptyList()
                work("Listening for music..."){
                    try{found=MetadataServices.captureAndIdentify(key,onLevel={level,p->levels=(levels+level).takeLast(13);progress=p},onMatching={stage=RecognitionStage.MATCHING});"Recognition finished: "+found.size+" matches"}
                    finally{stage=RecognitionStage.IDLE}
                }
            }
            Choice("Button",style,RecognitionButtonStyle.entries,{it.title}){store.prefs{p->p.copy(recognitionStyle=it.name)}}
        }
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
            item{Label("RESULTS / "+found.size)}
            items(found,key={it.title+" / "+it.artist}){result->CardPanel(Modifier.fillMaxWidth()){
                Text(result.title);Text(result.artist,color=Muted);Text("%.0f%%".format(result.score*100),color=LocalAccent.current)
                Action("SEARCH ONLINE"){openSearch(result.artist+" "+result.title)}
            }}
        }
    }
}
