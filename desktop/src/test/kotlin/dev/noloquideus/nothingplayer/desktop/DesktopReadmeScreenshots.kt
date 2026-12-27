package dev.noloquideus.nothingplayer.desktop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsCodec
import dev.noloquideus.nothingplayer.glyph.AudioAnalysisFrame
import dev.noloquideus.nothingplayer.glyph.LiveCoverBands
import dev.noloquideus.nothingplayer.remote.RemoteMusicClient
import org.jetbrains.skia.EncodedImageFormat
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import kotlin.math.*

/** Renders the real desktop composition, not a mock-up. No window and no audio are opened. */
object DesktopReadmeScreenshots {
    private const val WIDTH = 1600
    private const val HEIGHT = 1000

    @OptIn(ExperimentalComposeUiApi::class)
    @JvmStatic fun main(args: Array<String>) {
        require(args.size == 1) { "Expected screenshot output directory" }
        val output = File(args.single()).apply { mkdirs() }
        val root = Files.createTempDirectory("nothing-player-readme-fixture").toFile()
        try {
            DesktopRuntime.initialize()
            LibraryStore(root).use { store ->
                val tracks = populate(store)
                DesktopPlayback(store).use { player ->
                    val remote = RemoteMusicClient(DesktopAccountStore(root))
                    val preview = DesktopPlaybackState(
                        track = tracks[0], playing = true, positionMs = 95_000,
                        queue = tracks.map { it.id },
                        signal = AudioAnalysisFrame(
                            spectrum = List(48) { i -> (.38 + .29 * sin(i * .49) + .17 * sin(i * 1.18)).coerceIn(0.04, .98).toFloat() },
                            waveform = List(96) { i -> (.6 * sin(i * .28) + .25 * sin(i * .71)).toFloat() },
                            bass = .62f, mid = .48f, treble = .41f, rms = .34f, peak = .84f, bpm = 110f,
                            coverBands = LiveCoverBands(.62f,.48f,.78f), positionMs = 95_000L
                        ),
                        peak = .84f, rms = .34f, gainDb = -1.7f
                    )
                    val screens = linkedMapOf(
                        "Library" to "desktop-library.png",
                        "Now playing" to "desktop-now-playing.png",
                        "Queue" to "desktop-queue.png",
                        "Studio" to "desktop-studio.png",
                        "Glyph Studio" to "desktop-glyph-studio.png",
                        "Listening Wrapped" to "desktop-listening-wrapped.png",
                    )
                    for ((page, filename) in screens) {
                        val scene = ImageComposeScene(WIDTH, HEIGHT, density = Density(1f)) {
                            DesktopApp(store, player, remote, initialPage = page, previewPlayback = preview)
                        }
                        try {
                            // Allow artwork loading, scroll and animation transitions to establish a real settled frame.
                            repeat(24) { scene.render(System.nanoTime()).close(); Thread.sleep(45) }
                            val image = scene.render(System.nanoTime())
                            try {
                                val data = checkNotNull(image.encodeToData(EncodedImageFormat.PNG))
                                try { File(output, filename).writeBytes(data.bytes) } finally { data.close() }
                            } finally { image.close() }
                            println("Captured actual Compose UI: $page -> $filename")
                        } finally { scene.close() }
                    }
                }
            }
        } finally { root.deleteRecursively() }
    }

    private fun populate(store: LibraryStore): List<DesktopTrack> {
        val fixture = listOf(
            Triple("Afterglow", "Signal Garden", "Night Geometry"),
            Triple("Blue Hour", "Aerial Forms", "Cloud Atlas"),
            Triple("Carbon Bloom", "Signal Garden", "Night Geometry"),
            Triple("Distant Lights", "North Meridian", "Soft Focus"),
            Triple("Echo Field", "Delta Archive", "Frequency Maps"),
            Triple("Glass Skyline", "North Meridian", "Soft Focus"),
            Triple("Halation", "Aerial Forms", "Cloud Atlas"),
            Triple("Infrared", "Delta Archive", "Frequency Maps"),
            Triple("Lunar Current", "Signal Garden", "Night Geometry"),
            Triple("Midnight Relay", "Vector Phase", "Static Motion"),
            Triple("Orbit Lines", "Vector Phase", "Static Motion"),
            Triple("Quiet Current", "Aerial Forms", "Cloud Atlas"),
            Triple("Silver Trace", "North Meridian", "Soft Focus"),
            Triple("Terminal Bloom", "Delta Archive", "Frequency Maps"),
        )
        // Metadata and artwork are invented. Placeholder files contain only silence, never recordings.
        val lyrics = listOf(
            "[00:20.00]A line of light across the floor",
            "[00:42.00]The quiet city folds into the sky",
            "[01:02.00]Small circles drift beyond the door",
            "[01:26.00]We follow where the afterglow arrives",
            "[01:48.00]The horizon opens, slow and clear",
            "[02:10.00]A distant signal draws the night",
            "[02:40.00]Let every passing moment disappear",
            "[03:00.00]Until the morning fills the light",
        )
        val tracks = fixture.mapIndexed { i, (title, artist, album) ->
            val file = File(store.root,"fixture-$i.wav")
            val format = AudioFormat(48_000f,16,2,true,false)
            AudioInputStream(ByteArray(4800*4).inputStream(),format,4800L).use { AudioSystem.write(it, AudioFileFormat.Type.WAVE,file) }
            val cover = File(store.root,"cover-$i.png")
            drawCover(cover, i)
            DesktopTrack(
                id = "fixture-$i", address = file.absolutePath, title = title, artist = artist, album = album,
                durationMs = (228_000L - i*2_730L + (i%3)*15_000L), cover = cover.absolutePath,
                genre = "Electronic", lrc = lyrics.joinToString("\n"), lyrics = lyrics.map { it.substringAfter(']') }.joinToString("\n"),
                totalPlayedMs = 900_000L + i*154_000L, playCount = 5+i, lufs = -13.6f - (i%4)*1.1f, truePeak = -1.3f,
            )
        }
        store.add(tracks)
        store.update { library ->
            val today = java.time.LocalDate.now()
            val history = tracks.flatMapIndexed { i, track -> (0..6).map { day -> ListeningDay(today.minusDays(day.toLong()).toString(),track.id, (100_000L + (i*18_000 + day*8_000)%120_000L) * listOf(4,2,5,3,7,5,2)[day] / 4, i%3+1) } }
            val eq = EqualizerSettings(enabled = true, preset = EqualizerPreset.CUSTOM,
                gains = listOf(.35f,.48f,.25f,.08f,-.12f,-.08f,.1f,.2f,.15f,.05f), preampDb = -1.5f,
                bassBoostDb = 2f, clarityEnabled = true, limiterEnabled = true)
            library.copy(playlists = listOf(
                DesktopPlaylist(name = "Late night rotation", tracks = tracks.take(7).map { it.id }),
                DesktopPlaylist(name = "Focus mode", tracks = tracks.filterIndexed { i,_ -> i%2 == 0 }.map { it.id })
            ), history = history, prefs = library.prefs.copy(eq = EqualizerSettingsCodec.encode(eq), smartGain = true,
                glyphMode = "WAVE", liveCoverStyle = "HALO", progressStyle = "WAVEFORM", reactionMode = "ALL", crossfadeMs = 1200,
                volume = .7f))
        }
        return tracks
    }

    /** Dot-matrix abstract art made for this fixture; the same actual artwork is shown by the player. */
    private fun drawCover(file: File, variant: Int) {
        val size = 440
        val art = BufferedImage(size,size,BufferedImage.TYPE_INT_RGB)
        val g = art.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = Color(11,11,13); g.fillRect(0,0,size,size)
        val accent = listOf(Color(248,40,44),Color(111,185,219),Color(230,189,102),Color(164,145,236),Color(235,235,229))[variant%5]
        for (y in 14 until size-10 step 10) for (x in 14 until size-10 step 10) {
            val dx = (x-size/2.0)/(size/2.0)
            val dy = (y-size/2.0)/(size/2.0)
            val r = sqrt(dx*dx+dy*dy)
            val theta = atan2(dy,dx)
            val wave = when (variant%4) {
                0 -> sin(r*27 + sin(theta*6)*1.8) * (1-r).coerceIn(0.0,1.0)*1.7
                1 -> cos((dx*dx-dy*dy)*15 + sin(dx*5)*3)*(1-r*.5)
                2 -> sin((dx+dy)*14 + cos(r*15))*exp(-r*r*1.1)
                else -> cos(theta*7 + r*22)*(1-r*.75)
            }
            if(wave > -.32 && r<.96){
                val intensity = ((wave + .45)/1.25).coerceIn(.08,1.0)
                val radius = (2.1+intensity*5.7).toInt()
                g.color = Color((accent.red*intensity).toInt(), (accent.green*intensity).toInt(), (accent.blue*intensity).toInt())
                g.fillOval(x-radius/2,y-radius/2,radius,radius)
            }
        }
        g.color = Color(235,235,235)
        g.font = java.awt.Font("Monospaced",java.awt.Font.BOLD,17)
        g.drawString("SG / %02d".format(variant+1),22,34)
        g.color = Color(145,145,150); g.font = java.awt.Font("Monospaced",java.awt.Font.PLAIN,11)
        g.drawString("NOTHING / FIXTURE SERIES",22,size-19)
        g.dispose()
        ImageIO.write(art,"png",file)
    }
}
