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
    val idle=state.invitation==null&&!state.joined&&!state.working
    val clipboard=context.getSystemService(ClipboardManager::class.java)
    Surface(Modifier.fillMaxSize()){
        LazyColumn(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal=20.dp),
            contentPadding=PaddingValues(bottom=180.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            item{
                Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick=onBack){Text(tr("Back"))};Spacer(Modifier.weight(1f));Text("CONNECT",style=MaterialTheme.typography.headlineMedium)}
                Text(tr(state.status),style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.primary)
                if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
            }
            if(idle){
                item{
                    Text(tr("01 / HOST"),style=MaterialTheme.typography.titleLarge)
                    Text(tr("Host music on the same Wi-Fi or create a local-only hotspot. Only share audio you are allowed to share."))
                    Row(verticalAlignment=Alignment.CenterVertically){Checkbox(share,{share=it});Text(tr("Allow connected devices to receive my local library"))}
                    addresses.forEach { ip->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(address==ip,{address=ip});Text(ip)} }
                    TextButton(onClick={addresses=connectAddresses();address=addresses.firstOrNull().orEmpty()}){Text(tr("Refresh networks"))}
                    Button(onClick={connect.room.startHost(address,connect.provider(share))},enabled=address.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text(tr("Create room"))}
                    OutlinedButton(onClick={
                        if(ContextCompat.checkSelfPermission(context,Manifest.permission.NEARBY_WIFI_DEVICES)==PackageManager.PERMISSION_GRANTED)connect.hotspot.start() else permission.launch(Manifest.permission.NEARBY_WIFI_DEVICES)
                    },modifier=Modifier.fillMaxWidth(),enabled=!hotspot.running){Text(tr("Create local Wi-Fi"))}
                    if(hotspot.status.isNotBlank())Text(hotspot.status)
                    if(hotspot.running){SelectionContainer{Text("Wi-Fi: ${hotspot.ssid}\nPassword: ${hotspot.password}")};TextButton(onClick={connect.hotspot.close()}){Text(tr("Stop hotspot"))}}
                }
                item{
                    HorizontalDivider()
                    Text(tr("02 / JOIN"),style=MaterialTheme.typography.titleLarge)
                    TextButton(onClick={discover()},enabled=!scanning){Text(if(scanning)"Finding rooms…" else "Find nearby rooms")}
                    discovered.forEach{Text("Room at "+it.address+":"+it.port+" · invitation required")}
                    OutlinedTextField(invitation,{invitation=it.take(1024)},label={Text(tr("Connect invitation"))},modifier=Modifier.fillMaxWidth(),minLines=2)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        OutlinedButton(onClick={invitation=clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.take(1024).orEmpty()}){Text(tr("Paste"))}
                        OutlinedButton(onClick={camera.launch(null)}){Text(tr("Scan QR"))}
                    }
                    OutlinedButton(onClick={scan.launch("image/*")}){Text(tr("Read QR image"))}
                    Button(onClick={connect.room.join(invitation);invitation=""},enabled=invitation.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text(tr("Join room"))}
                }
            }
            state.invitation?.let{code->item{
                Text(tr("ROOM / ONLINE"),style=MaterialTheme.typography.titleLarge)
                val qr=remember(code){connectQr(code)}
                Canvas(Modifier.size(200.dp).background(Color.White)){
                    val unit=size.width/qr.size
                    qr.forEachIndexed { y,row->row.forEachIndexed{x,black->if(black)drawRect(Color.Black,Offset(x*unit,y*unit),Size(unit,unit))} }
                }
                Text(tr("Share this invitation privately. Anyone who has it can join until you end the room."))
                OutlinedButton(onClick={clipboard.setPrimaryClip(ClipData.newPlainText("Connect",code).apply{description.extras=android.os.PersistableBundle().apply{putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE,true)}})}){Text(tr("Copy invitation"))}
                Text("DEVICES / ${state.peers.size}")
                state.peers.forEach{peer->Row(verticalAlignment=Alignment.CenterVertically){Text(peer.name,Modifier.weight(1f));TextButton(onClick={connect.room.revoke(peer.id)}){Text(tr("Disconnect"))}}}
                Text(state.current.track?.title?:"Choose a song in the library",style=MaterialTheme.typography.titleMedium)
                Text(tr("Start or control music from the regular player."))
                Button(onClick={connect.room.leave();connect.hotspot.close()},modifier=Modifier.fillMaxWidth()){Text(tr("End room"))}
            }}
            if(state.joined){
                item{
                    Text(tr("LISTEN TOGETHER"),style=MaterialTheme.typography.titleLarge)
                    Text(state.current.track?.let{it.title+" / "+it.artist}?:"Host is idle")
                    Row(verticalAlignment=Alignment.CenterVertically){Switch(state.listening,{connect.room.setListening(it)});Spacer(Modifier.width(10.dp));Text(tr("Listen with host"))}
                    Text("Network ${state.rttMs ?: 0} ms · drift ${state.driftMs?.toString()?:"—"} ms")
                    Text(tr("Volume"));Slider(state.volume,{connect.room.volume(it)})
                    Text("Output delay correction: ${state.delayMs} ms");Slider(state.delayMs.toFloat(),{connect.room.delayMs(it.toInt())},valueRange=-1000f..1000f)
                    HorizontalDivider()
                    Text(tr("RECEIVE / LIBRARY"),style=MaterialTheme.typography.titleLarge)
                    Text(tr("Files are copied only when you confirm. Duplicates are skipped."))
                    OutlinedTextField(search,{search=it},label={Text(tr("Search shared tracks"))},modifier=Modifier.fillMaxWidth())
                    Row{TextButton(onClick={selected=state.catalog.map{it.id}.toSet()}){Text(tr("Select all"))};TextButton(onClick={selected=emptySet()}){Text(tr("Clear"))};TextButton(onClick={connect.room.refreshCatalog()}){Text(tr("Refresh"))}}
                    Button(onClick={confirm=true},enabled=selected.isNotEmpty()&&!state.transfer,modifier=Modifier.fillMaxWidth()){Text("Receive ${selected.size}")}
                    if(state.transfer)LinearProgressIndicator(Modifier.fillMaxWidth())
                    if(state.transferStatus.isNotBlank())Text(state.transferStatus)
                    OutlinedButton(onClick={connect.room.leave();selected=emptySet()},modifier=Modifier.fillMaxWidth()){Text(tr("Leave room"))}
                }
                items(state.catalog.filter{search.isBlank()||it.title.contains(search,true)||it.artist.contains(search,true)||it.album.contains(search,true)},key={it.id}){track->
                    Row(verticalAlignment=Alignment.CenterVertically){Checkbox(track.id in selected,{checked->selected=if(checked)selected+track.id else selected-track.id});Column(Modifier.weight(1f)){Text(track.title);Text(track.artist,style=MaterialTheme.typography.bodySmall)}}
                }
            }
            if(state.working)item{CircularProgressIndicator();TextButton(onClick={connect.room.leave()}){Text(tr("Cancel"))}}
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Receive ${selected.size} tracks?")},text={Text(tr("Audio, artwork, available lyrics and Audio DNA will be copied into your local library. Existing tracks are kept."))},confirmButton={TextButton(onClick={confirm=false;connect.room.receive(selected.toList());selected=emptySet()}){Text(tr("Receive"))}},dismissButton={TextButton(onClick={confirm=false}){Text(tr("Cancel"))}})
}
