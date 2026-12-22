package dev.noloquideus.nothingplayer.data

import android.content.Context
import java.io.File


class StorageOwnership(context: Context) {
    private val file = File(context.filesDir, "managed-files.txt")


    fun remember(value: String?) {
        val key = value?.takeIf { it.isNotBlank() } ?: return
        synchronized(lock) {
            if (key in read()) return
            file.appendText(key + "\n")
        }
    }


    fun read(): Set<String> {
        if (!file.isFile) return emptySet()
        return file.readLines().filter { it.isNotBlank() }.toSet()
    }


    fun replace(previous: String, next: String) {
        if (previous.isBlank() || next.isBlank() || previous == next) return
        synchronized(lock) {
            val values = read().toMutableSet()
            values.remove(previous)
            values.add(next)
            file.writeText(values.joinToString("\n", postfix = if (values.isEmpty()) "" else "\n"))
        }
    }


    companion object {
        private val lock = Any()
    }
}
