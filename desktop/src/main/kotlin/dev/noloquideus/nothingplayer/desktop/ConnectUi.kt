package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.connect.*
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.DataFlavor
import kotlinx.coroutines.*

@Composable
fun ConnectPage(connect:DesktopConnect, previewState: ConnectRoomState? = null){
    val liveState by connect.room.state.collectAsState()
    val state = previewState ?: liveState
    var addresses by remember{mutableStateOf(if(previewState!=null)listOf("192.168.1.12") else connectAddresses())}
    var address by remember{mutableStateOf(addresses.firstOrNull().orEmpty())}
    var invitation by remember{mutableStateOf("")}
    var share by remember{mutableStateOf(false)}
    var search by remember{mutableStateOf("")}
    var selected by remember{mutableStateOf(emptySet<String>())}
    var confirm by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    val scope=rememberCoroutineScope()
    var discovered by remember{mutableStateOf(emptyList<DiscoveredConnectRoom>())}
    var scanning by remember{mutableStateOf(false)}
    fun discover(){scope.launch{scanning=true;discovered=runCatching{withContext(Dispatchers.IO){discoverConnectRooms()}}.getOrDefault(emptyList());scanning=false}}
    LaunchedEffect(Unit){if(previewState==null)discover()}
    LaunchedEffect(state.joined,state.catalog){
        val available=state.catalog.map{it.id}.toSet()
        selected=if(state.joined)selected.intersect(available) else emptySet()
    }
    val idle=state.invitation==null&&!state.joined&&!state.working
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=14.dp),contentPadding=PaddingValues(top=8.dp,bottom=28.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        item {
            ConnectHero(t("One room. Every device."),t("Listen together / share files"),t(state.status),state.joined||state.invitation!=null)
            if(error.isNotBlank())Text(t(error),color=MaterialTheme.colorScheme.error,modifier=Modifier.padding(top=8.dp))
        }
        if(idle)item{
            ConnectAdaptivePair(
                first={
                    ConnectCard("01",t("Host a room"),t("Create a private room on your local Wi-Fi. Play audio you are permitted to share."),Modifier.fillMaxWidth()){
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                            Column(Modifier.weight(1f)){
                                Text(t("Allow library file transfers"),style=MaterialTheme.typography.titleSmall)
                                Text(t("Allow connected devices to receive my local library"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(share,{share=it})
                        }
                        HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.35f))
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text(t("Local network"),Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                            TextButton(onClick={scope.launch{addresses=withContext(Dispatchers.IO){connectAddresses()};address=addresses.firstOrNull().orEmpty()}}){Text(t("Refresh"))}
                        }
                        if(addresses.isEmpty())Text(t("No local network found"),color=MaterialTheme.colorScheme.onSurfaceVariant)
                        addresses.forEach { ip->
                            Surface(shape=androidx.compose.foundation.shape.RoundedCornerShape(12.dp), color=MaterialTheme.colorScheme.onSurface.copy(alpha=if(address==ip).09f else .035f)){
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){RadioButton(address==ip,{address=ip});Text(ip,fontFamily=androidx.compose.ui.text.font.FontFamily.Monospace)}
                            }
                        }
                        Button(onClick={connect.room.startHost(address,connect.provider(share))},enabled=address.isNotBlank(),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(t("Create room"))}
                        OutlinedButton(onClick={runCatching{ProcessBuilder("explorer.exe","ms-settings:network-mobilehotspot").start()}.onFailure{error="Open Windows Settings > Network & Internet > Mobile hotspot"}},modifier=Modifier.fillMaxWidth()){Text(t("Open Windows mobile hotspot"))}
                        Text(t("Enable hotspot in Windows, connect guests to it, then refresh networks."),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                second={
                    ConnectCard("02",t("Join a room"),t("Connect using the invitation from another Nothing Player."),Modifier.fillMaxWidth()){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text(t("Nearby rooms"),Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                            if(scanning)CircularProgressIndicator(Modifier.size(20.dp),strokeWidth=2.dp)
                            else TextButton(onClick={discover()}){Text(t("Find nearby rooms"))}
                        }
                        if(discovered.isEmpty()&&!scanning)Text(t("No rooms found yet"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        discovered.forEach{ConnectMetric(t("Invitation required"),"${it.address}:${it.port}",Modifier.fillMaxWidth())}
                        OutlinedTextField(invitation,{invitation=it.take(1024)},label={Text(t("Connect invitation"))},modifier=Modifier.fillMaxWidth(),minLines=3,maxLines=4)
                        OutlinedButton(onClick={invitation=runCatching{Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor).toString().take(1024)}.getOrDefault("")},modifier=Modifier.fillMaxWidth()){Text(t("Paste"))}
                        OutlinedButton(onClick={chooseFiles(false,false,arrayOf("png","jpg","jpeg")){files->scope.launch{runCatching{withContext(Dispatchers.IO){val file=files.first();require(file.length()<=20_000_000);val image=javax.imageio.ImageIO.createImageInputStream(file).use{input->val reader=javax.imageio.ImageIO.getImageReaders(input).asSequence().first();try{reader.input=input;require(reader.getWidth(0).toLong()*reader.getHeight(0)<=16_000_000);reader.read(0)}finally{reader.dispose()}};val pixels=image.getRGB(0,0,image.width,image.height,null,0,image.width);com.google.zxing.MultiFormatReader().decode(com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(com.google.zxing.RGBLuminanceSource(image.width,image.height,pixels)))).text.also{ConnectInvite.parse(it)}}}.onSuccess{invitation=it;error=""}.onFailure{error="Cannot read Connect QR"}}}},modifier=Modifier.fillMaxWidth()){Text(t("Read QR image"))}
                        Button(onClick={connect.room.join(invitation);invitation=""},enabled=invitation.isNotBlank(),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(t("Join room"))}
                    }
                }
            )
        }
        state.invitation?.let{code->
            item {
                ConnectAdaptivePair(
                    first={
                        ConnectCard("01",t("Room invitation"),t("Share the invitation privately. It expires when the host closes the room."),Modifier.fillMaxWidth()){
                            val qr=remember(code){connectQr(code)}
                            Canvas(Modifier.align(Alignment.CenterHorizontally).size(208.dp).background(Color.White,androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).padding(8.dp)){
                                val unit=size.width/qr.size
                                qr.forEachIndexed{y,row->row.forEachIndexed{x,black->if(black)drawRect(Color.Black,Offset(x*unit,y*unit),Size(unit,unit))}}
                            }
                            OutlinedButton(onClick={Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(code),null)},modifier=Modifier.fillMaxWidth()){Text(t("Copy invitation"))}
                        }
                    },
                    second={
                        ConnectCard("02",t("Connected devices"),modifier=Modifier.fillMaxWidth()){
                            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                                ConnectMetric(t("Devices"),state.peers.size.toString(),Modifier.weight(1f))
                                ConnectMetric(t("Room status"),t("Hosting"),Modifier.weight(1f))
                            }
                            if(state.peers.isEmpty())Text(t("Waiting for another device"),color=MaterialTheme.colorScheme.onSurfaceVariant)
                            state.peers.forEach{peer->
                                HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.3f))
                                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                    ConnectPill(t("Online"),true)
                                    Text(peer.name,Modifier.weight(1f),maxLines=2)
                                    TextButton(onClick={connect.room.revoke(peer.id)}){Text(t("Disconnect"))}
                                }
                            }
                        }
                    }
                )
            }
            item{
                ConnectCard("03",t("Room playback"),t("Playback is controlled from the normal Windows player."),Modifier.fillMaxWidth()){
                    ConnectNowPlaying(state.current,t("Choose a song in the library"),t("Playing"),t("Paused"))
                    OutlinedButton(onClick={connect.room.leave()},colors=ButtonDefaults.outlinedButtonColors(contentColor=MaterialTheme.colorScheme.error)){Text(t("End room"))}
                }
            }
        }
        if(state.joined){
            item{
                ConnectCard("01",t("LISTEN TOGETHER"),modifier=Modifier.fillMaxWidth()){
                    ConnectNowPlaying(state.current,t("Host is idle"),t("Playing"),t("Paused"))
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f)){
                            Text(t("Listen with host"),style=MaterialTheme.typography.titleSmall)
                            Text(t("Play in sync with the room"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(state.listening,{connect.room.setListening(it)})
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        ConnectMetric(t("Network latency"),state.rttMs?.let{"$it ms"}?:"—",Modifier.weight(1f))
                        ConnectMetric(t("Playback drift"),state.driftMs?.let{"$it ms"}?:"—",Modifier.weight(1f))
                    }
                    ConnectAdaptivePair(
                        first={Column{
                            Row{Text(t("Volume"),Modifier.weight(1f));Text("${(state.volume*100).toInt()}%")}
                            Slider(state.volume,{connect.room.volume(it)})
                        }},
                        second={Column{
                            Row{Text(t("Output delay correction"),Modifier.weight(1f));Text("${state.delayMs} ms")}
                            Slider(state.delayMs.toFloat(),{connect.room.delayMs(it.toInt())},valueRange=-1000f..1000f)
                            TextButton(onClick={connect.room.delayMs(0)}){Text(t("Reset delay"))}
                        }}
                    )
                    OutlinedButton(onClick={connect.room.leave();selected=emptySet()},colors=ButtonDefaults.outlinedButtonColors(contentColor=MaterialTheme.colorScheme.error)){Text(t("Leave room"))}
                }
            }
            item{
                ConnectCard("02",t("RECEIVE / LIBRARY"),t("Choose files to copy. Existing tracks are never overwritten."),Modifier.fillMaxWidth()){
                    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        ConnectMetric(t("Shared tracks"),state.catalog.size.toString(),Modifier.weight(1f))
                        ConnectMetric(t("Selected"),selected.size.toString(),Modifier.weight(1f))
                    }
                    OutlinedTextField(search,{search=it},label={Text(t("Search shared tracks"))},modifier=Modifier.fillMaxWidth(),singleLine=true)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                        TextButton(onClick={selected=state.catalog.map{it.id}.toSet()}){Text(t("Select all"))}
                        TextButton(onClick={selected=emptySet()}){Text(t("Clear"))}
                        TextButton(onClick={connect.room.refreshCatalog()}){Text(t("Refresh"))}
                    }
                    Button(onClick={confirm=true},enabled=selected.isNotEmpty()&&!state.transfer,modifier=Modifier.fillMaxWidth()){Text(t("Receive")+" · ${selected.size}")}
                    if(state.transfer)LinearProgressIndicator(Modifier.fillMaxWidth())
                    if(state.transferStatus.isNotBlank())ConnectPill(state.transferStatus,state.transfer)
                    if(state.catalog.isEmpty())Text(t("No shared tracks"),color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(state.catalog.filter{search.isBlank()||it.title.contains(search,true)||it.artist.contains(search,true)||it.album.contains(search,true)},key={it.id}){track->
                ConnectTrackTile(track.title,listOf(track.artist,track.album).filter{it.isNotBlank()}.joinToString(" · "),track.extension,track.durationMs,track.id in selected){checked->
                    selected=if(checked)selected+track.id else selected-track.id
                }
            }
        }
        if(state.working)item{
            ConnectCard("…",t(state.status),t("Connecting devices over your local network"),Modifier.fillMaxWidth()){
                LinearProgressIndicator(Modifier.fillMaxWidth())
                OutlinedButton(onClick={connect.room.leave()}){Text(t("Cancel"))}
            }
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(t("Receive tracks")+" · ${selected.size}")},text={Text(t("Audio, artwork, available lyrics and Audio DNA will be copied into your local library. Existing tracks are kept."))},confirmButton={TextButton(onClick={confirm=false;connect.room.receive(selected.toList());selected=emptySet()}){Text(t("Receive"))}},dismissButton={TextButton(onClick={confirm=false}){Text(t("Cancel"))}})
}

@Composable
private fun ConnectAdaptivePair(first: @Composable () -> Unit, second: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if(maxWidth >= 730.dp){
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp),verticalAlignment=Alignment.Top){
                Box(Modifier.weight(1f)){first()}
                Box(Modifier.weight(1f)){second()}
            }
        }else{
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(14.dp)){
                first()
                second()
            }
        }
    }
}
