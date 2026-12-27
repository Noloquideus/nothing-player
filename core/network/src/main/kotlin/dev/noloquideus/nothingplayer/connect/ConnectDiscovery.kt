package dev.noloquideus.nothingplayer.connect

import java.net.*
import java.util.Collections
import kotlin.concurrent.thread

/** Unauthenticated local discovery is only a hint, never a pairing credential. */
private const val DISCOVERY_PORT=41757
private val query="NOTHING-CONNECT/1?".toByteArray(Charsets.US_ASCII)
data class DiscoveredConnectRoom(val address:String,val port:Int)
internal class ConnectDiscoveryBeacon(private val invite:ConnectInvite):AutoCloseable {
    private val socket=DatagramSocket(null).apply { reuseAddress=true;bind(InetSocketAddress(DISCOVERY_PORT));soTimeout=500 }
    @Volatile private var closed=false
    private val listener=thread(isDaemon=true,name="connect-discovery"){
        val response="NOTHING-CONNECT/1!"+invite.port
        while(!closed){
            val packet=DatagramPacket(ByteArray(64),64)
            try{
                socket.receive(packet)
                if(!packet.address.isSiteLocalAddress&&!packet.address.isLinkLocalAddress&&!packet.address.isLoopbackAddress)continue
                if(!packet.data.copyOf(packet.length).contentEquals(query))continue
                // No token, certificate, device name or library metadata is exposed.
                val bytes=response.toByteArray(Charsets.US_ASCII)
                socket.send(DatagramPacket(bytes,bytes.size,packet.address,packet.port))
            }catch(_:SocketTimeoutException){}catch(_:Exception){if(closed)break}
        }
    }
    override fun close(){closed=true;socket.close()}
}
fun discoverConnectRooms(timeoutMs:Int=1100):List<DiscoveredConnectRoom>{
    require(timeoutMs in 100..4000)
    val addresses=Collections.list(NetworkInterface.getNetworkInterfaces()).filter{it.isUp&&!it.isLoopback}.flatMap{it.interfaceAddresses}
        .filter{it.address.isSiteLocalAddress||it.address.isLinkLocalAddress}.mapNotNull{it.broadcast}.distinct()
    val found=linkedSetOf<DiscoveredConnectRoom>()
    DatagramSocket().use{socket->
        socket.broadcast=true;socket.soTimeout=150
        addresses.forEach { address -> runCatching { socket.send(DatagramPacket(query,query.size,address,DISCOVERY_PORT)) } }
        if(addresses.isEmpty())return emptyList()
        val end=System.nanoTime()+timeoutMs*1_000_000L
        while(System.nanoTime()<end&&found.size<32){
            val packet=DatagramPacket(ByteArray(64),64)
            try{
                socket.receive(packet)
                if(!packet.address.isSiteLocalAddress&&!packet.address.isLinkLocalAddress)continue
                val raw=String(packet.data,0,packet.length,Charsets.US_ASCII)
                if(raw.startsWith("NOTHING-CONNECT/1!")){
                    val port=raw.substringAfter('!').toIntOrNull()?.takeIf{it in 1..65535}?:continue
                    found+=DiscoveredConnectRoom(packet.address.hostAddress,port)
                }
            }catch(_:SocketTimeoutException){}
        }
    }
    return found.toList()
}
