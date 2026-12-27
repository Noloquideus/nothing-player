package dev.noloquideus.nothingplayer.connect

import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class ConnectSessionTest {
    private class FakeAudio: ConnectAudio {
        var current: String?=null
        var position=0L
        var playingNow=false
        var wasStopped=false
        override fun load(download:ConnectDownload,positionMs:Long){current=download.metadata.track.id;position=positionMs}
        override fun positionMs()=position
        override fun isReady()=current!=null
        override fun seek(positionMs:Long){position=positionMs}
        override fun setPlaying(playing:Boolean){this.playingNow=playing}
        override fun setRate(rate:Float){}
        override fun setVolume(volume:Float){}
        override fun stop(){current=null;playingNow=false;wasStopped=true}
    }
    private suspend fun eventually(predicate:()->Boolean){withTimeout(12000){while(!predicate())delay(30)}}
    @Test fun guestsFollowHostAndReceiveOnlyAfterExplicitAction()=runBlocking{
        val a=ConnectTrack(connectTrackId("one"),"Fixture 1",durationMs=120000,extension="wav")
        val b=ConnectTrack(connectTrackId("two"),"Fixture 2",durationMs=120000,extension="wav")
        val now=AtomicReference(ConnectPlayback(a,true,4000,nextTrack=b))
        val requested=ConcurrentHashMap.newKeySet<String>()
        val provider=object:ConnectProvider{
            override fun playback()=now.get()
            override fun catalog()=listOf(a,b)
            override fun source(id:String,forListening:Boolean):ConnectSource?{
                val item=listOf(a,b).firstOrNull{it.id==id}?:return null
                requested.add(id)
                return ConnectSource(ConnectMetadata(item,lyrics="Original test text"),{ByteArray(8192){1}.inputStream()})
            }
        }
        val root=Files.createTempDirectory("connect-session").toFile()
        val first=FakeAudio();val second=FakeAudio()
        val imported=mutableListOf<String>()
        val host=ConnectSession(this,root.resolve("host"),"Host",FakeAudio(),{false},{})
        val guest=ConnectSession(this,root.resolve("one"),"Guest A",first,{imported+=it.metadata.track.id;true},{})
        val guest2=ConnectSession(this,root.resolve("two"),"Guest B",second,{false},{})
        try{
            host.startHost("127.0.0.1",provider)
            eventually{host.state.value.invitation!=null}
            val invite=host.state.value.invitation!!
            guest.join(invite);guest2.join(invite)
            eventually{guest.state.value.joined&&guest2.state.value.joined}
            assertEquals(2,guest.state.value.catalog.size)
            assertTrue(requested.isEmpty())
            guest.setListening(true);guest2.setListening(true)
            eventually{first.current==a.id&&first.playingNow&&second.current==a.id&&second.playingNow}
            eventually{b.id in requested}
            assertTrue(imported.isEmpty())
            now.set(ConnectPlayback(a,false,7000,nextTrack=b))
            eventually{!first.playingNow&&!second.playingNow}
            now.set(ConnectPlayback(b,true,10000))
            eventually{first.current==b.id&&second.current==b.id&&first.playingNow&&second.playingNow}
            guest.receive(listOf(a.id))
            eventually{imported==listOf(a.id)&&!guest.state.value.transfer}
            host.leave()
            eventually{!guest.state.value.joined&&!guest2.state.value.joined}
            assertTrue(first.wasStopped);assertTrue(second.wasStopped)
        }finally{guest.close();guest2.close();host.close();root.deleteRecursively()}
    }
}
