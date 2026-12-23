package dev.noloquideus.nothingplayer.desktop
import dev.noloquideus.nothingplayer.dna.NativeLoudnessMeter
import kotlin.math.*

data class DesktopSignalMetrics(val available:Boolean=false,val leftPeak:Float=0f,val rightPeak:Float=0f,val leftRms:Float=0f,val rightRms:Float=0f,val momentary:Float?=null,val shortTerm:Float?=null,val integrated:Float?=null,val truePeak:Float?=null,val clippedBlocks:Long=0)
internal class DesktopSignalMeter:AutoCloseable {
    private val meter=runCatching{NativeLoudnessMeter(48000,2)}.getOrNull()
    private var last=0L
    private var clipped=0L
    private var lp=0f;private var rp=0f;private var ls=0.0;private var rs=0.0;private var count=0L
    var metrics=DesktopSignalMetrics();private set
    fun feed(pcm:FloatArray){
        if(pcm.isEmpty()||pcm.size%2!=0)return
        runCatching{meter?.acceptInterleaved(pcm)}
        var p1=0f;var p2=0f
        for(i in pcm.indices step 2){val a=pcm[i].takeIf(Float::isFinite)?:0f;val b=pcm[i+1].takeIf(Float::isFinite)?:0f;p1=max(p1,abs(a));p2=max(p2,abs(b));ls+=a*a;rs+=b*b}
        lp=max(lp,p1);rp=max(rp,p2);count+=pcm.size/2
        if(p1>=1f||p2>=1f)clipped++
        val now=System.nanoTime()
        if(now-last>=200_000_000L){last=now;val snapshot=runCatching{meter?.snapshot()}.getOrNull();metrics=DesktopSignalMetrics(true,lp,rp,sqrt(ls/count).toFloat(),sqrt(rs/count).toFloat(),snapshot?.momentaryLufs,snapshot?.shortTermLufs,snapshot?.integratedLufs,snapshot?.truePeakDbtp,clipped);lp=0f;rp=0f;ls=0.0;rs=0.0;count=0}
    }
    override fun close(){meter?.close()}
}
