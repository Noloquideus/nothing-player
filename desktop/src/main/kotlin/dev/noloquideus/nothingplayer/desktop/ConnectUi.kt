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
fun ConnectPage(connect:DesktopConnect){
    val state by connect.room.state.collectAsState()
    var addresses by remember{mutableStateOf(connectAddresses())}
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
    LaunchedEffect(Unit){discover()}
    val idle=state.invitation==null&&!state.joined&&!state.working
    val accent=LocalAccent.current
    LazyColumn(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        item{
            Text("Connect",style=MaterialTheme.typography.headlineLarge)
            Text(t("One room. Every device."),style=MaterialTheme.typography.titleMedium,color=accent)
            Text(t(state.status),color=Muted)
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        }
        if(idle)item{
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(18.dp)){
                Card(Modifier.weight(1f)){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(t("01 / HOST"),style=MaterialTheme.typography.titleLarge)
                    Text(t("Create a private room on your local Wi-Fi. Play audio you are permitted to share."))
                    Row(verticalAlignment=Alignment.CenterVertically){Checkbox(share,{share=it});Text(t("Allow library file transfers"))}
                    addresses.forEach{ip->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(address==ip,{address=ip});Text(ip)}}
                    TextButton(onClick={addresses=connectAddresses();address=addresses.firstOrNull().orEmpty()}){Text(t("Refresh networks"))}
                    Button(onClick={connect.room.startHost(address,connect.provider(share))},enabled=address.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text(t("Create room"))}
                    OutlinedButton(onClick={runCatching{ProcessBuilder("explorer.exe","ms-settings:network-mobilehotspot").start()}.onFailure{error="Open Windows Settings > Network & Internet > Mobile hotspot"}},modifier=Modifier.fillMaxWidth()){Text(t("Open Windows mobile hotspot"))}
                    Text(t("Enable hotspot in Windows, connect guests to it, then refresh networks."),style=MaterialTheme.typography.bodySmall)
                }}
                Card(Modifier.weight(1f)){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(t("02 / JOIN"),style=MaterialTheme.typography.titleLarge)
                    TextButton(onClick={discover()},enabled=!scanning){Text(if(scanning)"Finding rooms…" else "Find nearby rooms")}
                    discovered.forEach{Text("Room at "+it.address+":"+it.port+" · invitation required")}
                    Text(t("Connect using the invitation from another Nothing Player."))
                    OutlinedTextField(invitation,{invitation=it.take(1024)},label={Text(t("Connect invitation"))},modifier=Modifier.fillMaxWidth(),minLines=3)
                    OutlinedButton(onClick={invitation=runCatching{Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor).toString().take(1024)}.getOrDefault("")}){Text(t("Paste"))}
                    OutlinedButton(onClick={chooseFiles(false,false,arrayOf("png","jpg","jpeg")){files->scope.launch{runCatching{withContext(Dispatchers.IO){val file=files.first();require(file.length()<=20_000_000);val image=javax.imageio.ImageIO.createImageInputStream(file).use{input->val reader=javax.imageio.ImageIO.getImageReaders(input).asSequence().first();try{reader.input=input;require(reader.getWidth(0).toLong()*reader.getHeight(0)<=16_000_000);reader.read(0)}finally{reader.dispose()}};val pixels=image.getRGB(0,0,image.width,image.height,null,0,image.width);com.google.zxing.MultiFormatReader().decode(com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(com.google.zxing.RGBLuminanceSource(image.width,image.height,pixels)))).text.also{ConnectInvite.parse(it)}}}.onSuccess{invitation=it;error=""}.onFailure{error="Cannot read Connect QR"}}}}){Text(t("Read QR image"))}
                    Button(onClick={connect.room.join(invitation);invitation=""},enabled=invitation.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text(t("Join room"))}
                }}
            }
        }
        state.invitation?.let{code->item{
            Card(Modifier.fillMaxWidth()){Row(Modifier.padding(20.dp),horizontalArrangement=Arrangement.spacedBy(24.dp)){
                val qr=remember(code){connectQr(code)}
                Canvas(Modifier.size(220.dp).background(Color.White)){
                    val unit=size.width/qr.size
                    qr.forEachIndexed{y,row->row.forEachIndexed{x,black->if(black)drawRect(Color.Black,Offset(x*unit,y*unit),Size(unit,unit))}}
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Text(t("ROOM / ONLINE"),style=MaterialTheme.typography.titleLarge,color=accent)
                    Text(t("Share the invitation privately. It expires when the host closes the room."))
                    OutlinedButton(onClick={Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(code),null)}){Text(t("Copy invitation"))}
                    Text("DEVICES / ${state.peers.size}")
                    state.peers.forEach{peer->Row(verticalAlignment=Alignment.CenterVertically){Text(peer.name,Modifier.weight(1f));TextButton(onClick={connect.room.revoke(peer.id)}){Text(t("Disconnect"))}}}
                    Text(state.current.track?.title?:"Choose a song in the library",style=MaterialTheme.typography.titleMedium)
                    Text(t("Playback is controlled from the normal Windows player."))
                    Button(onClick={connect.room.leave()}){Text(t("End room"))}
                }
            }}
        }}
        if(state.joined){
            item{
                Card(Modifier.fillMaxWidth()){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(t("LISTEN TOGETHER"),style=MaterialTheme.typography.titleLarge,color=accent)
                    Text(state.current.track?.let{it.title+" / "+it.artist}?:"Host is idle")
                    Row(verticalAlignment=Alignment.CenterVertically){Switch(state.listening,{connect.room.setListening(it)});Spacer(Modifier.width(10.dp));Text(t("Listen with host"))}
                    Text("Network ${state.rttMs ?: 0} ms · drift ${state.driftMs?.toString()?:"—"} ms")
                    Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(t("Volume"));Slider(state.volume,{connect.room.volume(it)})};Spacer(Modifier.width(20.dp));Column(Modifier.weight(1f)){Text("Output delay correction: ${state.delayMs} ms");Slider(state.delayMs.toFloat(),{connect.room.delayMs(it.toInt())},valueRange=-1000f..1000f)}}
                    OutlinedButton(onClick={connect.room.leave();selected=emptySet()}){Text(t("Leave room"))}
                }}
                Text(t("RECEIVE / LIBRARY"),style=MaterialTheme.typography.titleLarge)
                Text(t("Choose files to copy. Existing tracks are never overwritten."))
                OutlinedTextField(search,{search=it},label={Text(t("Search shared tracks"))},modifier=Modifier.fillMaxWidth())
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    TextButton(onClick={selected=state.catalog.map{it.id}.toSet()}){Text(t("Select all"))}
                    TextButton(onClick={selected=emptySet()}){Text(t("Clear"))}
                    TextButton(onClick={connect.room.refreshCatalog()}){Text(t("Refresh"))}
                    Button(onClick={confirm=true},enabled=selected.isNotEmpty()&&!state.transfer){Text("Receive ${selected.size}")}
                }
                if(state.transfer)LinearProgressIndicator(Modifier.fillMaxWidth())
                    if(state.transferStatus.isNotBlank())Text(state.transferStatus)
            }
            items(state.catalog.filter{search.isBlank()||it.title.contains(search,true)||it.artist.contains(search,true)||it.album.contains(search,true)},key={it.id}){track->
                Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth()){
                    Checkbox(track.id in selected,{checked->selected=if(checked)selected+track.id else selected-track.id})
                    Column(Modifier.weight(1f)){Text(track.title);Text(track.artist+"  "+track.album,color=Muted)}
                    Text(track.extension.uppercase(),color=Muted)
                }
                HorizontalDivider()
            }
        }
        if(state.working)item{CircularProgressIndicator();TextButton(onClick={connect.room.leave()}){Text(t("Cancel"))}}
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Receive ${selected.size} tracks?")},text={Text(t("Audio, artwork, available lyrics and Audio DNA will be copied into your local library. Existing tracks are kept."))},confirmButton={TextButton(onClick={confirm=false;connect.room.receive(selected.toList());selected=emptySet()}){Text(t("Receive"))}},dismissButton={TextButton(onClick={confirm=false}){Text(t("Cancel"))}})
}
