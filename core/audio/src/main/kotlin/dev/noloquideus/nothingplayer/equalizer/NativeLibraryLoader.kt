package dev.noloquideus.nothingplayer.equalizer

import java.io.File

/** Desktop uses explicitly packaged platform libraries; Android retains its normal JNI loader. */
object NativeLibraryLoader {
    fun load(name: String) {
        val directory = System.getProperty("nothing.native.dir")?.takeIf { it.isNotBlank() }
        if (directory == null) System.loadLibrary(name)
        else System.load(File(directory, System.mapLibraryName(name)).absolutePath)
    }
}
