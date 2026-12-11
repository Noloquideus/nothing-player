package com.mrsep.musicrecognizer.core.recognition.shazam

/** JNI bridge retained under Audile's original package for the GPL SongRec module. */
object SongRecSignature {
    init { System.loadLibrary("songrecfp") }

    @JvmStatic external fun fromPcm16Mono16kHz(samples: ShortArray): String
}
