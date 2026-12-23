package dev.noloquideus.nothingplayer.desktop
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.lyrics.LrcParser
import java.io.File

@Composable fun LyricsStudioPage(library:DesktopLibrary,playing:DesktopPlaybackState,store:LibraryStore,player:DesktopPlayback,work:Work){
    val tracks=library.tracks.filterNot{it.remote}
    var selected by remember{mutableStateOf(playing.track?.takeIf{!it.remote}?.id?:tracks.firstOrNull()?.id.orEmpty())}
    val track=tracks.firstOrNull{it.id==selected}?:tracks.firstOrNull()
    Header("LYRICS STUDIO","Search, synchronize, edit or generate timestamped lyrics")
    if(track==null){Text(t("Import a local track first."));return}
    var query by remember(track.id){mutableStateOf(track.artist+" "+track.title)}
    var lines by remember(track.id,track.lrc,track.lyrics){mutableStateOf(track.lrc.ifBlank{track.lyrics})}
    var search by remember{mutableStateOf<List<MetadataServices.LyricsCandidate>>(emptyList())}
    var source by remember{mutableStateOf(LyricsSource.AUTO)}
    var kind by remember{mutableStateOf(LyricsKind.SYNCED)}
    var musixmatch by remember{mutableStateOf("")}
    var candidate by remember{mutableStateOf<GeneratedLyrics?>(null)}
    var model by remember{mutableStateOf(OfflineWhisperModel.TINY)}
    var downloading by remember{mutableStateOf(0f)}
    var installed by remember(model){mutableStateOf(LyricsGeneration.installed(store,model))}
    var groq by remember{mutableStateOf("")}
    var cloudConsent by remember{mutableStateOf(false)}
    var offset by remember{mutableStateOf(0f)}
    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Column(Modifier.width(335.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
            CardPanel(Modifier.fillMaxWidth()){
                Choice("Track",track.id,tracks.map{it.id},{id->tracks.firstOrNull{it.id==id}?.title.orEmpty()}){selected=it;search=emptyList();candidate=null}
                OutlinedTextField(query,{query=it},label={Text(t("Song / artist"))},singleLine=true)
                Choice("Lyrics kind",kind,LyricsKind.entries){kind=it}
                Choice("Provider",source,LyricsSource.entries.filter{it.implemented},{it.title}){source=it}
                if(source==LyricsSource.MUSIXMATCH)OutlinedTextField(musixmatch,{musixmatch=it},label={Text(t("Musixmatch API key"))},visualTransformation=PasswordVisualTransformation(),singleLine=true)
                Action("SEARCH LYRICS"){work("Searching lyric providers..."){
                    val title=if(query.startsWith(track.artist+" "))query.removePrefix(track.artist+" ").trim()else query
                    val report=DesktopLyricsLookup(musixmatchKey=musixmatch).searchReport(title,track.artist,kind,listOf(source),track.durationMs)
                    search=report.matches.mapIndexed{i,m->MetadataServices.LyricsCandidate(i.toString(),m.title+" / "+m.source.title,m.artist,m.durationMs?:0,m.plain,m.lrc)}
                    "Found "+search.size+" candidates; failed sources: "+report.failedSources.joinToString{it.title}
                }}
                Action("IMPORT LRC"){chooseFiles(extensions=arrayOf("lrc","txt")){files->work("Reading lyrics..."){require(files.first().length()<2_000_000);lines=files.first().readText();"Lyrics ready to review"}}}
                Action("EXPORT LRC"){saveFile(track.title.take(30).replace(Regex("[^\\p{L}\\p{N} _-]"),"_")+".lrc"){f->work("Exporting lyrics..."){f.writeText(lines);"Lyrics saved"}}}
            }
            CardPanel(Modifier.fillMaxWidth()){
                Label("OFFLINE WHISPER.CPP")
                Choice("Model",model,OfflineWhisperModel.entries,{it.name+" / "+it.bytes/1024/1024+" MB"}){model=it;installed=LyricsGeneration.installed(store,it)}
                if(!installed)Action("DOWNLOAD VERIFIED MODEL"){work("Downloading model..."){LyricsGeneration.downloadModel(store,model){downloading=it};installed=true;"Verified model ready"}}
                if(downloading>0&&downloading<1)LinearProgressIndicator(progress={downloading},modifier=Modifier.fillMaxWidth())
                Action("GENERATE OFFLINE",enabled=installed&&File(track.address).isFile,filled=true){work("Transcribing locally with Whisper.cpp..."){val result=LyricsGeneration.local(track,model,store);candidate=result;lines=result.lrc;"Generated "+result.lines.size+" segments; review before saving"}}
                Text(t("Speech recognition may mishear music or vocals. Review the generated timestamps."),color=Muted,fontSize=11.sp)
            }
            CardPanel(Modifier.fillMaxWidth()){
                Label("GROQ CLOUD")
                OutlinedTextField(groq,{groq=it},label={Text(t("Your Groq API key"))},visualTransformation=PasswordVisualTransformation(),singleLine=true)
                Toggle("I consent to upload this track to Groq",cloudConsent){cloudConsent=it}
                Action("GENERATE WITH GROQ",enabled=cloudConsent&&groq.isNotBlank()&&File(track.address).isFile){work("Transcribing selected audio via Groq..."){val result=LyricsGeneration.groq(track,groq);candidate=result;lines=result.lrc;groq="";cloudConsent=false;"Review generated lyrics before saving"}}
            }
        }
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(search.isNotEmpty()){
                Label("SEARCH RESULTS")
                LazyColumn(Modifier.heightIn(max=190.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){items(search,key={it.id}){r->CardPanel(Modifier.fillMaxWidth()){Text(r.title+" / "+r.artist);Text(time(r.durationMs)+" / "+if(r.lrc.isNotBlank())"Synced" else "Plain",color=Muted,fontSize=12.sp);Action("USE THIS VERSION"){lines=r.lrc.ifBlank{r.plain}}}}}
            }
            Row(verticalAlignment=Alignment.CenterVertically){Action("INSERT TIMESTAMP",enabled=playing.track?.id==track.id){val ms=playing.positionMs;lines+="\n[%02d:%02d.%03d]".format(java.util.Locale.ROOT,ms/60000,(ms%60000)/1000,ms%1000)};Spacer(Modifier.width(8.dp));Action("PLAY TRACK",enabled=File(track.address).isFile){player.play(track)}}
            ValueSlider("Offset ms",offset,-10000f..10000f){offset=it}
            Action("APPLY OFFSET"){val parsed=LrcParser.parse(lines);if(parsed.isNotEmpty())lines=GeneratedLyrics(parsed.map{GeneratedLine((it.timeMs+offset.toLong()).coerceAtLeast(0),(it.timeMs+offset.toLong()).coerceAtLeast(0),it.text)}).lrc;offset=0f}
            OutlinedTextField(lines,{lines=it},label={Text(t("Lyrics / LRC editor"))},modifier=Modifier.weight(1f).fillMaxWidth())
            Action("SAVE LYRICS",filled=true){val current=store.state.value.tracks.firstOrNull{it.id==track.id}?:track;val parsed=LrcParser.parse(lines);store.edit(current.copy(lyrics=if(parsed.isNotEmpty())parsed.joinToString("\n"){it.text}else lines,lrc=lines.takeIf{parsed.isNotEmpty()}.orEmpty()))}
        }
    }
}
