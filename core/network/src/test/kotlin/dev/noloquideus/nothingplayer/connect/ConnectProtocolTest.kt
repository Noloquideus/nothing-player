package dev.noloquideus.nothingplayer.connect

import org.junit.Test
import org.junit.Assert.*
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

class ConnectProtocolTest {
    private val bytes = ByteArray(150000) { (it % 256).toByte() }
    private val track = ConnectTrack(connectTrackId("fixture"),"Synthetic fixture",durationMs=120000,extension="wav")
    private val provider = object : ConnectProvider {
        override fun playback() = ConnectPlayback(track,true,2000)
        override fun catalog() = listOf(track)
        override fun source(id: String, forListening: Boolean) = if(id==track.id) ConnectSource(ConnectMetadata(track,lyrics="Original fixture"),bytes::inputStream) else null
    }
    @Test fun encryptedRoomAndFileTransfer() {
        val root = Files.createTempDirectory("connect-test").toFile()
        try {
            ConnectHost("127.0.0.1",provider).use { host ->
                val code = host.invite.encode()
                assertFalse(host.invite.toString().contains(host.invite.token))
                assertTrue(connectQr(code).size > 10)
                ConnectClient(ConnectInvite.parse(code),"Fixture device").use { client ->
                    assertEquals(track,client.state().state.track)
                    assertEquals(listOf(track),client.catalog())
                    client.download(track.id,false,root).use { result ->
                        assertArrayEquals(bytes,result.file.readBytes())
                        assertEquals("Original fixture",result.metadata.lyrics)
                        assertEquals(MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)},result.sha256)
                    }
                    assertEquals(0,root.listFiles()!!.size)
                    assertEquals(1,host.peers().size)
                    host.revoke(host.peers().single().id)
                    assertTrue(runCatching { client.state() }.isFailure)
                }
                ConnectClient(host.invite.copy(token="0".repeat(64)),"Invalid").use {
                    assertTrue(runCatching { it.state() }.isFailure)
                }
                ConnectClient(host.invite.copy(pin="0".repeat(64)),"Wrong pin").use {
                    assertTrue(runCatching { it.state() }.isFailure)
                }
                ConnectClient(host.invite,"Another").use {
                    assertTrue(runCatching { it.download("../file",true,root) }.isFailure)
                    assertTrue(runCatching { it.download(connectTrackId("not shared"),false,root) }.isFailure)
                }
            }
        } finally { root.deleteRecursively() }
    }
    @Test fun monotonicPositionsAndCalibration() {
        val snapshot = ConnectTimedPlayback(ConnectPlayback(track,true,1000),1_000_000_000,20)
        assertEquals(1210,snapshot.position(1_200_000_000))
        assertEquals(1110,snapshot.position(1_200_000_000,100))
        assertEquals(1000,snapshot.copy(state=snapshot.state.copy(playing=false)).position(1_200_000_000))
        assertTrue(runCatching { ConnectInvite("8.8.8.8",12345,"0".repeat(64),"0".repeat(64)) }.isFailure)
    }
}
