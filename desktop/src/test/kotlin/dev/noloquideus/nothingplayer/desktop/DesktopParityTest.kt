package dev.noloquideus.nothingplayer.desktop
import org.junit.Assert.*
import org.junit.Test
import dev.noloquideus.nothingplayer.playback.*
import dev.noloquideus.nothingplayer.glyph.*
import dev.noloquideus.nothingplayer.remote.LibraryImportClient
import java.nio.file.Files
import java.io.File

class DesktopParityTest {
    @Test fun crossfadeCurvesNeverIncreaseFullScaleSum(){
        for(curve in CrossfadePreset.entries){
            for(i in 0..100){
                val (a,b,g)=crossfadeGains(curve,i/100f)
                assertTrue(a>=0&&b>=0&&g>=0)
                assertTrue((a+b)*g<=1.00001f)
            }
            assertEquals(1f,crossfadeGains(curve,0f).first,1e-5f)
            assertEquals(1f,crossfadeGains(curve,1f).second,1e-5f)
        }
    }
    @Test fun allGlyphPatternsAndCustomMasksAreValid(){
        val signal=AudioAnalysisFrame(spectrum=List(48){.4f},waveform=List(96){.5f})
        GlyphMode.entries.forEach{mode->val f=glyphFrame(signal,mode,null);assertEquals(169,f.brightness.size);assertTrue(f.brightness.all{it.isFinite()&&it in 0f..1f})}
        val mask=CustomGlyphPreset("test","mask",List(169){if(it%2==0)1f else 0f},GlyphReaction.STATIC)
        assertEquals(mask.mask,glyphFrame(signal,GlyphMode.WAVE,mask).brightness)
    }
    @Test fun settingsAndTilesRoundTrip(){
        val root=Files.createTempDirectory("nothing-settings-test").toFile()
        val prefs=DesktopPrefs(language="RU",motionSettings=MotionSettings().withOverride(MotionEffect.PAGE,MotionOverride(durationMillis=600,curve=MotionCurve.LINEAR)),design=DesktopDesign(headers=mapOf("Library" to "MUSIC")),savedColors=listOf(0xff112233.toInt()),progressSegment="SQUARE")
        LibraryStore(root).use{it.prefs{prefs}}
        LibraryStore(root).use{
            assertEquals(prefs,it.state.value.prefs)
            assertEquals(600,it.state.value.prefs.motionSettings.duration(MotionEffect.PAGE))
            assertEquals(MotionSettings(),it.state.value.prefs.motionSettings.resetAll())
        }
    }
    @Test fun queueDiscoveryRespectsActualFiles(){
        val root=Files.createTempDirectory("nothing-queue-test").toFile()
        val a=DesktopTrack("a",File(root,"a.mp3").apply{writeText("fixture")}.path,"a",playCount=4)
        val b=DesktopTrack("b",File(root,"b.mp3").apply{writeText("fixture")}.path,"b",playCount=0)
        val missing=DesktopTrack("c",File(root,"c.mp3").path,"c")
        assertEquals(listOf("b","a"),queueOrder(listOf(a,b,missing),QueueKind.DISCOVERY,null,SoundTarget()).map{it.id})
        assertTrue(queueOrder(listOf(a,b),QueueKind.DNA,null,SoundTarget()).isEmpty())
    }
    @Test fun oauthRequiresCorrectStatePathAndPort(){
        val client=LibraryImportClient()
        val auth=client.spotifyAuthorizationForRedirect("abcdefghijklmnop",DesktopLibraryImport.SPOTIFY_REDIRECT)
        assertEquals("credential",client.validateCallback(auth,auth.redirectUri+"?state="+auth.state+"&code=credential"))
        listOf(auth.redirectUri+"?state=WRONG&code=credential","http://127.0.0.1:9999/callback?state="+auth.state+"&code=credential",auth.redirectUri+"?state="+auth.state+"&code=one&code=two").forEach{url->assertTrue(runCatching{client.validateCallback(auth,url)}.isFailure)}
    }
    @Test fun timestampFormattingAndVersionComparison(){
        val generated=GeneratedLyrics(listOf(GeneratedLine(62123,63700,"test")))
        assertEquals("[01:02.123]test",generated.lrc)
        assertTrue(WindowsUpdates.newer("v0.10.45","0.2.0"))
        assertFalse(WindowsUpdates.newer("v0.2.0","0.2.0"))
    }
}
