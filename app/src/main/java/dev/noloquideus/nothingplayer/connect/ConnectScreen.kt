package dev.noloquideus.nothingplayer.connect

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.*
import dev.noloquideus.nothingplayer.settings.tr

@Composable
fun ConnectScreen(connect:AndroidConnect,onBack:()->Unit){
    val context=LocalContext.current
    val state by connect.room.state.collectAsStateWithLifecycle()
    val hotspot by connect.hotspot.state.collectAsStateWithLifecycle()
    val scope=rememberCoroutineScope()
    var addresses by remember{mutableStateOf(connectAddresses())}
    var address by remember{mutableStateOf(addresses.firstOrNull().orEmpty())}
    var invitation by remember{mutableStateOf("")}
    var share by remember{mutableStateOf(false)}
    var selected by remember{mutableStateOf(emptySet<String>())}
    var search by remember{mutableStateOf("")}
    var error by remember{mutableStateOf("")}
    var confirm by remember{mutableStateOf(false)}
    var discovered by remember{mutableStateOf(emptyList<DiscoveredConnectRoom>())}
    var scanning by remember{mutableStateOf(false)}
    fun discover(){scope.launch{scanning=true;discovered=runCatching{withContext(Dispatchers.IO){discoverConnectRooms()}}.getOrDefault(emptyList());scanning=false}}
    LaunchedEffect(Unit){discover()}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted-> if(granted)connect.hotspot.start() else error="Wi-Fi permission denied"}
    val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()){bitmap->
        if(bitmap!=null)scope.launch{
            runCatching{withContext(Dispatchers.Default){val pixels=IntArray(bitmap.width*bitmap.height);bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height); MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width,bitmap.height,pixels)))).text.also{ConnectInvite.parse(it)}}}.onSuccess{invitation=it;error=""}.onFailure{error="Cannot read Connect QR"}
        }
    }
    val scan=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null)scope.launch{
            error=""
            runCatching{withContext(Dispatchers.IO){
                val options=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                context.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,options)}
                require(options.outWidth in 1..16000&&options.outHeight in 1..16000)
                options.inSampleSize=maxOf(1,maxOf(options.outWidth,options.outHeight)/1500);options.inJustDecodeBounds=false
                val bitmap=requireNotNull(context.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,options)})
                try{val pixels=IntArray(bitmap.width*bitmap.height);bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
                    MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width,bitmap.height,pixels)))).text.also{ConnectInvite.parse(it)}
                }finally{bitmap.recycle()}
            }}.onSuccess{invitation=it}.onFailure{error="Cannot read Connect QR"}
        }
    }
    LaunchedEffect(hotspot.running){val before=addresses;delay(800);addresses=withContext(Dispatchers.IO){connectAddresses()};if(hotspot.running){address=(addresses-before.toSet()).firstOrNull()?:addresses.firstOrNull().orEmpty()}else if(address !in addresses)address=addresses.firstOrNull().orEmpty()}
    LaunchedEffect(state.joined,state.catalog){
        val available=state.catalog.map{it.id}.toSet()
        selected=if(state.joined)selected.intersect(available) else emptySet()
    }
    val idle=state.invitation==null&&!state.joined&&!state.working
    val clipboard=context.getSystemService(ClipboardManager::class.java)
    Surface(Modifier.fillMaxSize()){
        LazyColumn(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal=16.dp),
            contentPadding=PaddingValues(top=8.dp,bottom=160.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically){
                    TextButton(onClick=onBack){Text("‹  "+tr("Back"))}
                    Spacer(Modifier.weight(1f))
                    Text("LAN / TLS",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ConnectHero(tr("One room. Every device."),tr("Listen together / share files"),tr(state.status),state.joined||state.invitation!=null)
                if(error.isNotBlank()) Text(tr(error),color=MaterialTheme.colorScheme.error,modifier=Modifier.padding(top=8.dp))
            }
            if(idle){
                item {
                    ConnectCard("01",tr("Host a room"), tr("Host music on the same Wi-Fi or create a local-only hotspot. Only share audio you are allowed to share."), Modifier.fillMaxWidth()){
                        Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(12.dp)){
                            Column(Modifier.weight(1f)){
                                Text(tr("Allow library file transfers"),style=MaterialTheme.typography.titleSmall)
                                Text(tr("Allow connected devices to receive my local library"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked=share,onCheckedChange={share=it})
                        }
                        HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.35f))
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text(tr("Local network"),Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                            TextButton(onClick={scope.launch{addresses=withContext(Dispatchers.IO){connectAddresses()};address=addresses.firstOrNull().orEmpty()}}){Text(tr("Refresh"))}
                        }
                        if(addresses.isEmpty())Text(tr("No local network found"),color=MaterialTheme.colorScheme.onSurfaceVariant)
                        addresses.forEach { ip->
                            Surface(shape=androidx.compose.foundation.shape.RoundedCornerShape(12.dp), color=MaterialTheme.colorScheme.onSurface.copy(alpha=if(address==ip).09f else .035f)){
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){RadioButton(address==ip,{address=ip});Text(ip,style=MaterialTheme.typography.bodyMedium,fontFamily=androidx.compose.ui.text.font.FontFamily.Monospace)}
                            }
                        }
                        Button(onClick={connect.room.startHost(address,connect.provider(share))},enabled=address.isNotBlank(),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(tr("Create room"))}
                        OutlinedButton(onClick={
                            if(ContextCompat.checkSelfPermission(context,Manifest.permission.NEARBY_WIFI_DEVICES)==PackageManager.PERMISSION_GRANTED)connect.hotspot.start() else permission.launch(Manifest.permission.NEARBY_WIFI_DEVICES)
                        },modifier=Modifier.fillMaxWidth(),enabled=!hotspot.running){Text(tr("Create local Wi-Fi"))}
                        if(hotspot.status.isNotBlank())Text(tr(hotspot.status),style=MaterialTheme.typography.bodySmall)
                        if(hotspot.running){
                            ConnectPill(tr("Local Wi-Fi active"),true)
                            SelectionContainer{Text("Wi-Fi: ${hotspot.ssid}\n${tr("Password")}: ${hotspot.password}",fontFamily=androidx.compose.ui.text.font.FontFamily.Monospace)}
                            TextButton(onClick={connect.hotspot.close()}){Text(tr("Stop hotspot"))}
                        }
                    }
                }
                item{
                    ConnectCard("02",tr("Join a room"),tr("Connect using the invitation from another Nothing Player."),Modifier.fillMaxWidth()){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text(tr("Nearby rooms"),Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                            if(scanning)CircularProgressIndicator(Modifier.size(20.dp),strokeWidth=2.dp)
                            else TextButton(onClick={discover()}){Text(tr("Find nearby rooms"))}
                        }
                        if(discovered.isEmpty()&&!scanning)Text(tr("No rooms found yet"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        discovered.forEach{ConnectMetric(tr("Invitation required"),"${it.address}:${it.port}",Modifier.fillMaxWidth())}
                        OutlinedTextField(invitation,{invitation=it.take(1024)},label={Text(tr("Connect invitation"))},modifier=Modifier.fillMaxWidth(),minLines=2,maxLines=3)
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            OutlinedButton(onClick={invitation=clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.take(1024).orEmpty()},modifier=Modifier.weight(1f)){Text(tr("Paste"))}
                            OutlinedButton(onClick={camera.launch(null)},modifier=Modifier.weight(1f)){Text(tr("Scan QR"))}
                        }
                        OutlinedButton(onClick={scan.launch("image/*")},modifier=Modifier.fillMaxWidth()){Text(tr("Read QR image"))}
                        Button(onClick={connect.room.join(invitation);invitation=""},enabled=invitation.isNotBlank(),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(tr("Join room"))}
                    }
                }
            }
            state.invitation?.let{code->
                item {
                    ConnectCard("01",tr("Room invitation"),tr("Share this invitation privately. Anyone who has it can join until you end the room."),Modifier.fillMaxWidth()){
                        val qr=remember(code){connectQr(code)}
                        Canvas(Modifier.align(Alignment.CenterHorizontally).size(208.dp).background(Color.White,androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).padding(8.dp)){
                            val unit=size.width/qr.size
                            qr.forEachIndexed { y,row->row.forEachIndexed{x,black->if(black)drawRect(Color.Black,Offset(x*unit,y*unit),Size(unit,unit))} }
                        }
                        OutlinedButton(onClick={clipboard.setPrimaryClip(ClipData.newPlainText("Connect",code).apply{description.extras=android.os.PersistableBundle().apply{putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE,true)}})},modifier=Modifier.fillMaxWidth()){Text(tr("Copy invitation"))}
                    }
                }
                item {
                    ConnectCard("02",tr("Connected devices"),modifier=Modifier.fillMaxWidth()){
                        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                            ConnectMetric(tr("Devices"),state.peers.size.toString(),Modifier.weight(1f))
                            ConnectMetric(tr("Room status"),tr("Hosting"),Modifier.weight(1f))
                        }
                        if(state.peers.isEmpty())Text(tr("Waiting for another device"),color=MaterialTheme.colorScheme.onSurfaceVariant)
                        state.peers.forEach{peer->
                            HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.3f))
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                ConnectPill(tr("Online"),true)
                                Text(peer.name,Modifier.weight(1f),maxLines=2)
                                TextButton(onClick={connect.room.revoke(peer.id)}){Text(tr("Disconnect"))}
                            }
                        }
                    }
                }
                item {
                    ConnectCard("03",tr("Room playback"),tr("Start or control music from the regular player."),Modifier.fillMaxWidth()){
                        ConnectNowPlaying(state.current,tr("Choose a song in the library"),tr("Playing"),tr("Paused"))
                        OutlinedButton(onClick={connect.room.leave();connect.hotspot.close()},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.outlinedButtonColors(contentColor=MaterialTheme.colorScheme.error)){Text(tr("End room"))}
                    }
                }
            }
            if(state.joined){
                item {
                    ConnectCard("01",tr("LISTEN TOGETHER"),modifier=Modifier.fillMaxWidth()){
                        ConnectNowPlaying(state.current,tr("Host is idle"),tr("Playing"),tr("Paused"))
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f)){
                                Text(tr("Listen with host"),style=MaterialTheme.typography.titleSmall)
                                Text(tr("Play in sync with the room"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(state.listening,{connect.room.setListening(it)})
                        }
                        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                            ConnectMetric(tr("Network latency"),state.rttMs?.let{"$it ms"}?:"—",Modifier.weight(1f))
                            ConnectMetric(tr("Playback drift"),state.driftMs?.let{"$it ms"}?:"—",Modifier.weight(1f))
                        }
                        Row { Text(tr("Volume"),Modifier.weight(1f));Text("${(state.volume*100).toInt()}%") }
                        Slider(state.volume,{connect.room.volume(it)})
                        Row { Text(tr("Output delay correction"),Modifier.weight(1f));Text("${state.delayMs} ms") }
                        Slider(state.delayMs.toFloat(),{connect.room.delayMs(it.toInt())},valueRange=-1000f..1000f)
                        TextButton(onClick={connect.room.delayMs(0)}){Text(tr("Reset delay"))}
                        OutlinedButton(onClick={connect.room.leave();selected=emptySet()},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.outlinedButtonColors(contentColor=MaterialTheme.colorScheme.error)){Text(tr("Leave room"))}
                    }
                }
                item {
                    ConnectCard("02",tr("RECEIVE / LIBRARY"),tr("Files are copied only when you confirm. Duplicates are skipped."),Modifier.fillMaxWidth()){
                        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                            ConnectMetric(tr("Shared tracks"),state.catalog.size.toString(),Modifier.weight(1f))
                            ConnectMetric(tr("Selected"),selected.size.toString(),Modifier.weight(1f))
                        }
                        OutlinedTextField(search,{search=it},label={Text(tr("Search shared tracks"))},modifier=Modifier.fillMaxWidth(),singleLine=true)
                        Row(horizontalArrangement=Arrangement.SpaceBetween,modifier=Modifier.fillMaxWidth()){
                            TextButton(onClick={selected=state.catalog.map{it.id}.toSet()}){Text(tr("Select all"))}
                            TextButton(onClick={selected=emptySet()}){Text(tr("Clear"))}
                            TextButton(onClick={connect.room.refreshCatalog()}){Text(tr("Refresh"))}
                        }
                        Button(onClick={confirm=true},enabled=selected.isNotEmpty()&&!state.transfer,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(tr("Receive")+" · ${selected.size}")}
                        if(state.transfer)LinearProgressIndicator(Modifier.fillMaxWidth())
                        if(state.transferStatus.isNotBlank())ConnectPill(state.transferStatus,state.transfer)
                        if(state.catalog.isEmpty())Text(tr("No shared tracks"),color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(state.catalog.filter{search.isBlank()||it.title.contains(search,true)||it.artist.contains(search,true)||it.album.contains(search,true)},key={it.id}){track->
                    ConnectTrackTile(track.title,listOf(track.artist,track.album).filter{it.isNotBlank()}.joinToString(" · "),track.extension,track.durationMs,track.id in selected){checked->
                        selected=if(checked)selected+track.id else selected-track.id
                    }
                }
            }
            if(state.working)item{
                ConnectCard("…",tr(state.status),tr("Connecting devices over your local network"),Modifier.fillMaxWidth()){
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    OutlinedButton(onClick={connect.room.leave()},modifier=Modifier.fillMaxWidth()){Text(tr("Cancel"))}
                }
            }
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(tr("Receive tracks")+" · ${selected.size}")},text={Text(tr("Audio, artwork, available lyrics and Audio DNA will be copied into your local library. Existing tracks are kept."))},confirmButton={TextButton(onClick={confirm=false;connect.room.receive(selected.toList());selected=emptySet()}){Text(tr("Receive"))}},dismissButton={TextButton(onClick={confirm=false}){Text(tr("Cancel"))}})
}
