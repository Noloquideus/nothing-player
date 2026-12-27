package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
            Box(Modifier.size(8.dp).background(LocalAccent.current,RoundedCornerShape(50)))
            Text(t(design.headers[LocalPage.current]?.ifBlank{title}?:title),fontSize=(30*design.headingScale).sp,fontFamily=design.fontFamily(),fontWeight=FontWeight.Black,letterSpacing=(-.5f).sp,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        if(subtitle.isNotBlank())Text(subtitle,color=Color(design.muted),fontSize=(12*design.bodyScale).sp,modifier=Modifier.padding(start=17.dp,top=3.dp))
    }
}
@Composable fun Action(label:String,enabled:Boolean=true,filled:Boolean=false,onClick:()->Unit){
    val interaction=remember{MutableInteractionSource()}
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val motion=LocalMotionSettings.current
    val scale by animateFloatAsState(if(pressed&&motion.enabled(MotionEffect.TILE_PRESS)).96f else 1f,motion.tween(MotionEffect.TILE_PRESS),label="press")
    val tint by animateColorAsState(if(pressed&&motion.enabled(MotionEffect.TILE_COLOR))LocalAccent.current.copy(alpha=.65f) else if(hovered)androidx.compose.ui.graphics.lerp(LocalAccent.current,Color.White,.12f) else LocalAccent.current,motion.tween(MotionEffect.TILE_COLOR),label="tint")
    val modifier=Modifier.graphicsLayer{scaleX=scale;scaleY=scale}
    val design=LocalDesign.current
    if(filled)Button(onClick=onClick,modifier=modifier,interactionSource=interaction,enabled=enabled,shape=RoundedCornerShape(8.dp),colors=ButtonDefaults.buttonColors(containerColor=tint,contentColor=readable(tint)),contentPadding=PaddingValues(horizontal=15.dp,vertical=7.dp)){Text(t(label),fontSize=(12*design.bodyScale).sp,fontWeight=FontWeight.Bold)}
    else {
        val outline by animateColorAsState(if(hovered&&enabled)LocalAccent.current.copy(alpha=.65f) else Color(design.border),motion.tween(MotionEffect.TILE_COLOR),label="outline")
        val fill by animateColorAsState(if(hovered&&enabled)LocalAccent.current.copy(alpha=.08f) else Color.Transparent,motion.tween(MotionEffect.TILE_COLOR),label="button fill")
        OutlinedButton(onClick=onClick,modifier=modifier,interactionSource=interaction,enabled=enabled,shape=RoundedCornerShape(8.dp),border=BorderStroke(1.dp,outline),colors=ButtonDefaults.outlinedButtonColors(containerColor=fill),contentPadding=PaddingValues(horizontal=13.dp,vertical=7.dp)){Text(t(label),fontSize=(12*design.bodyScale).sp,color=if(enabled)Color(design.text) else Color(design.muted))}
    }
}
@Composable fun <T> Choice(label:String,value:T,values:List<T>,display:(T)->String={it.toString()},select:(T)->Unit){
    var open by remember{mutableStateOf(false)}
    Box{Action(t(label)+": "+t(display(value))){open=true}
        DropdownMenu(open,{open=false},modifier=Modifier.heightIn(max=340.dp)){values.forEach{item->DropdownMenuItem(text={Text(t(display(item)))},onClick={open=false;select(item)})}}
    }
}
@Composable fun CardPanel(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){
    val design=LocalDesign.current
    Column(modifier.clip(RoundedCornerShape(design.radius.dp)).background(LocalPanel.current.copy(alpha=design.alpha.coerceIn(.15f,1f)))
        .border(1.dp,Color(design.border).copy(alpha=.72f),RoundedCornerShape(design.radius.dp)).padding(design.padding.dp),verticalArrangement=Arrangement.spacedBy(design.spacing.dp),content=content)
}
@Composable fun Label(text:String){Text(t(text),fontFamily=FontFamily.Monospace,color=LocalAccent.current,fontSize=12.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)}
@Composable fun Toggle(label:String,checked:Boolean,set:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(t(label),Modifier.weight(1f),fontSize=13.sp);val motion=LocalMotionSettings.current
        val on by animateColorAsState(if(checked)LocalAccent.current else Color(LocalDesign.current.border),motion.tween(MotionEffect.SWITCH))
        Switch(checked,set,colors=SwitchDefaults.colors(checkedTrackColor=on,uncheckedTrackColor=on))}
}
private object DesktopCoverCache {
    private data class Key(val path:String,val modified:Long,val length:Long)
    private val cache=LinkedHashMap<Key,androidx.compose.ui.graphics.ImageBitmap>(32,.75f,true)
    private var bytes=0L
    private const val budget=48L*1024*1024
    fun load(path:String?):androidx.compose.ui.graphics.ImageBitmap? {
        val file=path?.let(::File)?.takeIf{it.isFile&&it.length()<25_000_000}?:return null
        val key=Key(file.absolutePath,file.lastModified(),file.length())
        synchronized(cache){cache[key]?.let{return it}}
        val bitmap=runCatching{Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap()}.getOrNull()?:return null
        val size=bitmap.width.toLong()*bitmap.height*4
        if(size>budget/2)return bitmap
        synchronized(cache){
            cache[key]?.let{return it}
            cache[key]=bitmap;bytes+=size
            while(bytes>budget&&cache.isNotEmpty()){
                val old=cache.remove(cache.keys.first())?:break
                bytes-=old.width.toLong()*old.height*4
            }
        }
        return bitmap
    }
}
@Composable fun Cover(track:DesktopTrack?,modifier:Modifier=Modifier){
    val picture by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null,track?.cover){
        value=withContext(Dispatchers.IO){DesktopCoverCache.load(track?.cover)}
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
internal fun effectiveProgressStyle(state:DesktopPlaybackState,prefs:DesktopPrefs):ProgressBarStyle =
    runCatching{ProgressBarStyle.valueOf(state.track?.progressOverride?:prefs.progressStyle)}.getOrDefault(ProgressBarStyle.WAVEFORM)
@Composable fun AudioCanvas(state:DesktopPlaybackState,prefs:DesktopPrefs,modifier:Modifier,onSeek:((Long)->Unit)?=null){
    val color=Color(prefs.progressColor)
    val style=effectiveProgressStyle(state,prefs)
    val segment=runCatching{ProgressSegmentStyle.valueOf(prefs.progressSegment)}.getOrDefault(ProgressSegmentStyle.DOT)
    val reaction=runCatching{ProgressReactionMode.valueOf(prefs.reactionMode)}.getOrDefault(ProgressReactionMode.PLAYED)
    val targetLevels=remember(state.signal,style,state.playing){ProgressSignal.levels(style,if(state.playing)state.signal else state.signal.copy(spectrum=emptyList(),waveform=emptyList()))}
    val motion=LocalMotionSettings.current
    var level by remember(style,state.track?.id){mutableStateOf(targetLevels)}
    // Animate the visual amplitudes only: the playback clock and seek target
    // remain exact and never lag behind the real audio timeline.
    LaunchedEffect(targetLevels,motion.enabled(MotionEffect.PLAYER_PROGRESS),motion.duration(MotionEffect.PLAYER_PROGRESS)){
        if(!motion.enabled(MotionEffect.PLAYER_PROGRESS)||level.size!=targetLevels.size||style in listOf(ProgressBarStyle.LINE,ProgressBarStyle.RECTANGLE))level=targetLevels
        else{
            val from=level.copyOf()
            animate(0f,1f,animationSpec=motion.tween(MotionEffect.PLAYER_PROGRESS)){fraction,_->
                level=FloatArray(targetLevels.size){i->from[i]+(targetLevels[i]-from[i])*fraction}
            }
        }
    }
    val duration=state.track?.durationMs?:0L
    val ratio=if(duration>0)state.positionMs.toFloat()/duration else 0f
    var drag by remember(state.track?.id){mutableStateOf<Float?>(null)}
    val latestSeek by rememberUpdatedState(onSeek)
    fun localRatio(p:Offset,w:Float,h:Float):Float{
        if(w<=0f||h<=0f)return 0f
        if(style!=ProgressBarStyle.RADIAL)return (p.x/w).coerceIn(0f,1f)
        val a=atan2(p.y-h/2,p.x-w/2)+PI.toFloat()/2
        return (((a+2*PI.toFloat())%(2*PI.toFloat()))/(2*PI.toFloat())).coerceIn(0f,1f)
    }
    val gesture=if(onSeek!=null&&duration>0&&state.track?.radio!=true)Modifier.pointerInput(state.track?.id,duration,style){
        detectTapGestures{p->latestSeek?.invoke((localRatio(p,size.width.toFloat(),size.height.toFloat())*duration).toLong())}
    }.pointerInput(state.track?.id,duration,style){
        detectDragGestures(onDragStart={drag=localRatio(it,size.width.toFloat(),size.height.toFloat())},onDragEnd={drag?.let{latestSeek?.invoke((it*duration).toLong())};drag=null},onDragCancel={drag=null}){c,_->drag=localRatio(c.position,size.width.toFloat(),size.height.toFloat());c.consume()}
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
    val style=if(prefs.syncCover&&(prefs.reactionMode=="OFF"||prefs.progressStyle in listOf("LINE","RECTANGLE")))"OFF" else prefs.liveCoverStyle
    val sensitivity=if(prefs.syncCover)prefs.reactionIntensity else prefs.liveCoverSensitivity
    val color=Color(if(prefs.syncCover)prefs.progressColor else prefs.liveCoverColor)
    val bands=state.signal.coverBands
    val motion=LocalMotionSettings.current
    val visible by animateFloatAsState(if(prefs.liveCover&&prefs.coverLighting&&state.playing&&style!="OFF")1f else 0f,motion.tween(MotionEffect.LIVE_COVER),label="cover reveal")
    val bass by animateFloatAsState((bands.bass*sensitivity).coerceIn(0f,1f),motion.tween(MotionEffect.PLAYER_PROGRESS),label="cover bass")
    val voice by animateFloatAsState((bands.presence*sensitivity).coerceIn(0f,1f),motion.tween(MotionEffect.PLAYER_PROGRESS),label="cover voice")
    val beat by animateFloatAsState((bands.percussion*sensitivity).coerceIn(0f,1f),motion.tween(MotionEffect.PLAYER_PROGRESS),label="cover beat")
    if(style=="OFF"||visible<=0f)return
    Canvas(modifier){
        val r=size.minDimension/2
        when(style){
            "MATRIX"->{val cell=size.minDimension/13f;for(y in 0..12)for(x in 0..12){val v=state.signal.spectrum.getOrElse((x+y*3)%48){0f};if(v>.2f)drawCircle(color.copy(alpha=(v*.3f*sensitivity).coerceIn(0f,.65f)*visible),cell*.3f,Offset((x+.5f)*size.width/13f,(y+.5f)*size.height/13f))}}
            "HALO"->{drawCircle(color.copy(alpha=bass*.28f*visible),r*(.78f+bass*.18f),style=androidx.compose.ui.graphics.drawscope.Stroke((4+beat*20).dp.toPx()));drawCircle(Color.White.copy(alpha=voice*.13f*visible),r*.6f,style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))}
            else->{drawRoundRect(color.copy(alpha=(.05f+bass*.42f)*visible),cornerRadius=CornerRadius(8.dp.toPx()),style=androidx.compose.ui.graphics.drawscope.Stroke((2+beat*12).dp.toPx()))}
        }
    }
}
private data class TrackCaption(val id: String?, val title: String, val artist: String)

@Composable
fun TransportBar(state: DesktopPlaybackState, prefs: DesktopPrefs, player: DesktopPlayback, store: LibraryStore, open: () -> Unit) {
    val design = LocalDesign.current
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp)
        .clip(RoundedCornerShape(design.dockRadius.coerceAtLeast(12f).dp))
        .background(Color(design.dockColor).copy(alpha = design.dockAlpha.coerceIn(.15f, 1f)))
        .border(1.dp, Color(design.border), RoundedCornerShape(design.dockRadius.coerceAtLeast(12f).dp))
        .padding(horizontal = 14.dp, vertical = 8.dp)) {
        val wide = maxWidth >= 1120.dp
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (wide) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    DockTrack(state, open, Modifier.weight(.9f))
                    DockPlayback(state, prefs, player, Modifier.weight(1.7f))
                    DockOptions(prefs, store, Modifier.weight(1f))
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DockTrack(state, open, Modifier.weight(1f))
                    DockOptions(prefs, store, Modifier.widthIn(max = 300.dp))
                }
                DockPlayback(state, prefs, player, Modifier.fillMaxWidth())
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, maxLines = 2) }
        }
    }
}

@Composable
private fun DockTrack(state: DesktopPlaybackState, open: () -> Unit, modifier: Modifier) {
    val design = LocalDesign.current
    val caption = TrackCaption(state.track?.id, state.track?.title ?: t("Choose a track"),
        state.track?.artist?.ifBlank { t("Unknown artist") } ?: t("Local music. Your sound."))
    Row(modifier.clip(RoundedCornerShape(9.dp)).clickable(onClick = open), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Cover(state.track, Modifier.size(56.dp))
        Column(Modifier.weight(1f)) {
            Crossfade(caption, animationSpec = LocalMotionSettings.current.tween(MotionEffect.TRACK_METADATA), label = "track metadata") { shown ->
                Column {
                    Text(shown.title, color = Color(design.text), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(shown.artist, color = Color(design.muted), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (state.track != null) {
                Text(t(if (state.playing) "PLAYING" else "PAUSED"), fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp, color = if (state.playing) LocalAccent.current else Color(design.muted), letterSpacing = .7.sp)
            }
        }
    }
}

@Composable
private fun DockPlayback(state: DesktopPlaybackState, prefs: DesktopPrefs, player: DesktopPlayback, modifier: Modifier) {
    val design = LocalDesign.current
    val duration = state.track?.durationMs ?: 0L
    val style = effectiveProgressStyle(state, prefs)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            DockControl("‹‹", t("Previous"), enabled = state.track != null) { player.previous() }
            DockControl(if (state.playing) "Ⅱ" else "▶", t(if (state.playing) "Pause" else "Play"), primary = true) { player.toggle() }
            DockControl("››", t("Next"), enabled = state.queue.isNotEmpty()) { player.next() }
            DockControl("■", t("Stop"), enabled = state.track != null) { player.stop() }
        }
        // Keep the user's selected reactive style in the transport. At narrow
        // widths all transport and volume actions remain available in two rows.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val textColor = Color(design.muted)
            Text(time(state.positionMs), fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = textColor)
            if (duration > 0) AudioCanvas(state, prefs, Modifier.weight(1f).height(if (style == ProgressBarStyle.RADIAL) 57.dp else 27.dp), player::seek)
            else Box(Modifier.weight(1f).height(18.dp), contentAlignment = Alignment.Center) {
                if (state.track?.radio == true) Text("● LIVE", color = LocalAccent.current, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                else HorizontalDivider(color = Color(design.border))
            }
            Text(if (duration > 0) time(duration) else "--:--", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = textColor)
        }
    }
}

@Composable
private fun DockOptions(prefs: DesktopPrefs, store: LibraryStore, modifier: Modifier = Modifier) {
    val design = LocalDesign.current
    var audibleVolume by remember { mutableFloatStateOf(prefs.volume.takeIf { it > 0f } ?: .7f) }
    LaunchedEffect(prefs.volume) { if (prefs.volume > 0f) audibleVolume = prefs.volume }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        DockControl("⇄", t("Shuffle") + if (prefs.shuffle) " ON" else " OFF", selected = prefs.shuffle) { store.prefs { it.copy(shuffle = !it.shuffle) } }
        DockControl(if (prefs.repeat == "Track") "↻¹" else "↻", t("Repeat") + ": " + prefs.repeat, selected = prefs.repeat != "Off") {
            val modes = listOf("Off", "All", "Track")
            store.prefs { it.copy(repeat = modes[(modes.indexOf(it.repeat) + 1) % modes.size]) }
        }
        DockControl(if (prefs.volume == 0f) "×" else "VOL", t(if (prefs.volume == 0f) "Unmute" else "Mute"), selected = prefs.volume == 0f) {
            store.prefs { it.copy(volume = if (it.volume > 0f) 0f else audibleVolume) }
        }
        Slider(prefs.volume.coerceIn(0f,1f), { value -> store.prefs { it.copy(volume = value) } },
            modifier = Modifier.width(92.dp).height(32.dp))
        Text("${(prefs.volume * 100).roundToInt()}%", color = Color(design.muted), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun DockControl(symbol: String, label: String, primary: Boolean = false, selected: Boolean = false,
    enabled: Boolean = true, onClick: () -> Unit) {
    val accent = LocalAccent.current
    val design = LocalDesign.current
    val motion = LocalMotionSettings.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && motion.enabled(MotionEffect.TILE_PRESS)) .90f else 1f,
        motion.tween(MotionEffect.TILE_PRESS), label = "transport press")
    val color = when { !enabled -> Color(design.muted).copy(alpha = .45f); primary -> readable(accent); selected -> accent; else -> Color(design.text) }
    val background = if (primary) accent else if (selected) accent.copy(alpha = .12f) else Color(design.border).copy(alpha = .28f)
    Box(Modifier.size(if (primary) 43.dp else 34.dp).graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(RoundedCornerShape(if (primary) 50 else 25)).background(background)
        .clickable(interactionSource = source, indication = LocalIndication.current, enabled = enabled,
            role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
        .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Text(symbol, fontSize = if (symbol.length > 2) 9.sp else if (primary) 20.sp else 16.sp,
            fontWeight = FontWeight.Bold, color = color, maxLines = 1)
    }
}
