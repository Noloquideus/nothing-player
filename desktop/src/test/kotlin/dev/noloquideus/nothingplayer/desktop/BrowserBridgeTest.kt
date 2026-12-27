package dev.noloquideus.nothingplayer.desktop

import kotlinx.serialization.json.*
import java.io.*
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test

class BrowserBridgeTest {
    private fun request(action:String,extra:Pair<String,JsonElement>?=null)=buildJsonObject{put("version",1);put("action",action);extra?.let{put(it.first,it.second)}}
    private fun readResponse(input:DataInputStream):JsonObject{val len=input.readInt();require(len in 1..524288);return Json.parseToJsonElement(input.readNBytes(len).toString(Charsets.UTF_8)).jsonObject}
    private fun call(root:File,command:JsonObject,authorized:Boolean=true):JsonObject?{
        val endpoint=File(root,"browser-bridge/endpoint").readLines()
        Socket("127.0.0.1",endpoint[0].toInt()).use{socket->
            socket.soTimeout=2000
            val bytes=command.toString().toByteArray()
            DataOutputStream(socket.getOutputStream()).apply{write((if(authorized)endpoint[1] else "0".repeat(64)).toByteArray());writeInt(bytes.size);write(bytes);flush()}
            if(!authorized)return try{readResponse(DataInputStream(socket.getInputStream()))}catch(_:EOFException){null}
            return readResponse(DataInputStream(socket.getInputStream()))
        }
    }
    @Test fun connectionIsAuthenticatedOptInAndCommandSetIsBounded(){
        val root=Files.createTempDirectory("nothing-browser-test").toFile()
        LibraryStore(root).use{store->DesktopPlayback(store).use{player->
            assertFalse(store.state.value.prefs.browserBridgeEnabled)
            val track=DesktopTrack("fixture","C:/not-exposed/fixture.wav","Fixture title","Fixture artist",lrc="[00:00.00]Original fixture text")
            store.add(listOf(track));var page:String?=null
            val bridge=BrowserBridgeCommands(store,player){page=it}
            BrowserBridgeServer(root,bridge::dispatch).use{
                assertNull(call(root,request("volume","value" to JsonPrimitive(.1)),false));assertEquals(.7f,store.state.value.prefs.volume,1e-5f)
                val result=call(root,request("search","query" to JsonPrimitive("fixture")))!!
                assertTrue(result["ok"]!!.jsonPrimitive.boolean);assertFalse(result.toString().contains("not-exposed"));assertTrue(result.toString().contains("Fixture artist"))
                assertFalse(call(root,request("delete_file"))!!["ok"]!!.jsonPrimitive.boolean)
                assertFalse(call(root,request("volume","value" to JsonPrimitive(2)))!!["ok"]!!.jsonPrimitive.boolean)
                assertTrue(call(root,request("volume","value" to JsonPrimitive(.32)))!!["ok"]!!.jsonPrimitive.boolean);assertEquals(.32f,store.state.value.prefs.volume,1e-5f)
                assertFalse(call(root,request("show","page" to JsonPrimitive("Settings")))!!["ok"]!!.jsonPrimitive.boolean)
                assertTrue(call(root,request("show","page" to JsonPrimitive("Recognize")))!!["ok"]!!.jsonPrimitive.boolean);assertEquals("Recognize",page)
                assertFalse(call(root,request("play","id" to JsonPrimitive("fixture")))!!["ok"]!!.jsonPrimitive.boolean)
                assertTrue(runCatching{BrowserBridgeServer(root,bridge::dispatch).close()}.isFailure)
            }
            assertFalse(File(root,"browser-bridge/endpoint").exists())
        }}
    }
    @Test fun packagedNativeHostRelaysOnlyTheLocalProtocol(){
        val local=Files.createTempDirectory("nothing-native-host-test").toFile();val root=File(local,"NothingPlayer")
        val host=File(DesktopRuntime.directory,"nothing_browser_host.exe")
        // Unix-only unit execution has no Windows host; release packaging checks it separately.
        if(!System.getProperty("os.name").startsWith("Windows"))return
        assertTrue("Native host must be prepared before desktop tests",host.isFile)
        LibraryStore(root).use{store->DesktopPlayback(store).use{player->
            val commands=BrowserBridgeCommands(store,player){}
            BrowserBridgeServer(root,commands::dispatch).use{
                val process=ProcessBuilder(host.absolutePath).apply{environment()["LOCALAPPDATA"]=local.absolutePath}.redirectError(ProcessBuilder.Redirect.DISCARD).start()
                try{
                    val payload=request("volume","value" to JsonPrimitive(.41)).toString().toByteArray()
                    process.outputStream.use{out->out.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(payload.size).array());out.write(payload);out.flush()}
                    assertTrue("Native host must exit after EOF",process.waitFor(5,TimeUnit.SECONDS))
                    val response=process.inputStream.readBytes();assertTrue("Native host must return a frame",response.size>4)
                    val size=ByteBuffer.wrap(response,0,4).order(ByteOrder.LITTLE_ENDIAN).int;assertEquals(response.size-4,size)
                    assertTrue(Json.parseToJsonElement(response.copyOfRange(4,response.size).toString(Charsets.UTF_8)).jsonObject["ok"]!!.jsonPrimitive.boolean)
                    assertEquals(.41f,store.state.value.prefs.volume,1e-5f)
                }finally{if(process.isAlive)process.destroyForcibly()}
            }
        }}
    }
}
