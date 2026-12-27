package dev.noloquideus.nothingplayer.connect

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.nio.file.Files

@RunWith(AndroidJUnit4::class)
class ConnectAndroidTest {
    @Test fun androidTlsPinAndVerifiedTransfer(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val root=Files.createTempDirectory(context.cacheDir.toPath(),"connect-fixture").toFile()
        val media=ByteArray(131100){(it%251).toByte()}
        val track=ConnectTrack(connectTrackId("android-test"),"Local fixture",durationMs=12000,extension="wav")
        val provider=object:ConnectProvider{
            override fun playback()=ConnectPlayback(track,true,600)
            override fun catalog()=listOf(track)
            override fun source(id:String,forListening:Boolean)=if(id==track.id)ConnectSource(ConnectMetadata(track,lyrics="Original fixture"),{media.inputStream()})else null
        }
        try{
            ConnectHost("127.0.0.1",provider).use{host->
                ConnectClient(ConnectInvite.parse(host.invite.encode()),"Android fixture").use{client->
                    assertEquals(track,client.state().state.track)
                    assertEquals(track,client.state().state.track) // persistent control socket
                    client.download(track.id,false,root).use{assertArrayEquals(media,it.file.readBytes())}
                    assertEquals(0,root.listFiles()!!.size)
                }
                ConnectClient(host.invite.copy(pin="0".repeat(64)),"Bad pin").use{assertTrue(runCatching{it.state()}.isFailure)}
            }
        }finally{root.deleteRecursively()}
    }
}
