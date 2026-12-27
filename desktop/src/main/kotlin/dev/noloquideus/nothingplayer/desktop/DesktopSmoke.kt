package dev.noloquideus.nothingplayer.desktop

import dev.noloquideus.nothingplayer.equalizer.*
import dev.noloquideus.nothingplayer.equalizer.faust.FaustNative
import dev.noloquideus.nothingplayer.equalizer.ffmpeg.FfmpegNative
import dev.noloquideus.nothingplayer.playback.SmartGainMath
import java.io.File
import dev.noloquideus.nothingplayer.connect.*
import kotlinx.coroutines.*
import java.nio.file.Files
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import kotlin.math.*

object DesktopSmoke {
    fun run(device:Boolean) {
        val icon=loadAppIcon()
        check(icon.width==256 && icon.height==256 && icon.getRGB(194,69)==0xffff3b30.toInt()) { "Missing or invalid app icon" }
        DesktopRuntime.initialize()
        check(File(DesktopRuntime.tool("ffmpeg")).isFile)
        val cli=File(DesktopRuntime.directory,"whisper/whisper-cli.exe");check(cli.isFile);check(ProcessBuilder(cli.absolutePath,"--help").redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start().waitFor()==0)
        val pcm=FloatArray(4096){ i->(.1*sin(2*PI*440*(i/2)/48000)).toFloat() }
        val ff=FfmpegNative.createFilterGraph(48000,2,"volume(volume=2:precision=float);aformat(sample_fmts=flt)")
        check(ff!=0L){"FFmpeg Windows libavfilter unavailable"}
        try { val out=FfmpegNative.processFilterGraph(ff,pcm);check(out!=null&&out.isNotEmpty()&&out.maxOf{abs(it)}>.15f){"FFmpeg graph output"} }finally{FfmpegNative.releaseFilterGraph(ff)}
        val faust=FaustNative.create(48000);check(faust!=0L){"FAUST Windows DLL unavailable"}
        try{check(FaustNative.process(faust,pcm,2)?.isNotEmpty()==true)}finally{FaustNative.release(faust)}
        val sotf=SotfRustNative.create(48000,2);check(sotf!=0L){"SotF Windows DLL unavailable"}
        try{check(SotfRustNative.setGain(sotf,6f));check(SotfRustNative.process(sotf,pcm)?.isNotEmpty()==true)}finally{SotfRustNative.release(sotf)}
        val hz=FloatArray(100){i->(20.0*1000.0.pow(i/99.0)).toFloat()}
        val response=FloatArray(hz.size){i->(3*sin(i/22.0)).toFloat()}
        val correction=AutoEqRustNative.optimize(hz,response,AutoEqRustNative.Options(3,4f,48000,AutoEqRustNative.Target.SPEAKER,150))
        check(correction!=null&&correction.isNotEmpty()&&correction.size%3==0&&correction.all(Float::isFinite)){"AutoEQ native optimization"}
        val secret="test synthetic account".toByteArray();check(WindowsSecrets.unprotect(WindowsSecrets.protect(secret)).contentEquals(secret))
        val root=Files.createTempDirectory("nothing-player-smoke-").toFile()
        val store=LibraryStore(root)
        val wav=File(root,"test.wav")
        val audio=ByteBuffer.allocate(48000*2*2).order(ByteOrder.LITTLE_ENDIAN)
        repeat(48000){i->val sample=(4000*sin(2*PI*440*i/48000)).toInt().toShort();audio.putShort(sample);audio.putShort(sample)}
        AudioInputStream(audio.array().inputStream(),AudioFormat(48000f,16,2,true,false),48000).use{AudioSystem.write(it,AudioFileFormat.Type.WAVE,wav)}
        val t=TrackImport.probe(wav,store);check(t.durationMs in 980..1020);store.add(listOf(t));check(LibraryStore(root).state.value.tracks.size==1)
        PcmDecoder(wav.absolutePath,0).use{decoder->check(decoder.read()?.size==2048)}
        val measured=MetadataServices.measure(t);check(measured.dna!=null && measured.lufs?.isFinite()==true && measured.truePeak?.isFinite()==true)
        check(pureFormat(t).rate==48000&&pureFormat(t).channels==2)
        PcmDecoder(wav.absolutePath,0,48000,channels=2,pcm16=true).use{decoder->val p=decoder.read()!!;check(p.all{abs(it*32768f-round(it*32768f))<.001f})}
        store.edit(measured)
        // Android-compatible hashed folder roundtrip, including playlist membership.
        store.update{it.copy(playlists=listOf(DesktopPlaylist(name="Android transfer fixture",tracks=listOf(t.id))))}
        val transferParent=File(root,"transfer").apply{mkdirs()}
        val transfer=AndroidBackup.export(store,transferParent);check(AndroidBackup.verify(transfer))
        val transferStore=LibraryStore(File(root,"android-restore"))
        check(AndroidBackup.import(transferStore,transfer)==1)
        check(transferStore.state.value.playlists.single().tracks.size==1)
        check(AndroidBackup.import(transferStore,transfer)==0)
        val sidecar=transfer.listFiles()!!.first{it.name.endsWith(".json")&&it.name!="backup-manifest.json"}
        sidecar.appendText("corrupted");check(runCatching{AndroidBackup.verify(transfer)}.isFailure)
        transferStore.close()
        val archive=File(root,"backup.zip")
        BackupArchive.export(store,archive);val restored=LibraryStore(File(root,"restore"));check(BackupArchive.import(restored,archive)==1);check(File(restored.state.value.tracks.first().address).isFile);check(restored.state.value.tracks.first().dna!=null)
        // Real encrypted loopback with isolated stores: transfer audio, lyrics and measured DNA once.
        runBlocking {
            val receiveStore=LibraryStore(File(root,"connect-receiver"))
            val hostPlayback=DesktopPlayback(store);val receiverPlayback=DesktopPlayback(receiveStore)
            val host=DesktopConnect(store,hostPlayback,this);val receiver=DesktopConnect(receiveStore,receiverPlayback,this)
            suspend fun awaitConnect(condition:()->Boolean){withTimeout(15000){while(!condition())delay(30)}}
            try {
                store.edit(measured.copy(lyrics="Original smoke fixture",lrc="[00:00.00]Original smoke fixture"))
                host.room.startHost("127.0.0.1",host.provider(true));awaitConnect{host.room.state.value.invitation!=null}
                receiver.room.join(host.room.state.value.invitation!!);awaitConnect{receiver.room.state.value.joined}
                val id=receiver.room.state.value.catalog.single().id
                receiver.room.receive(listOf(id));awaitConnect{!receiver.room.state.value.transfer}
                val imported=receiveStore.state.value.tracks.single()
                check(imported.lyrics=="Original smoke fixture"&&imported.lrc.isNotBlank()&&imported.dna!=null)
                check(TrackImport.hash(File(imported.address))==TrackImport.hash(wav))
                receiver.room.receive(listOf(id));awaitConnect{!receiver.room.state.value.transfer}
                check(receiveStore.state.value.tracks.size==1)
                println("Connect TLS/audio/lyrics/DNA/duplicate import verified")
            }finally{receiver.close();host.close();receiverPlayback.close();hostPlayback.close();receiveStore.close()}
        }
        if(device){val devices=WindowsAudio.devices();check(devices.size>1){"No Windows render devices"};println("Endpoints: "+devices.size);println("Default endpoint exact 48 kHz stereo 16-bit support: "+WindowsAudio.exclusiveSupported("",48000,2))
            WindowsAudio.open("").use{sink->check(sink.write(FloatArray(2048))==1024);sink.pause(true);sink.pause(false)}
            // Test real playback without audible test tones and without touching the user's library.
            val silence=ByteArray(48000*2*2*3)
            fun silentTrack(name:String):DesktopTrack{
                val f=File(root,name+".wav")
                AudioInputStream(silence.inputStream(),AudioFormat(48000f,16,2,true,false),48000L*3).use{AudioSystem.write(it,AudioFileFormat.Type.WAVE,f)}
                return TrackImport.probe(f,store)
            }
            val connectFixture=File(root,"connect-silent.wav")
            AudioInputStream(silence.inputStream(),AudioFormat(48000f,16,2,true,false),48000L*3).use{AudioSystem.write(it,AudioFileFormat.Type.WAVE,connectFixture)}
            val info=ConnectTrack(connectTrackId("silent-fixture"),"Silent fixture",durationMs=3000,extension="wav")
            DesktopConnectAudio{ "" }.use{audio->
                audio.load(ConnectDownload(connectFixture,ConnectMetadata(info),TrackImport.hash(connectFixture)),0)
                audio.setVolume(0f);audio.setPlaying(true)
                val end=System.nanoTime()+10_000_000_000L
                while(audio.positionMs()<300&&System.nanoTime()<end)Thread.sleep(25)
                check(audio.positionMs()>=300){"Connect WASAPI output failed"}
                audio.setPlaying(false);audio.seek(1200);check(audio.positionMs()==1200L)
                println("Connect silent WASAPI playback and seek verified")
            }
            val first=silentTrack("first");val second=silentTrack("second")
            store.add(listOf(first,second));store.prefs{it.copy(crossfadeMs=500L)}
            fun await(label:String,condition:()->Boolean){
                val end=System.nanoTime()+12_000_000_000L
                while(!condition()&&System.nanoTime()<end)Thread.sleep(25)
                check(condition()){label}
            }
            DesktopPlayback(store).use{player->
                player.play(first,listOf(first,second))
                await("WASAPI playback position"){player.state.value.positionMs>=300}
                player.toggle();check(!player.state.value.playing)
                player.seek(1200);check(!player.state.value.playing);Thread.sleep(150);check(player.state.value.positionMs==1200L);player.toggle()
                await("WASAPI automatic transition"){player.state.value.track?.id==second.id}
                check(player.state.value.error==null)
                player.stop();player.seek(750);check(!player.state.value.playing&&player.state.value.positionMs==750L)
                player.playQueueItem(first.id);check(player.state.value.queue==listOf(first.id,second.id))
                await("Queue selection resumes playback"){player.state.value.track?.id==first.id&&player.state.value.positionMs>=250}
            }
        }
        println("Desktop smoke: FFmpeg, FAUST, SotF, AutoEQ, DPAPI, metadata, decode, Audio DNA, ZIP, Android folder, Whisper CLI"+(if(device)", WASAPI playback/seek/crossfade" else "")+" verified")
    }
}
