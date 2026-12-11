package dev.noloquideus.nothingplayer.recognition

object NativeChromaprint {
    init { System.loadLibrary("nothing_fingerprint") }

    external fun fingerprint(samples: ShortArray, sampleRate: Int): String?
}
