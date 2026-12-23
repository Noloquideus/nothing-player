package dev.noloquideus.nothingplayer.desktop
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.skia.Image
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

fun cropArtwork(source:File,zoom:Float,cx:Float,cy:Float,store:LibraryStore):File {
    require(source.isFile&&source.length()<25_000_000)
    val image=ImageIO.read(source)?:run {
        val converted=File.createTempFile("nothing-crop-",".png")
        try{DesktopRuntime.run("ffmpeg",listOf("-nostdin","-v","error","-y","-i",source.absolutePath,"-frames:v","1","-vf","scale=2048:2048:force_original_aspect_ratio=decrease",converted.absolutePath));ImageIO.read(converted)?:error("Image unsupported")}finally{converted.delete()}
    }
    require(image.width.toLong()*image.height<=100_000_000)
    val size=(minOf(image.width,image.height)/zoom.coerceIn(1f,4f)).toInt().coerceAtLeast(1)
    val x=((image.width-size)*cx.coerceIn(0f,1f)).toInt();val y=((image.height-size)*cy.coerceIn(0f,1f)).toInt()
    val result=BufferedImage(900,900,BufferedImage.TYPE_INT_RGB)
    val g=result.createGraphics();g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);g.drawImage(image,0,0,900,900,x,y,x+size,y+size,null);g.dispose()
    val out=File(store.covers,"crop-"+UUID.randomUUID()+".jpg");require(ImageIO.write(result,"jpg",out));return out
}
@Composable fun ArtworkCropDialog(store:LibraryStore,initial:String?,work:Work,apply:(String?)->Unit,close:()->Unit){
    var source by remember{mutableStateOf(initial)}
    var zoom by remember{mutableStateOf(1f)}
    var x by remember{mutableStateOf(.5f)}
    var y by remember{mutableStateOf(.5f)}
    val preview by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null,source){
        value=withContext(Dispatchers.IO){runCatching{source?.let(::File)?.takeIf{it.isFile&&it.length()<25_000_000}?.readBytes()?.let{Image.makeFromEncoded(it).toComposeImageBitmap()}}.getOrNull()}
    }
    AlertDialog(onDismissRequest=close,title={Text("Artwork crop")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Box(Modifier.fillMaxWidth().height(180.dp).background(LocalPanel.current),contentAlignment=Alignment.Center){preview?.let{Image(it,contentDescription="Original artwork",modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit)}}
        Text("Crop position and zoom. The source image remains unchanged.",color=Muted,fontSize=12.sp)
        ValueSlider("Zoom",zoom,1f..4f){zoom=it};ValueSlider("Horizontal",x,0f..1f){x=it};ValueSlider("Vertical",y,0f..1f){y=it}
        Action("SELECT IMAGE"){chooseFiles(extensions=arrayOf("jpg","jpeg","png","webp")){source=it.first().absolutePath}}
        Action("REMOVE ARTWORK"){apply(null)}
    }},confirmButton={TextButton(enabled=source!=null,onClick={val selected=source?:return@TextButton;work("Cropping artwork..."){val f=cropArtwork(File(selected),zoom,x,y,store);apply(f.absolutePath);"Artwork cropped"}}){Text("Save")}},dismissButton={TextButton(onClick=close){Text("Cancel")}})
}
@Composable fun PlaylistEditor(playlist:DesktopPlaylist,library:DesktopLibrary,store:LibraryStore,work:Work,close:()->Unit){
    var name by remember(playlist.id){mutableStateOf(playlist.name)}
    var order by remember(playlist.id){mutableStateOf(playlist.tracks)}
    var covers by remember(playlist.id){mutableStateOf(playlist.cover)}
    var overrides by remember(playlist.id){mutableStateOf(playlist.overrides)}
    var selected by remember{mutableStateOf("")}
    var remove by remember{mutableStateOf(false)}
    var crop by remember{mutableStateOf(false)}
    AlertDialog(onDismissRequest=close,title={Text("Playlist editor")},text={Column(Modifier.heightIn(max=550.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedTextField(name,{name=it},label={Text("Playlist name")},singleLine=true)
        Row(verticalAlignment=Alignment.CenterVertically){Cover(DesktopTrack("playlist","","",cover=covers),Modifier.size(64.dp));Spacer(Modifier.width(8.dp));Action("EDIT COVER"){crop=true}}
        Choice("Add track","Choose",listOf("Choose")+library.tracks.filter{it.id !in order}.map{it.id},{id->library.tracks.firstOrNull{it.id==id}?.title?:id}){if(it!="Choose")order=order+it}
        order.forEachIndexed{i,id->val track=library.tracks.firstOrNull{it.id==id}
            if(track!=null)Row(Modifier.fillMaxWidth().background(LocalPanel.current).padding(6.dp),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text(track.title,fontSize=13.sp);if(overrides[id]!=null)Text("Playlist effects",color=Muted,fontSize=11.sp)}
                Action("UP",enabled=i>0){order=order.toMutableList().apply{add(i-1,removeAt(i))}}
                Action("DOWN",enabled=i<order.lastIndex){order=order.toMutableList().apply{add(i+1,removeAt(i))}}
                Action("FX"){selected=id}
                Action("X"){order=order.filterNot{it==id};overrides=overrides-id}
            }
        }
        Action("DELETE PLAYLIST"){remove=true}
    }},confirmButton={TextButton(enabled=name.isNotBlank(),onClick={store.update{lib->lib.copy(playlists=lib.playlists.map{if(it.id==playlist.id)it.copy(name=name.trim(),tracks=order,cover=covers,overrides=overrides)else it})};close()}){Text("Save")}},dismissButton={TextButton(onClick=close){Text("Cancel")}})
    if(crop)ArtworkCropDialog(store,covers,work,{covers=it;crop=false},{crop=false})
    if(remove)AlertDialog(onDismissRequest={remove=false},title={Text("Delete playlist?")},text={Text("Tracks and audio files are not deleted.")},confirmButton={TextButton(onClick={store.update{it.copy(playlists=it.playlists.filterNot{p->p.id==playlist.id})};close()}){Text("Delete")}},dismissButton={TextButton(onClick={remove=false}){Text("Cancel")}})
    if(selected.isNotBlank()){
        val fx=overrides[selected]?:PlaylistOverride();fun update(next:PlaylistOverride){overrides=overrides+(selected to next)}
        AlertDialog(onDismissRequest={selected=""},title={Text("Playlist track effects")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Toggle("Use current EQ",fx.eq!=null){update(fx.copy(eq=library.prefs.eq.takeIf{_->it}))}
            Toggle("Override crossfade",fx.crossfadeMs!=null){update(fx.copy(crossfadeMs=library.prefs.crossfadeMs.takeIf{_->it}))}
            fx.crossfadeMs?.let{ms->ValueSlider("Crossfade seconds",ms/1000f,0f..12f){update(fx.copy(crossfadeMs=(it*1000).toLong()))}}
            Choice("Progress",fx.progress?:"Global",listOf("Global")+dev.noloquideus.nothingplayer.progress.ProgressBarStyle.entries.map{it.name}){update(fx.copy(progress=it.takeUnless{v->v=="Global"}))}
            Choice("Glyph",fx.glyphMode?:"Global",listOf("Global")+dev.noloquideus.nothingplayer.glyph.GlyphMode.entries.map{it.name}){update(fx.copy(glyphMode=it.takeUnless{v->v=="Global"}))}
            Action("RESET OVERRIDES"){overrides=overrides-selected}
        }},confirmButton={TextButton(onClick={selected=""}){Text("Done")}})
    }
}
