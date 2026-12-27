package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import dev.noloquideus.nothingplayer.connect.*
import kotlinx.coroutines.*
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.nio.file.Files

/** Render actual Connect UI in isolated fixtures without broadcasting or playing audio. */
object ConnectVisualSmoke {
    @OptIn(ExperimentalComposeUiApi::class)
    @JvmStatic fun main(args: Array<String>) {
        val output=File(args.single()).apply{mkdirs()}
        val root=Files.createTempDirectory("nothing-connect-visual").toFile()
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val track=ConnectTrack(connectTrackId("fixture"),"Afterglow","Signal Garden",228_000,"flac","Night Geometry")
        val playback=ConnectPlayback(track,true,95_000)
        val invite=ConnectInvite("192.168.1.12",8443,"a".repeat(64),"b".repeat(64)).encode()
        val fixtures=mapOf(
            "idle" to ConnectRoomState(),
            "connecting" to ConnectRoomState(working=true,status="Connecting"),
            "host" to ConnectRoomState(invitation=invite,peers=listOf(ConnectPeer("fixture","Nothing Phone",0),ConnectPeer("fixture2","Windows Laptop",0)),current=playback,status="Hosting"),
            "guest" to ConnectRoomState(joined=true,listening=true,current=playback,catalog=listOf(track),rttMs=12,driftMs=18,transfer=true,transferStatus="Received 1/2",status="Synchronizing")
        )
        try{
            LibraryStore(root).use{store->
                DesktopPlayback(store).use{player->
                    DesktopConnect(store,player,scope).use{connect->
                        for((name,state) in fixtures){
                            for(width in listOf(980,560,360)){
                                val scene=ImageComposeScene(width,1200,density=Density(1f)){
                                    MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xffff101b),background=Background,surface=Panel,onSurface=Color.White,outline=Border)){
                                        androidx.compose.runtime.CompositionLocalProvider(LocalMotionSettings provides MotionSettings(systemAllowsMotion=false)){
                                            Box(Modifier.fillMaxSize().background(Background)){ConnectPage(connect,state)}
                                        }
                                    }
                                }
                                try{
                                    repeat(8){scene.render(System.nanoTime()).close();Thread.sleep(25)}
                                    val frame=scene.render(System.nanoTime())
                                    try{
                                        val png=checkNotNull(frame.encodeToData(EncodedImageFormat.PNG))
                                        try{File(output,"connect-$name-$width.png").writeBytes(png.bytes)}finally{png.close()}
                                    }finally{frame.close()}
                                }finally{scene.close()}
                            }
                        }
                    }
                }
            }
        }finally{scope.cancel();root.deleteRecursively()}
        println("Rendered 12 Connect state/width combinations")
    }
}