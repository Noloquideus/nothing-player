package dev.noloquideus.nothingplayer.desktop

import com.sun.net.httpserver.HttpServer
import dev.noloquideus.nothingplayer.remote.LibraryImportClient
import dev.noloquideus.nothingplayer.remote.DirectLibraryImport
import kotlinx.coroutines.*
import java.net.InetSocketAddress
import java.net.InetAddress
import java.net.URI
import java.awt.Desktop
import java.util.concurrent.TimeUnit
import java.util.concurrent.CompletableFuture

object DesktopLibraryImport {
    const val SPOTIFY_REDIRECT="http://127.0.0.1:8765/callback"
    suspend fun spotify(clientId:String):DirectLibraryImport=withContext(Dispatchers.IO){
        val client=LibraryImportClient()
        val auth=client.spotifyAuthorizationForRedirect(clientId,SPOTIFY_REDIRECT)
        val result=CompletableFuture<String>()
        val server=HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"),8765),0)
        server.createContext("/callback"){exchange->
            val reply=try{
                require(exchange.requestMethod=="GET"&&exchange.requestURI.path=="/callback")
                val code=client.validateCallback(auth,SPOTIFY_REDIRECT+"?"+exchange.requestURI.rawQuery.orEmpty())
                result.complete(code)
                "Nothing Player authorization completed. You can close this window."
            }catch(e:Exception){"Invalid or expired callback. Return to Nothing Player."}
            exchange.responseHeaders.set("Content-Type","text/plain; charset=utf-8")
            exchange.responseHeaders.set("Cache-Control","no-store")
            val bytes=reply.toByteArray();exchange.sendResponseHeaders(200,bytes.size.toLong());exchange.responseBody.use{it.write(bytes)}
        }
        server.start()
        try{
            Desktop.getDesktop().browse(URI(auth.url))
            val deadline=System.nanoTime()+TimeUnit.MINUTES.toNanos(5)
            while(!result.isDone&&System.nanoTime()<deadline){ensureActive();delay(100)}
            val code=if(result.isDone)result.get()else error("Spotify sign-in timed out")
            client.importSpotify(auth,code)
        }finally{server.stop(0)}
    }
}
