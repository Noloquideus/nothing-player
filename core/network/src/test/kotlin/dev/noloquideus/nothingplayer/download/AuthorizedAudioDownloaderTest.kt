package dev.noloquideus.nothingplayer.download
import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress
import java.io.File

class AuthorizedAudioDownloaderTest {
    @Test fun refusesLocalAndNonPublicAddresses() {
        for (ip in listOf("127.0.0.1", "10.1.2.3", "172.16.0.3", "192.168.1.3", "100.64.1.1",
            "169.254.169.254", "0.0.0.0", "224.1.2.3", "::1", "fc00::1", "fe80::1", "2001:db8::1")) {
            assertFalse(ip, isPublicAddress(InetAddress.getByName(ip)))
        }
        assertTrue(isPublicAddress(InetAddress.getByName("8.8.8.8")))
        assertTrue(isPublicAddress(InetAddress.getByName("2606:4700::1111")))
    }

    @Test fun keepsActualFormatAndRejectsHtml() {
        val file = File.createTempFile("audio-format", ".audio")
        try {
            for ((head, ext) in listOf("ID3" to "mp3", "fLaC" to "flac", "OggS" to "ogg", "RIFF0000WAVE" to "wav", "0000ftyp" to "m4a", "<html>" to null)) {
                file.writeBytes(head.padEnd(16, '0').toByteArray())
                assertEquals(head, ext, audioExtension(file))
            }
        } finally { file.delete() }
    }
}
