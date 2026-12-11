package dev.noloquideus.nothingplayer.lyrics

import android.content.Context
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class WhisperModelStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val directory = File(context.filesDir, DIRECTORY).apply { mkdirs() }

    fun selected(): WhisperModel = WhisperModel.parse(preferences.getString(KEY_SELECTED, WhisperModel.BASE.name))

    fun select(model: WhisperModel) {
        preferences.edit().putString(KEY_SELECTED, model.name).apply()
    }

    fun file(model: WhisperModel): File = File(directory, model.fileName)

    fun partialFile(model: WhisperModel): File = File(directory, "${model.fileName}.part")

    fun isInstalled(model: WhisperModel): Boolean = file(model).isFile && file(model).length() > MIN_MODEL_BYTES

    fun installedBytes(model: WhisperModel): Long = file(model).takeIf(File::isFile)?.length() ?: 0L

    fun delete(model: WhisperModel) {
        file(model).delete()
        partialFile(model).delete()
    }

    fun promotePartial(model: WhisperModel) {
        val source = partialFile(model)
        val target = file(model)
        require(source.isFile && source.length() > MIN_MODEL_BYTES) { "Downloaded model is incomplete" }
        try {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: Exception) {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    companion object {
        private const val PREFERENCES = "whisper_models"
        private const val DIRECTORY = "whisper-models"
        private const val KEY_SELECTED = "selected_model"
        private const val MIN_MODEL_BYTES = 1024L * 1024L
    }
}
