package dev.noloquideus.nothingplayer.desktop

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.glyph.*
import kotlin.math.*
import java.util.UUID
import java.time.LocalTime

private val desktopMotionEffects = setOf(MotionEffect.NAV_TABS,MotionEffect.NAV_INDICATOR,MotionEffect.NAV_ICON,MotionEffect.PAGE,MotionEffect.PLAYER_EXPAND,MotionEffect.ARTWORK,MotionEffect.TRACK_METADATA,MotionEffect.TILE_PRESS,MotionEffect.TILE_COLOR,MotionEffect.SWITCH,MotionEffect.SETTINGS_PAGE,MotionEffect.LIST_INSERT,MotionEffect.LIST_REMOVE,MotionEffect.LIST_MOVE,MotionEffect.LYRICS_SCROLL,MotionEffect.LYRICS_HIGHLIGHT,MotionEffect.RECOGNITION_BUTTON,MotionEffect.RECOGNITION_WAVE,MotionEffect.RECOGNITION_PROGRESS,MotionEffect.STUDIO_EQ,MotionEffect.STUDIO_METER,MotionEffect.STUDIO_CROSSFADE,MotionEffect.STUDIO_ACOUSTIC,MotionEffect.STUDIO_DNA,MotionEffect.PLAYER_PROGRESS,MotionEffect.LIVE_COVER,MotionEffect.PLAYING_ARTWORK,MotionEffect.QUEUE_DRAG,MotionEffect.ARTIST_ENTER)

@Composable fun MotionLabPage(store:LibraryStore,prefs:DesktopPrefs){
    val choice=prefs.motionSettings
    var reset by remember{mutableStateOf(false)}
    var group by remember{mutableStateOf("All")}
    var selected by remember{mutableStateOf(MotionEffect.NAV_TABS)}
    val groups=listOf("All")+MotionEffect.activeEntries.map{it.group}.distinct()
    fun update(next:MotionSettings){store.prefs{it.copy(motionSettings=next)}}
    Header("MOTION LAB","Configure individual transitions and see animated previews")
    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(14.dp)){
        CardPanel(Modifier.width(310.dp).verticalScroll(rememberScrollState())){
            Choice("Global motion",choice.style,MotionStyle.entries,{it.label}){update(choice.copy(style=it))}
            Toggle("Animated artwork",choice.animatedArtwork){update(choice.copy(animatedArtwork=it))}
            Toggle("Shared transitions",choice.sharedTransitions){update(choice.copy(sharedTransitions=it))}
            Choice("Music visual FPS",choice.visualizationFps,dev.noloquideus.nothingplayer.progress.VisualizationFrameRate.options){update(choice.copy(visualizationFps=it))}
            Text(t("Actual frame rate depends on your display and performance."),color=Muted,fontSize=11.sp)
            Choice("Group",group,groups){group=it}
            Action("RESET ALL"){reset=true}
            Label("LIVE PREVIEW")
            EffectPreview(selected,choice)
            Text(t("Phone-specific drag, dock and haptic behavior is not used by the desktop window."),color=Muted,fontSize=11.sp)
        }
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
            items(MotionEffect.activeEntries.filter{group=="All"||it.group==group},key={it.name}){effect->
                val override=choice.overrideFor(effect)
                CardPanel(Modifier.fillMaxWidth()){
                    Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(effect.title,fontSize=15.sp);Text(effect.description,color=Muted,fontSize=12.sp)};Action("PREVIEW"){selected=effect}}
                    if(effect !in desktopMotionEffects)Text(t("No matching desktop interaction / retained for profile compatibility"),color=Muted,fontSize=11.sp)
                    Toggle("Enabled",override.enabled){update(choice.withOverride(effect,override.copy(enabled=it)))}
                    ValueSlider("Duration ms",override.durationMillis?.toFloat()?:effect.defaultMillis.toFloat(),40f..effect.maxMillis.toFloat()){update(choice.withOverride(effect,override.copy(durationMillis=it.toInt())))}
                    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Choice("Curve",override.curve,MotionCurve.entries,{it.label}){update(choice.withOverride(effect,override.copy(curve=it)))};Action("RESET"){update(choice.resetEffect(effect))}}
                }
            }
        }
    }
    if(reset)AlertDialog(onDismissRequest={reset=false},title={Text(t("Reset motion?"))},text={Text(t("Restore every animation to its default duration and easing."))},confirmButton={TextButton(onClick={update(choice.resetAll());reset=false}){Text(t("Reset all"))}},dismissButton={TextButton(onClick={reset=false}){Text(t("Cancel"))}})
}
@Composable private fun EffectPreview(effect:MotionEffect,motion:MotionSettings){
    var replay by remember{mutableStateOf(0)}
    val x=remember{Animatable(0f)}
    LaunchedEffect(effect,motion,replay){x.snapTo(0f);x.animateTo(1f,motion.tween(effect))}
    val amount=x.value
    val accent=LocalAccent.current
    Box(Modifier.fillMaxWidth().height(100.dp).background(Color(0xff080808),RoundedCornerShape(8.dp)),contentAlignment=Alignment.Center){
        when {
            effect==MotionEffect.LIVE_COVER->Canvas(Modifier.size(92.dp)){drawCircle(accent.copy(alpha=amount*.35f),size.minDimension*.42f,style=androidx.compose.ui.graphics.drawscope.Stroke(8.dp.toPx()));drawCircle(Color.White.copy(alpha=amount*.18f),size.minDimension*.3f,style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))}
            effect==MotionEffect.PLAYER_PROGRESS||effect==MotionEffect.PLAYING_ARTWORK->Canvas(Modifier.fillMaxSize().padding(10.dp)){for(i in 0..15){val h=(.12f+.78f*abs(sin(i*.5f+amount*3)))*size.height;drawLine(accent,androidx.compose.ui.geometry.Offset(size.width*i/16f,size.height),androidx.compose.ui.geometry.Offset(size.width*i/16f,size.height-h),4.dp.toPx())}}
            effect.group=="Identify"->CompositionLocalProvider(LocalMotionSettings provides motion){RecognitionButton(RecognitionButtonStyle.MATRIX,RecognitionStage.LISTENING,Modifier.size(92.dp),demo=true,previewPhase={amount*2f*PI.toFloat()})}
            effect.group=="Studio"->Canvas(Modifier.fillMaxSize().padding(10.dp)){for(i in 0..15){val h=(.15f+.8f*abs(sin(i*.5f+amount*3)))*size.height;drawLine(accent,androidx.compose.ui.geometry.Offset(size.width*i/16f,size.height),androidx.compose.ui.geometry.Offset(size.width*i/16f,size.height-h),4.dp.toPx())}}
            else->Box(Modifier.offset(x=if(effect.group=="Navigation")((amount-0.5f)*45).dp else 0.dp).size(145.dp,56.dp).graphicsLayer{alpha=.2f+amount*.8f;scaleX=.85f+amount*.15f;scaleY=scaleX}.background(accent.copy(alpha=.6f),RoundedCornerShape(10.dp)),contentAlignment=Alignment.Center){Text(effect.title,fontSize=12.sp)}
        }
    }
    Action("REPLAY"){replay++}
}

internal fun glyphFrame(signal:AudioAnalysisFrame,mode:GlyphMode,custom:CustomGlyphPreset?):GlyphFrame{
    val wave=signal.waveform.map{((it.coerceIn(-1f,1f)*127)+128).toInt().toByte()}.toByteArray()
    val fft=ByteArray(2*(signal.spectrum.size+1))
    signal.spectrum.forEachIndexed{i,v->fft[(i+1)*2]=(v.coerceIn(0f,1f)*127f).toInt().toByte()}
    return if(custom!=null)GlyphFrameRenderer.custom(custom,wave,fft) else GlyphFrameRenderer.render(mode,wave,fft)
}
@Composable fun GlyphMatrix(frame:GlyphFrame,intensity:Float,modifier:Modifier=Modifier,profile:GlyphPhoneProfile=GlyphPhoneProfile.DEFAULT){
    Canvas(modifier){
        if(profile!=GlyphPhoneProfile.DEFAULT){drawGlyphPhoneSchematic(frame,profile,intensity);return@Canvas}
        val cell=size.minDimension/frame.width;val left=(size.width-cell*frame.width)/2;val top=(size.height-cell*frame.height)/2
        frame.brightness.forEachIndexed{i,v->
            val center=androidx.compose.ui.geometry.Offset(left+(i%frame.width+.5f)*cell,top+(i/frame.width+.5f)*cell)
            drawCircle(Color(0xff252525),cell*.33f,center)
            drawCircle(Color.White.copy(alpha=(v*intensity).coerceIn(0f,1f)),cell*.33f,center)
        }
    }
}
@Composable fun GlyphPage(prefs:DesktopPrefs,playing:DesktopPlaybackState,store:LibraryStore){
    var demo by remember{mutableStateOf(true)}
    var name by remember{mutableStateOf("Custom glyph")}
    var mask by remember{mutableStateOf(List(169){0f})}
    var reaction by remember{mutableStateOf(GlyphReaction.PULSE)}
    var sensitivity by remember{mutableStateOf(.75f)}
    var smoothing by remember{mutableStateOf(.35f)}
    val mode=runCatching{GlyphMode.valueOf(prefs.glyphMode)}.getOrDefault(GlyphMode.BEAT)
    val profile=GlyphPhoneProfile.fromStored(prefs.glyphPhoneProfile)
    val compatible=GlyphBuiltInPresets.forProfile(profile)+prefs.glyphPresets.filter{it.supports(profile)}
    val picked=compatible.firstOrNull{it.id==prefs.glyphPresetId}
    val signal=if(demo&&!playing.playing)AudioAnalysisFrame(spectrum=List(48){(.5f+.45f*sin(it*.33f)).coerceIn(0f,1f)},waveform=List(96){.8f*sin(it*.2f)},rms=.5f,bass=.6f) else playing.signal
    val frame=remember(signal,mode,picked){glyphFrame(signal,mode,picked)}
    Header("GLYPH STUDIO","Model-specific audio-reactive preview / Windows virtual display")
    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(14.dp)){
        CardPanel(Modifier.weight(1f).verticalScroll(rememberScrollState())){
            GlyphMatrix(frame,prefs.glyphIntensity,Modifier.fillMaxWidth().height(300.dp),profile)
            Choice("Glyph phone model",profile,GlyphPhoneProfile.entries,{it.title}){model->store.prefs{p->p.copy(glyphPhoneProfile=model.name,glyphPresetId=null)}}
            Choice("Pattern",mode,GlyphMode.entries){store.prefs{p->p.copy(glyphMode=it.name,glyphPresetId=null)}}
            ValueSlider("Brightness",prefs.glyphIntensity,0f..1f){store.prefs{p->p.copy(glyphIntensity=it)}}
            Toggle("Demo when idle",demo){demo=it}
            Text(t("Uses the same Glyph models as Android. Windows is preview-only."),color=Muted,fontSize=12.sp)
            Choice("Custom",""+(picked?.name?:"None"),listOf("None")+compatible.map{it.name}){n->store.prefs{p->p.copy(glyphPresetId=compatible.firstOrNull{it.name==n}?.id)}}
            if(picked!=null&&!GlyphBuiltInPresets.isBuiltIn(picked.id)&&picked.mask.size==169&&picked.editorProfile==GlyphPhoneProfile.DEFAULT){Action("EDIT PRESET"){mask=picked.mask;reaction=picked.reaction;sensitivity=picked.sensitivity;smoothing=picked.smoothing;name=picked.name};Action("REMOVE PRESET"){store.prefs{p->p.copy(glyphPresets=p.glyphPresets.filterNot{it.id==picked.id},glyphPresetId=null)}}}
        }
        CardPanel(Modifier.weight(1f).verticalScroll(rememberScrollState())){
            Label("PORTABLE PRESET EDITOR · 13 × 13")
            Column(horizontalAlignment=Alignment.CenterHorizontally){
                repeat(13){y->Row{repeat(13){x->val at=y*13+x;Box(Modifier.size(21.dp).padding(1.dp).clip(RoundedCornerShape(3.dp)).background(if(mask[at]>.5f)Color.White else Color(0xff303030)).clickable{mask=mask.toMutableList().apply{this[at]=if(this[at]>.5f)0f else 1f}})}}}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Action("CLEAR"){mask=List(169){0f}};Action("INVERT"){mask=mask.map{1f-it}};Action("FILL"){mask=List(169){1f}}}
            OutlinedTextField(name,{name=it},label={Text(t("Preset name"))},singleLine=true)
            Choice("Reaction",reaction,GlyphReaction.entries){reaction=it}
            ValueSlider("Sensitivity",sensitivity,.05f..1f){sensitivity=it}
            ValueSlider("Smoothing",smoothing,0f..0.95f){smoothing=it}
            Action("SAVE PRESET",enabled=name.isNotBlank()){val preset=CustomGlyphPreset(prefs.glyphPresets.firstOrNull{it.name==name&&it.editorProfile==GlyphPhoneProfile.DEFAULT}?.id?:UUID.randomUUID().toString(),name,mask,reaction,sensitivity,smoothing).normalized()?:return@Action;store.prefs{p->p.copy(glyphPresets=p.glyphPresets.filterNot{it.id==preset.id}+preset,glyphPresetId=preset.id)}}
        }
    }
}
