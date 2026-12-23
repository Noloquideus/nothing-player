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

@Composable fun OnlinePage(library:DesktopLibrary,store:LibraryStore,client:RemoteMusicClient,player:DesktopPlayback,work:Work){
    var tab by remember{mutableStateOf("Sources")}
    var selected by remember{mutableStateOf(RemoteService.AUDIUS)}
    var accounts by remember{mutableStateOf(client.accounts)}
    var accountId by remember{mutableStateOf("audius")}
    var query by remember{mutableStateOf("")}
    var page by remember{mutableStateOf(RemotePage(emptyList(),false))}
    var offset by remember{mutableStateOf(0)}
    var server by remember{mutableStateOf("")}
    var username by remember{mutableStateOf("")}
    var password by remember{mutableStateOf("")}
    var secret by remember{mutableStateOf("")}
    var apiKey by remember{mutableStateOf(false)}
    var radioQuery by remember{mutableStateOf("")}
    var radioStations by remember{mutableStateOf<List<RadioStation>>(emptyList())}
    var radioUrl by remember{mutableStateOf("")}
    var radioName by remember{mutableStateOf("")}
    var playlistProvider by remember{mutableStateOf(ImportProvider.SPOTIFY)}
    var imported by remember{mutableStateOf<ImportedPlaylist?>(null)}
    Header("ONLINE","Connect your own services, browse public sources, transfer library metadata.")
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.padding(bottom=12.dp)){
        listOf("Sources","Radio","Import library").forEach{item->Action(item,filled=tab==item){tab=item}}
    }
    when(tab){
        "Sources"-> {
            Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Column(Modifier.width(310.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    CardPanel(Modifier.fillMaxWidth()){
                        Label("CONNECT SOURCE")
                        Choice("Service",selected,RemoteService.entries){selected=it;password="";secret="";username="";server=""}
                        if(selected in setOf(RemoteService.SUBSONIC,RemoteService.JELLYFIN,RemoteService.PLEX,RemoteService.WEBDAV))OutlinedTextField(server,{server=it},label={Text("Server URL")},singleLine=true)
                        if(selected in setOf(RemoteService.SUBSONIC,RemoteService.JELLYFIN,RemoteService.WEBDAV,RemoteService.SOUNDCLOUD))OutlinedTextField(username,{username=it},label={Text(if(selected==RemoteService.SOUNDCLOUD)"Client ID" else "Username")},singleLine=true)
                        if(selected !in setOf(RemoteService.AUDIUS,RemoteService.INTERNET_ARCHIVE))OutlinedTextField(password,{password=it},label={Text(when(selected){RemoteService.JAMENDO->"Client ID";RemoteService.PLEX->"Plex token";RemoteService.SOUNDCLOUD->"Client secret";else->"Password or API key"})},visualTransformation=PasswordVisualTransformation(),singleLine=true)
                        if(selected==RemoteService.SUBSONIC)Toggle("API key",apiKey){apiKey=it}
                        if(selected==RemoteService.AUDIUS)OutlinedTextField(secret,{secret=it},label={Text("Optional Audius API key")},visualTransformation=PasswordVisualTransformation(),singleLine=true)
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
                        Text("Use your own authorized account. Keys never enter the exported library.",color=Muted,fontSize=11.sp)
                    }
                    CardPanel(Modifier.fillMaxWidth()){
                        Label("CONNECTED")
                        Action("Audius"){accountId="audius";offset=0}
                        accounts.forEach{a->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){TextButton(onClick={accountId=a.id;offset=0}){Text(a.name,maxLines=1,overflow=TextOverflow.Ellipsis)};Spacer(Modifier.weight(1f));TextButton(onClick={client.remove(a.id);accounts=client.accounts;accountId="audius"}){Text("X")}}}
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Label("SEARCH / "+(accounts.firstOrNull{it.id==accountId}?.name?:"Audius"))
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
                        OutlinedTextField(query,{query=it},label={Text("Track or artist")},modifier=Modifier.weight(1f),singleLine=true)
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
                OutlinedTextField(radioQuery,{radioQuery=it},label={Text("Radio station")},modifier=Modifier.weight(1f),singleLine=true)
                Action("SEARCH",filled=true){work("Searching radio..."){radioStations=RadioBrowserRepository().search(radioQuery,limit=100).getOrThrow();radioStations.size.toString()+" stations"}}
            }
            Row(Modifier.padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                OutlinedTextField(radioName,{radioName=it},label={Text("Station / stream name")},modifier=Modifier.width(180.dp))
                OutlinedTextField(radioUrl,{radioUrl=it},label={Text("Authorized direct HTTP(S) audio URL")},modifier=Modifier.weight(1f))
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
                    Action("PLAY"){work("Resolving radio..."){val url=RadioBrowserRepository().resolveStream(station).getOrThrow()
                        val parsed=url.toHttpUrlOrNull()?:error("Unsupported stream URL")
                        require(parsed.username.isEmpty()&&parsed.password.isEmpty())
                        val remote=RemoteTrack(station.stationUuid,"radio",station.cleanName,station.country.orEmpty(),streamUrl=url)
                        player.playRemote(remote,null,true);"Radio playing"}}
                }}
            }
        }
        else-> {
            CardPanel(Modifier.fillMaxWidth()){
                Label("IMPORT LIBRARY")
                Text("Choose an authorized account export (CSV, JSON, ZIP, XML or supported playlist data). Imported metadata is local. No browser sessions or protected audio are copied.",color=Muted,fontSize=12.sp)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Choice("Provider",playlistProvider,ImportProvider.entries,{it.label}){playlistProvider=it}
                    Action("IMPORT EXPORT FILE",filled=true){chooseFiles(extensions=arrayOf("csv","json","zip","xml","html","txt")){files->work("Parsing export..."){
                        val list=files.flatMap{f->f.inputStream().use{ImportedLibraryParser.parse(playlistProvider,f.name,it)}}
                        store.update{lib->lib.copy(imported=(lib.imported+list).distinctBy{it.id})};"Imported "+list.sumOf{it.songs.size}+" metadata entries"
                    }}}
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement=Arrangement.spacedBy(6.dp)){
                items(library.imported,key={it.id}){p->CardPanel(Modifier.fillMaxWidth()){
                    Text(p.name+" / "+p.provider.label+" / "+p.songs.size+" tracks")
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Action("VIEW"){imported=p};Action("MATCH LOCAL FILES"){work("Matching metadata..."){
                        val candidates=store.state.value.tracks.filterNot{it.remote}.map{RemoteTrack(it.id,"local",it.title,it.artist,it.album,it.durationMs,streamUrl=it.address)}
                        val matches=p.songs.mapNotNull{song->exactMatch(song,candidates)?.id}
                        store.update{lib->lib.copy(playlists=(lib.playlists+DesktopPlaylist(p.id,p.name,matches)).distinctBy{it.id})}
                        "Matched "+matches.size+" of "+p.songs.size+"; playlist saved"
                    }}}
                }}
            }
            imported?.let{p->AlertDialog(onDismissRequest={imported=null},title={Text(p.name)},text={LazyColumn(Modifier.heightIn(max=450.dp)){items(p.songs){s->Text(s.title+" / "+s.artist,Modifier.padding(vertical=5.dp))}}},confirmButton={TextButton(onClick={imported=null}){Text("Close")}})}
        }
    }
}

@Composable fun RecognitionPage(work:Work){
    var key by remember{mutableStateOf("")}
    var found by remember{mutableStateOf<List<MetadataServices.Recognition>>(emptyList())}
    Header("RECOGNIZE","Acoustic fingerprint / AcoustID")
    CardPanel(Modifier.fillMaxWidth()){
        Text("Listen for 8 seconds with the default microphone. Only the computed fingerprint and duration are sent to AcoustID; the temporary capture is deleted.",color=Muted)
        OutlinedTextField(key,{key=it},label={Text("Your AcoustID client key")},visualTransformation=PasswordVisualTransformation(),singleLine=true)
        Action("START RECOGNITION",enabled=key.isNotBlank(),filled=true){work("Listening for music, keep the microphone near the source..."){found=MetadataServices.captureAndIdentify(key);"Recognition finished: "+found.size+" matches"}}
        found.forEach{result->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column{Text(result.title);Text(result.artist,color=Muted,fontSize=12.sp)};Text("%.0f%%".format(result.score*100))}}
    }
}
