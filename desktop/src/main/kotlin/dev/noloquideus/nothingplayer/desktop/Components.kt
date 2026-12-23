package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.progress.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import java.io.File
import kotlin.math.*

@Composable fun Header(title:String,subtitle:String="") {
    Column(Modifier.fillMaxWidth().padding(bottom=18.dp)){
        Text(title,fontSize=34.sp,fontWeight=FontWeight.Black,letterSpacing=(-1).sp)
        if(subtitle.isNotBlank())Text(subtitle,color=Muted,fontSize=13.sp)
    }
}
@Composable fun Action(label:String,enabled:Boolean=true,filled:Boolean=false,onClick:()->Unit){
    if(filled)Button(onClick=onClick,enabled=enabled,shape=RoundedCornerShape(8.dp),colors=ButtonDefaults.buttonColors(containerColor=LocalAccent.current),contentPadding=PaddingValues(horizontal=15.dp,vertical=7.dp)){Text(label,fontSize=12.sp,fontWeight=FontWeight.Bold)}
    else OutlinedButton(onClick=onClick,enabled=enabled,shape=RoundedCornerShape(8.dp),border=BorderStroke(1.dp,Border),contentPadding=PaddingValues(horizontal=13.dp,vertical=7.dp)){Text(label,fontSize=12.sp,color=if(enabled)Color.White else Muted)}
}
@Composable fun <T> Choice(label:String,value:T,values:List<T>,display:(T)->String={it.toString()},select:(T)->Unit){
    var open by remember{mutableStateOf(false)}
    Box{Action(label+": "+display(value)){open=true}
        DropdownMenu(open,{open=false}){values.forEach{item->DropdownMenuItem(text={Text(display(item))},onClick={open=false;select(item)})}}
    }
}
@Composable fun CardPanel(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){
    Column(modifier.clip(RoundedCornerShape(13.dp)).background(LocalPanel.current).padding(17.dp),verticalArrangement=Arrangement.spacedBy(9.dp),content=content)
}
@Composable fun Label(text:String){Text(text,fontFamily=FontFamily.Monospace,color=LocalAccent.current,fontSize=12.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)}
@Composable fun Toggle(label:String,checked:Boolean,set:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f),fontSize=13.sp);Switch(checked,set)}
}
@Composable fun Cover(track:DesktopTrack?,modifier:Modifier=Modifier){
    val picture by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null,track?.cover){
        value=withContext(Dispatchers.IO){runCatching{track?.cover?.let(::File)?.takeIf{it.isFile&&it.length()<25_000_000}?.readBytes()?.let{Image.makeFromEncoded(it).toComposeImageBitmap()}}.getOrNull()}
    }
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xff242424)),contentAlignment=Alignment.Center){
        if(picture!=null)Image(picture!!,contentDescription="Album cover",modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        else Canvas(Modifier.fillMaxSize().padding(6.dp)){
            val r=size.minDimension*.42f;drawCircle(Color(0xff333333),r);drawCircle(Color(0xff101010),r*.78f);drawCircle(Color(0xff303030),r*.5f);drawCircle(Color(0xffff2020),r*.13f)
        }
    }
}
fun time(ms:Long):String{val sec=ms.coerceAtLeast(0)/1000;return "%d:%02d".format(sec/60,sec%60)}
@Composable fun AudioCanvas(state:DesktopPlaybackState,prefs:DesktopPrefs,modifier:Modifier){
    val color=Color(prefs.accent)
    val style=runCatching{ProgressBarStyle.valueOf(prefs.progressStyle)}.getOrDefault(ProgressBarStyle.WAVEFORM)
    val reaction=runCatching{ProgressReactionMode.valueOf(prefs.reactionMode)}.getOrDefault(ProgressReactionMode.PLAYED)
    val level=remember(state.signal,style){ProgressSignal.levels(style,state.signal)}
    val ratio=if((state.track?.durationMs?:0)>0) state.positionMs.toFloat()/state.track!!.durationMs else 0f
    Canvas(modifier){
        val count=48;val played=(ratio.coerceIn(0f,1f)*count).toInt()
        for(i in 0 until count){
            val p=ProgressSignal.adjustIntensity(ProgressSignal.levelAt(reaction,level,i,count,played),prefs.reactionIntensity)
            val tint=if(i<played)color else Color(0xff424242)
            if(style==ProgressBarStyle.RADIAL){
                val angle=(2*PI*i/count-PI/2).toFloat();val center=Offset(size.width/2,size.height/2);val radius=size.minDimension*.28f
                val inner=Offset(center.x+cos(angle)*radius,center.y+sin(angle)*radius)
                val outer=Offset(center.x+cos(angle)*(radius+size.minDimension*(.05f+.20f*p)),center.y+sin(angle)*(radius+size.minDimension*(.05f+.20f*p)))
                drawLine(tint,inner,outer,strokeWidth=3.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round)
            }else{
                val x=(i+.5f)*size.width/count;val h=size.height*(if(style==ProgressBarStyle.LINE).08f else .12f+.78f*p)
                drawLine(tint,Offset(x,size.height/2-h/2),Offset(x,size.height/2+h/2),strokeWidth=(size.width/count*.45f).coerceAtLeast(2f),cap=androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
    }
}
@Composable fun TransportBar(state:DesktopPlaybackState,prefs:DesktopPrefs,player:DesktopPlayback,store:LibraryStore,open:()->Unit){
    Column(Modifier.fillMaxWidth().background(Color(0xff111111)).padding(horizontal=20.dp,vertical=8.dp)){
        val duration=state.track?.durationMs?:0L
        if(duration>0){
            var seek by remember(state.track?.id){mutableStateOf<Float?>(null)}
            Slider(value=seek?:state.positionMs.toFloat().coerceIn(0f,duration.toFloat()),onValueChange={seek=it},onValueChangeFinished={seek?.let{player.seek(it.toLong())};seek=null},valueRange=0f..duration.toFloat(),modifier=Modifier.fillMaxWidth().height(23.dp))
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Cover(state.track,Modifier.size(51.dp).clickable(onClick=open))
            Column(Modifier.weight(1f).clickable(onClick=open)){Text(state.track?.title?:"Choose a track",fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(state.track?.artist.orEmpty(),color=Muted,fontSize=12.sp,maxLines=1)}
            Text(time(state.positionMs)+" / "+time(duration),fontFamily=FontFamily.Monospace,color=Muted,fontSize=12.sp)
            Action("PREV"){player.previous()}
            Action(if(state.playing)"PAUSE" else "PLAY",filled=true){player.toggle()}
            Action("NEXT"){player.next()}
            Action("STOP"){player.stop()}
            Action(if(prefs.shuffle)"SHUFFLE ON" else "SHUFFLE"){store.prefs{it.copy(shuffle=!it.shuffle)}}
            Choice("REPEAT",prefs.repeat,listOf("Off","All","Track")){v->store.prefs{it.copy(repeat=v)}}
            Text("VOL",fontSize=11.sp,color=Muted)
            Slider(prefs.volume,{v->store.prefs{it.copy(volume=v)}},modifier=Modifier.width(105.dp))
        }
        state.error?.let{Text(it,color=Color(0xffff7070),fontSize=12.sp)}
    }
}
