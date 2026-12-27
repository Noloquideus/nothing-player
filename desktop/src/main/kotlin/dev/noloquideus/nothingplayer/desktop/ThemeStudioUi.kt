package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.Serializable

@Serializable data class DesktopTileDesign(val title:String="",val color:Int?=null,val accent:Int?=null,val radius:Float=6f,val alpha:Float=1f,val visible:Boolean=true,val order:Int=0)
@Serializable data class DesktopDesign(
    val text:Int=0xfff5f5f5.toInt(),val muted:Int=0xffa3a3a3.toInt(),val border:Int=0xff323232.toInt(),
    val navColor:Int=0xff101010.toInt(),val dockColor:Int=0xff111111.toInt(),
    val radius:Float=13f,val alpha:Float=1f,val dockAlpha:Float=1f,val dockRadius:Float=0f,
    val padding:Float=17f,val spacing:Float=10f,val headingScale:Float=1f,val bodyScale:Float=1f,val font:String="SANS",
    val headers:Map<String,String> = emptyMap(),val tiles:Map<String,DesktopTileDesign> = emptyMap(),
)
val desktopPages=listOf("Library","Add music","Now playing","Queue","Queue builder","Smart search","Music network","Connect","Studio","Audio Lab","DSP Performance","Mixer","Pure Audio","Glyph Studio","Motion Lab","Online","Recognize","Lyrics Studio","Library Doctor","Audio DNA","Acoustic Lab","Listening Wrapped","Theme Studio","Settings")
val LocalDesign=staticCompositionLocalOf{DesktopDesign()}
val LocalPage=staticCompositionLocalOf{""}
fun DesktopDesign.fontFamily()=when(font){"MONO"->FontFamily.Monospace;"SERIF"->FontFamily.Serif;else->FontFamily.SansSerif}
fun readable(color:Color)=if(color.luminance()>.5f)Color.Black else Color.White
@Composable fun ColorPicker(label:String,color:Int,store:LibraryStore,prefs:DesktopPrefs,set:(Int)->Unit){
    var open by remember{mutableStateOf(false)}
    var editing by remember(color){mutableStateOf(color)}
    var hex by remember(color){mutableStateOf("%06X".format(color and 0xffffff))}
    Row(verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(28.dp).background(Color(color),RoundedCornerShape(5.dp)).border(1.dp,Color.White.copy(alpha=.45f),RoundedCornerShape(5.dp)));Spacer(Modifier.width(10.dp));Action(label+" #"+("%06X".format(color and 0xffffff))){editing=color;hex="%06X".format(color and 0xffffff);open=true}}
    if(open)AlertDialog(onDismissRequest={open=false},title={Text(label)},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Box(Modifier.fillMaxWidth().height(64.dp).background(Color(editing),RoundedCornerShape(8.dp)),contentAlignment=Alignment.Center){Text("#"+("%06X".format(editing and 0xffffff)),color=readable(Color(editing)))}
            listOf("R" to 16,"G" to 8,"B" to 0).forEach{(n,shift)->ValueSlider(n,((editing shr shift) and 255).toFloat(),0f..255f){v->editing=(editing and (255 shl shift).inv()) or (v.toInt() shl shift);hex="%06X".format(editing and 0xffffff)}}
            OutlinedTextField(hex,{v->hex=v;v.trim().removePrefix("#").takeIf{it.matches(Regex("[0-9a-fA-F]{6}"))}?.let{editing=it.toInt(16) or 0xff000000.toInt()}},label={Text(t("RGB HEX"))},singleLine=true)
            Label("SAVED COLORS")
            val colors=(listOf(0xffff101b.toInt(),0xffffffff.toInt(),0xff000000.toInt(),0xff58d0ff.toInt(),0xff69dca2.toInt())+prefs.savedColors).distinct()
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){colors.forEach{c->Box(Modifier.size(30.dp).background(Color(c),RoundedCornerShape(4.dp)).border(1.dp,Color.Gray,RoundedCornerShape(4.dp)).clickable{editing=c;hex="%06X".format(c and 0xffffff)})}}
            Action("SAVE COLOR"){store.prefs{it.copy(savedColors=(it.savedColors+editing).distinct().takeLast(50))}}
        }
    },confirmButton={TextButton(onClick={set(editing);open=false}){Text(t("Apply"))}},dismissButton={TextButton(onClick={open=false}){Text(t("Cancel"))}})
}
@Composable fun ThemeStudioPage(prefs:DesktopPrefs,store:LibraryStore){
    val d=prefs.design
    var tile by remember{mutableStateOf("Library")}
    var name by remember{mutableStateOf("")}
    var reset by remember{mutableStateOf(false)}
    fun update(next:DesktopDesign){store.prefs{it.copy(design=next)}}
    val td=d.tiles[tile]?:DesktopTileDesign(order=desktopPages.indexOf(tile))
    fun tileUpdate(next:DesktopTileDesign){update(d.copy(tiles=d.tiles+(tile to next)))}
    Header("THEME STUDIO","Personalize every navigation tile, header and palette")
    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
            CardPanel(Modifier.fillMaxWidth()){
                Label("GLOBAL PALETTE")
                ColorPicker("Accent",prefs.accent,store,prefs){c->store.prefs{it.copy(accent=c)}}
                ColorPicker("Background",prefs.background,store,prefs){c->store.prefs{it.copy(background=c)}}
                ColorPicker("Panel",prefs.panel,store,prefs){c->store.prefs{it.copy(panel=c)}}
                ColorPicker("Text",d.text,store,prefs){update(d.copy(text=it))}
                ColorPicker("Muted text",d.muted,store,prefs){update(d.copy(muted=it))}
                ColorPicker("Border",d.border,store,prefs){update(d.copy(border=it))}
                ColorPicker("Sidebar",d.navColor,store,prefs){update(d.copy(navColor=it))}
                ColorPicker("Transport",d.dockColor,store,prefs){update(d.copy(dockColor=it))}
            }
            CardPanel(Modifier.fillMaxWidth()){
                Label("GEOMETRY / TYPE")
                ValueSlider("Panel radius",d.radius,0f..48f){update(d.copy(radius=it))}
                ValueSlider("Panel opacity",d.alpha,.15f..1f){update(d.copy(alpha=it))}
                ValueSlider("Panel padding",d.padding,5f..30f){update(d.copy(padding=it))}
                ValueSlider("Spacing",d.spacing,0f..24f){update(d.copy(spacing=it))}
                ValueSlider("Dock radius",d.dockRadius,0f..36f){update(d.copy(dockRadius=it))}
                ValueSlider("Dock opacity",d.dockAlpha,.15f..1f){update(d.copy(dockAlpha=it))}
                ValueSlider("Header scale",d.headingScale,.7f..1.5f){update(d.copy(headingScale=it))}
                ValueSlider("Body scale",d.bodyScale,.8f..1.4f){update(d.copy(bodyScale=it))}
                Choice("Heading font",d.font,listOf("SANS","MONO","SERIF")){update(d.copy(font=it))}
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
            CardPanel(Modifier.fillMaxWidth()){
                Label("TILE AND HEADER DESIGN")
                Choice("Page",tile,desktopPages){tile=it}
                OutlinedTextField(td.title,{tileUpdate(td.copy(title=it.take(40)))},label={Text(t("Navigation label"))},singleLine=true)
                OutlinedTextField(d.headers[tile].orEmpty(),{update(d.copy(headers=d.headers+(tile to it.take(50))))},label={Text(t("Screen header"))},singleLine=true)
                ColorPicker("Tile surface",td.color?:d.navColor,store,prefs){tileUpdate(td.copy(color=it))}
                ColorPicker("Tile accent",td.accent?:prefs.accent,store,prefs){tileUpdate(td.copy(accent=it))}
                ValueSlider("Tile radius",td.radius,0f..32f){tileUpdate(td.copy(radius=it))}
                ValueSlider("Tile opacity",td.alpha,.15f..1f){tileUpdate(td.copy(alpha=it))}
                ValueSlider("Tile order",td.order.toFloat(),0f..100f){tileUpdate(td.copy(order=it.toInt()))}
                if(tile !in setOf("Library","Settings","Theme Studio"))Toggle("Show page in sidebar",td.visible){tileUpdate(td.copy(visible=it))}
                Action("RESET PAGE"){update(d.copy(tiles=d.tiles-tile,headers=d.headers-tile))}
                Label("LIVE TILE PREVIEW")
                Row(Modifier.fillMaxWidth().background(Color(td.color?:d.navColor).copy(alpha=td.alpha),RoundedCornerShape(td.radius.dp)).padding(14.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.width(4.dp).height(28.dp).background(Color(td.accent?:prefs.accent)));Spacer(Modifier.width(10.dp));Text(td.title.ifBlank{tile},color=Color(d.text))}
            }
            CardPanel(Modifier.fillMaxWidth()){
                Label("THEME PRESETS")
                OutlinedTextField(name,{name=it},label={Text(t("Preset name"))},singleLine=true)
                Action("SAVE THEME",enabled=name.isNotBlank()){val n=name.trim();store.prefs{it.copy(themes=it.themes.filterNot{t->t.name==n}+it.theme(n))};name=""}
                if(prefs.themes.isNotEmpty())Choice("Apply","Choose",listOf("Choose")+prefs.themes.map{it.name}){n->prefs.themes.firstOrNull{it.name==n}?.let{t->store.prefs{it.applyTheme(t)}}}
                if(prefs.themes.isNotEmpty())Choice("Remove","Choose",listOf("Choose")+prefs.themes.map{it.name}){n->store.prefs{it.copy(themes=it.themes.filterNot{t->t.name==n})}}
                Action("RESET DESIGN"){reset=true}
            }
        }
    }
    if(reset)AlertDialog(onDismissRequest={reset=false},title={Text(t("Reset theme?"))},text={Text(t("Restore defaults while keeping your saved presets."))},confirmButton={TextButton(onClick={store.prefs{it.copy(design=DesktopDesign(),accent=0xffff101b.toInt(),background=0xff080808.toInt(),panel=0xff181818.toInt())};reset=false}){Text(t("Reset"))}},dismissButton={TextButton(onClick={reset=false}){Text(t("Cancel"))}})
}
fun DesktopPrefs.theme(name:String)=DesktopTheme(name,accent,background,panel,progressStyle,reactionMode,reactionIntensity,liveCover,coverLighting,motion,design)
fun DesktopPrefs.applyTheme(t:DesktopTheme)=copy(accent=t.accent,background=t.background,panel=t.panel,progressStyle=t.progressStyle,reactionMode=t.reactionMode,reactionIntensity=t.intensity,liveCover=t.liveCover,coverLighting=t.coverLighting,motion=t.motion,design=t.design)
