package dev.noloquideus.nothingplayer.desktop
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.equalizer.*
import kotlin.math.*

@Composable fun AudioLabPage(playing:DesktopPlaybackState){
    Header("AUDIO LAB","Original libebur128 real-time measurement / pre-DSP and post-DSP")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
            CardPanel(Modifier.weight(1f)){SignalCard("INPUT / RAW PCM",playing.inputMetrics)}
            CardPanel(Modifier.weight(1f)){SignalCard("OUTPUT / BEFORE HARDWARE VOLUME",playing.outputMetrics)}
        }
        CardPanel(Modifier.fillMaxWidth()){
            Label("LIVE SPECTRUM")
            AudioCanvas(playing,DesktopPrefs(progressStyle="EQUALIZER",reactionMode="ALL",progressSegment="FULL"),Modifier.fillMaxWidth().height(170.dp))
            Text(t("Unavailable when playback is stopped or Pure Audio bypass is active. The Windows mixer and DAC can process the signal afterward."),color=Muted)
        }
    }
}
@Composable private fun SignalCard(title:String,m:DesktopSignalMetrics){
    Label(title)
    if(!m.available){Text(t("Waiting for audio"),color=Muted);return}
    val motion=LocalMotionSettings.current
    fun db(v:Float)=20*log10(v.coerceAtLeast(.000001f))
    for((label,value) in listOf("Left peak" to m.leftPeak,"Right peak" to m.rightPeak,"Left RMS" to m.leftRms,"Right RMS" to m.rightRms)){
        val v by animateFloatAsState(value.coerceIn(0f,1f),motion.tween(MotionEffect.STUDIO_METER))
        Text("$label: %.1f dBFS".format(db(value)),fontSize=12.sp)
        LinearProgressIndicator(progress={v},modifier=Modifier.fillMaxWidth(),color=if(value>=1f)LocalAccent.current else Color.White)
    }
    fun lu(v:Float?)=v?.let{"%.1f".format(it)}?:"--"
    Text("Momentary: "+lu(m.momentary)+" LUFS");Text("Short-term: "+lu(m.shortTerm)+" LUFS");Text("Integrated: "+lu(m.integrated)+" LUFS");Text("True peak: "+lu(m.truePeak)+" dBTP");Text("PCM blocks at full scale: "+m.clippedBlocks,color=if(m.clippedBlocks>0)LocalAccent.current else Muted)
}
@Composable fun DspPerformancePage(playing:DesktopPlaybackState){
    val m by DspPerformanceMonitor.snapshot.collectAsState()
    Header("DSP PERFORMANCE","Real processing budget, latency and FIFO statistics")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        CardPanel(Modifier.fillMaxWidth()){
            Label(if(m.live)"LIVE PCM" else "WAITING")
            val stats=listOf("Sample rate" to "${m.sampleRate} Hz","Block frames" to "${m.framesPerBlock}","Budget" to "%.3f ms".format(m.budgetMs),"Current" to "%.3f ms".format(m.processingMs),"P50 / P95 / P99" to "%.3f / %.3f / %.3f ms".format(m.p50Ms,m.p95Ms,m.p99Ms),"Maximum" to "%.3f ms".format(m.maxProcessingMs),"Deadline misses" to "${m.deadlineMisses}","DSP underruns" to "${m.underruns}","Active filters" to "${m.activeFilters}","FIFO" to "${m.fifoOccupancy} / ${m.fifoCapacity}","Latency" to "%.2f ms".format(m.latencyMs),"JNI" to "%.2f ms".format(m.jniMs),"Prepare" to "%.2f ms".format(m.prepareMs),"Allocation counter" to "${m.allocationsPerSecond}/s")
            stats.forEach{(n,v)->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(n,color=Muted);Text(v)}}
            val budget by animateFloatAsState(m.budgetUsage.coerceIn(0f,1f),LocalMotionSettings.current.tween(MotionEffect.STUDIO_METER))
            LinearProgressIndicator(progress={budget},modifier=Modifier.fillMaxWidth())
        }
        CardPanel(Modifier.fillMaxWidth()){
            Label("PROCESSING HISTORY")
            val accent=LocalAccent.current
            Canvas(Modifier.fillMaxWidth().height(160.dp)){
                val values=m.history;val scale=maxOf(1f,m.budgetMs,values.maxOrNull()?:1f);val path=Path()
                values.forEachIndexed{i,v->val x=size.width*i/(values.size-1).coerceAtLeast(1);val y=size.height*(1-v/scale);if(i==0)path.moveTo(x,y)else path.lineTo(x,y)}
                drawPath(path,accent,style=Stroke(2.dp.toPx()))
            }
            Text(playing.outputDescription,color=Muted)
        }
    }
}
