package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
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
    val design=LocalDesign.current
    Column(Modifier.fillMaxWidth().padding(bottom=18.dp)){
        Text(t(design.headers[LocalPage.current]?.ifBlank{title}?:title),fontSize=(34*design.headingScale).sp,fontFamily=design.fontFamily(),fontWeight=FontWeight.Black,letterSpacing=(-1).sp)
        if(subtitle.isNotBlank())Text(subtitle,color=Muted,fontSize=13.sp)
    }
}
@Composable fun Action(label:String,enabled:Boolean=true,filled:Boolean=false,onClick:()->Unit){
    val interaction=remember{MutableInteractionSource()}
    val pressed by interaction.collectIsPressedAsState()
    val motion=LocalMotionSettings.current
    val scale by animateFloatAsState(if(pressed&&motion.enabled(MotionEffect.TILE_PRESS)).96f else 1f,motion.tween(MotionEffect.TILE_PRESS),label="press")
    val tint by animateColorAsState(if(pressed&&motion.enabled(MotionEffect.TILE_COLOR))LocalAccent.current.copy(alpha=.65f) else LocalAccent.current,motion.tween(MotionEffect.TILE_COLOR),label="tint")
    val modifier=Modifier.graphicsLayer{scaleX=scale;scaleY=scale}
    val design=LocalDesign.current
    if(filled)Button(onClick=onClick,modifier=modifier,interactionSource=interaction,enabled=enabled,shape=RoundedCornerShape(8.dp),colors=ButtonDefaults.buttonColors(containerColor=tint,contentColor=readable(tint)),contentPadding=PaddingValues(horizontal=15.dp,vertical=7.dp)){Text(t(label),fontSize=(12*design.bodyScale).sp,fontWeight=FontWeight.Bold)}
    else OutlinedButton(onClick=onClick,modifier=modifier,interactionSource=interaction,enabled=enabled,shape=RoundedCornerShape(8.dp),border=BorderStroke(1.dp,Color(design.border)),contentPadding=PaddingValues(horizontal=13.dp,vertical=7.dp)){Text(t(label),fontSize=(12*design.bodyScale).sp,color=if(enabled)Color(design.text) else Color(design.muted))}
}
@Composable fun <T> Choice(label:String,value:T,values:List<T>,display:(T)->String={it.toString()},select:(T)->Unit){
    var open by remember{mutableStateOf(false)}
    Box{Action(t(label)+": "+t(display(value))){open=true}
        DropdownMenu(open,{open=false}){values.forEach{item->DropdownMenuItem(text={Text(t(display(item)))},onClick={open=false;select(item)})}}
    }
}
@Composable fun CardPanel(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){
    val design=LocalDesign.current
    Column(modifier.clip(RoundedCornerShape(design.radius.dp)).background(LocalPanel.current.copy(alpha=design.alpha.coerceIn(.15f,1f))).padding(design.padding.dp),verticalArrangement=Arrangement.spacedBy(design.spacing.dp),content=content)
}
@Composable fun Label(text:String){Text(t(text),fontFamily=FontFamily.Monospace,color=LocalAccent.current,fontSize=12.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)}
@Composable fun Toggle(label:String,checked:Boolean,set:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(t(label),Modifier.weight(1f),fontSize=13.sp);val motion=LocalMotionSettings.current
        val on by animateColorAsState(if(checked)LocalAccent.current else Color(LocalDesign.current.border),motion.tween(MotionEffect.SWITCH))
        Switch(checked,set,colors=SwitchDefaults.colors(checkedTrackColor=on,uncheckedTrackColor=on))}
}
@Composable fun Cover(track:DesktopTrack?,modifier:Modifier=Modifier){
    val picture by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null,track?.cover){
        value=withContext(Dispatchers.IO){runCatching{track?.cover?.let(::File)?.takeIf{it.isFile&&it.length()<25_000_000}?.readBytes()?.let{Image.makeFromEncoded(it).toComposeImageBitmap()}}.getOrNull()}
    }
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xff242424)),contentAlignment=Alignment.Center){
        Crossfade(picture,animationSpec=LocalMotionSettings.current.tween(MotionEffect.ARTWORK),label="artwork"){bitmap->
        if(bitmap!=null)Image(bitmap,contentDescription="Album cover",modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        else Canvas(Modifier.fillMaxSize().padding(6.dp)){
            val r=size.minDimension*.42f;drawCircle(Color(0xff333333),r);drawCircle(Color(0xff101010),r*.78f);drawCircle(Color(0xff303030),r*.5f);drawCircle(Color(0xffff2020),r*.13f)
        }
        }
    }
}
fun time(ms:Long):String{val sec=ms.coerceAtLeast(0)/1000;return "%d:%02d".format(sec/60,sec%60)}
@Composable fun AudioCanvas(state:DesktopPlaybackState,prefs:DesktopPrefs,modifier:Modifier,onSeek:((Long)->Unit)?=null){
    val color=Color(prefs.progressColor)
    val style=runCatching{ProgressBarStyle.valueOf(state.track?.progressOverride?:prefs.progressStyle)}.getOrDefault(ProgressBarStyle.WAVEFORM)
    val segment=runCatching{ProgressSegmentStyle.valueOf(prefs.progressSegment)}.getOrDefault(ProgressSegmentStyle.DOT)
    val reaction=runCatching{ProgressReactionMode.valueOf(prefs.reactionMode)}.getOrDefault(ProgressReactionMode.PLAYED)
    val level=remember(state.signal,style){ProgressSignal.levels(style,state.signal)}
    val duration=state.track?.durationMs?:0L
    val ratio=if(duration>0)state.positionMs.toFloat()/duration else 0f
    var drag by remember(state.track?.id){mutableStateOf<Float?>(null)}
    fun localRatio(p:Offset,w:Float,h:Float):Float{
        if(style!=ProgressBarStyle.RADIAL)return (p.x/w).coerceIn(0f,1f)
        val a=atan2(p.y-h/2,p.x-w/2)+PI.toFloat()/2
        return (((a+2*PI.toFloat())%(2*PI.toFloat()))/(2*PI.toFloat())).coerceIn(0f,1f)
    }
    val gesture=if(onSeek!=null&&duration>0)Modifier.pointerInput(duration,style){
        detectTapGestures{p->onSeek((localRatio(p,size.width.toFloat(),size.height.toFloat())*duration).toLong())}
    }.pointerInput(duration,style){
        detectDragGestures(onDragStart={drag=localRatio(it,size.width.toFloat(),size.height.toFloat())},onDragEnd={drag?.let{onSeek((it*duration).toLong())};drag=null},onDragCancel={drag=null}){c,_->drag=localRatio(c.position,size.width.toFloat(),size.height.toFloat());c.consume()}
    } else Modifier
    Canvas(modifier.then(gesture)){
        val value=(drag?:ratio).coerceIn(0f,1f)
        val count=48;val played=(value*count).toInt()
        val off=Color(0xff424242)
        if(style==ProgressBarStyle.LINE||style==ProgressBarStyle.RECTANGLE){
            val h=if(style==ProgressBarStyle.LINE)5.dp.toPx() else size.height*.28f
            val top=(size.height-h)/2
            drawRoundRect(off,Offset(0f,top),Size(size.width,h),CornerRadius(if(style==ProgressBarStyle.LINE)h/2 else 1.dp.toPx()))
            if(style==ProgressBarStyle.LINE)drawRoundRect(color,Offset(0f,top),Size(size.width*value,h),CornerRadius(h/2))
            else for(i in 0 until count){val x=size.width*i/count;drawRect(if(i<played)color else off,Offset(x,top),Size((size.width/count-2.dp.toPx()).coerceAtLeast(1f),h))}
        }else for(i in 0 until count){
            val p=ProgressSignal.adjustIntensity(ProgressSignal.levelAt(reaction,level,i,count,played),prefs.reactionIntensity)
            val tint=if(i<played)color else off
            val width=(size.width/count*.5f).coerceAtLeast(2.dp.toPx())
            if(style==ProgressBarStyle.RADIAL){
                val angle=(2*PI*i/count-PI/2).toFloat();val center=Offset(size.width/2,size.height/2);val radius=size.minDimension*.28f
                val inner=Offset(center.x+cos(angle)*radius,center.y+sin(angle)*radius)
                val outer=Offset(center.x+cos(angle)*(radius+size.minDimension*(.05f+.20f*p)),center.y+sin(angle)*(radius+size.minDimension*(.05f+.20f*p)))
                when(segment){ProgressSegmentStyle.DOT->drawCircle(tint,(2.dp.toPx()+p*2.dp.toPx()),outer);ProgressSegmentStyle.SQUARE->drawRect(tint,outer-Offset(2.dp.toPx(),2.dp.toPx()),Size(4.dp.toPx(),4.dp.toPx()));else->drawLine(tint,inner,outer,strokeWidth=3.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round)}
            }else{
                val x=(i+.5f)*size.width/count;val h=size.height*(.16f+.84f*p)
                val low=if(style==ProgressBarStyle.EQUALIZER)size.height else size.height/2+h/2
                val high=low-h
                when(segment){
                    ProgressSegmentStyle.FULL->drawLine(tint,Offset(x,high),Offset(x,low),strokeWidth=width,cap=androidx.compose.ui.graphics.StrokeCap.Round)
                    ProgressSegmentStyle.DOT,ProgressSegmentStyle.SQUARE->{
                        val spacing=(width*1.35f).coerceAtLeast(3.dp.toPx());val dots=(h/spacing).toInt().coerceAtLeast(1)
                        for(j in 0 until dots){val y=if(style==ProgressBarStyle.EQUALIZER)low-j*spacing-width/2 else (high+low)/2+(j-(dots-1)/2f)*spacing
                            if(segment==ProgressSegmentStyle.DOT)drawCircle(tint,width/2,Offset(x,y))else drawRect(tint,Offset(x-width/2,y-width/2),Size(width,width))}
                    }
                }
            }
        }
    }
}
@Composable fun LiveCoverOverlay(state:DesktopPlaybackState,prefs:DesktopPrefs,modifier:Modifier=Modifier){
    if(!prefs.liveCover||!prefs.coverLighting||!state.playing)return
    val style=if(prefs.syncCover&&(prefs.reactionMode=="OFF"||prefs.progressStyle in listOf("LINE","RECTANGLE")))"OFF" else prefs.liveCoverStyle
    val sensitivity=if(prefs.syncCover)prefs.reactionIntensity else prefs.liveCoverSensitivity
    val color=Color(if(prefs.syncCover)prefs.progressColor else prefs.liveCoverColor)
    val bands=state.signal.coverBands
    val bass=(bands.bass*sensitivity).coerceIn(0f,1f);val voice=(bands.presence*sensitivity).coerceIn(0f,1f);val beat=(bands.percussion*sensitivity).coerceIn(0f,1f)
    if(style=="OFF")return
    Canvas(modifier){
        val r=size.minDimension/2
        when(style){
            "MATRIX"->{val cell=size.minDimension/13f;for(y in 0..12)for(x in 0..12){val v=state.signal.spectrum.getOrElse((x+y*3)%48){0f};if(v>.2f)drawCircle(color.copy(alpha=(v*.3f*sensitivity).coerceIn(0f,.65f)),cell*.3f,Offset((x+.5f)*size.width/13f,(y+.5f)*size.height/13f))}}
            "HALO"->{drawCircle(color.copy(alpha=bass*.28f),r*(.78f+bass*.18f),style=androidx.compose.ui.graphics.drawscope.Stroke((4+beat*20).dp.toPx()));drawCircle(Color.White.copy(alpha=voice*.13f),r*.6f,style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))}
            else->{drawRoundRect(color.copy(alpha=(.05f+bass*.42f)),cornerRadius=CornerRadius(8.dp.toPx()),style=androidx.compose.ui.graphics.drawscope.Stroke((2+beat*12).dp.toPx()))}
        }
    }
}
@Composable fun TransportBar(state:DesktopPlaybackState,prefs:DesktopPrefs,player:DesktopPlayback,store:LibraryStore,open:()->Unit){
    Column(Modifier.fillMaxWidth().background(Color(LocalDesign.current.dockColor).copy(alpha=LocalDesign.current.dockAlpha),RoundedCornerShape(LocalDesign.current.dockRadius.dp)).padding(horizontal=20.dp,vertical=8.dp)){
        val duration=state.track?.durationMs?:0L
        if(duration>0)AudioCanvas(state,prefs,Modifier.fillMaxWidth().height(if(prefs.progressStyle=="RADIAL")50.dp else 30.dp),player::seek)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Cover(state.track,Modifier.size(51.dp).clickable(onClick=open))
            Column(Modifier.weight(1f).clickable(onClick=open)){
                Crossfade(state.track?.id,animationSpec=LocalMotionSettings.current.tween(MotionEffect.TRACK_METADATA),label="track metadata"){id->Column{Text(state.track?.title?:t("Choose a track"),fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis);Text(state.track?.artist.orEmpty(),color=Muted,fontSize=12.sp,maxLines=1)}}
            }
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
