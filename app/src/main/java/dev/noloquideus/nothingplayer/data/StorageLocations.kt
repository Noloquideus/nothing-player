package dev.noloquideus.nothingplayer.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import java.io.File


class StorageLocations(private val context: Context) {
    private val paths = context.getSharedPreferences(PATHS, Context.MODE_PRIVATE)
    private val backups = context.getSharedPreferences(BACKUP_PREFS, Context.MODE_PRIVATE)


    fun libraryTree(): Uri? = stored(paths, LIBRARY)


    fun downloadsTree(): Uri? = stored(paths, DOWNLOADS)


    fun backupTree(): Uri? = stored(backups, BACKUP_DESTINATION)


    fun libraryLabel(): String = folderName(libraryTree()) ?: "App storage"


    fun downloadsLabel(): String = folderName(downloadsTree()) ?: "Download/Nothing Player"


    fun backupLabel(): String = folderName(backupTree()) ?: "Not selected"


    fun libraryPath(): String = treePath(libraryTree()) ?: privateLibrary().absolutePath


    fun downloadsPath(): String = treePath(downloadsTree())
        ?: File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Nothing Player").absolutePath


    fun backupPath(): String = treePath(backupTree()) ?: "Not selected"


    fun privateLibrary(): File = File(context.filesDir, "music").apply { mkdirs() }


    fun downloadsRelativePath(): String = Environment.DIRECTORY_DOWNLOADS + "/Nothing Player/"


    fun setLibraryTree(uri: Uri) {
        paths.edit().putString(LIBRARY, uri.toString()).apply()
    }


    fun setDownloadsTree(uri: Uri) {
        paths.edit().putString(DOWNLOADS, uri.toString()).apply()
    }


    fun setBackupTree(uri: Uri) {
        backups.edit().putString(BACKUP_DESTINATION, uri.toString()).apply()
    }


    fun sameTree(first: Uri?, second: Uri?): Boolean {
        val left = first?.let(::identity)
        val right = second?.let(::identity)
        if (left != null && right != null) return foldersSame(left, right)
        return first != null && first == second
    }


    fun overlaps(first: Uri?, second: Uri): Boolean {
        val left = first?.let(::identity) ?: return false
        val right = identity(second) ?: return false
        return foldersConflict(left, right)
    }


    fun matchesCurrent(kind: StorageMoveKind, uri: Uri): Boolean {
        val current = currentTree(kind)
        if (current != null) return sameTree(current, uri)
        if (kind != StorageMoveKind.SAVED) return false
        val next = identity(uri) ?: return false
        return foldersSame(next, defaultDownloadsIdentity())
    }


    fun conflictsWithOtherStorage(kind: StorageMoveKind, uri: Uri): Boolean {
        val next = identity(uri) ?: return false
        return occupied(kind).any { foldersConflict(next, it) }
    }


    fun identity(uri: Uri): FolderIdentity? = runCatching {
        FolderIdentity(uri.authority.orEmpty(), DocumentsContract.getTreeDocumentId(uri))
    }.getOrNull()


    private fun currentTree(kind: StorageMoveKind): Uri? = when (kind) {
        StorageMoveKind.LIBRARY -> libraryTree()
        StorageMoveKind.SAVED -> downloadsTree()
        StorageMoveKind.BACKUP -> backupTree()
    }


    private fun occupied(kind: StorageMoveKind): List<FolderIdentity> = buildList {
        if (kind != StorageMoveKind.LIBRARY) libraryTree()?.let { identity(it)?.let(::add) }
        if (kind != StorageMoveKind.SAVED) add(downloadsTree()?.let(::identity) ?: defaultDownloadsIdentity())
        if (kind != StorageMoveKind.BACKUP) backupTree()?.let { identity(it)?.let(::add) }
    }


    fun tree(uri: Uri): DocumentFile = requireNotNull(DocumentFile.fromTreeUri(context, uri)) { "Folder unavailable" }


    fun owns(tree: Uri?, file: Uri): Boolean {
        if (tree == null) return false
        return runCatching {
            ownsDocument(
                tree.authority.orEmpty(),
                DocumentsContract.getTreeDocumentId(tree),
                file.authority.orEmpty(),
                DocumentsContract.getDocumentId(file),
            )
        }.getOrDefault(false)
    }


    fun conflictsWithCurrent(kind: StorageMoveKind, uri: Uri): Boolean {
        val current = currentTree(kind)
        if (current != null) return overlaps(current, uri) && !sameTree(current, uri)
        if (kind != StorageMoveKind.SAVED) return false
        val next = identity(uri) ?: return false
        return foldersConflict(next, defaultDownloadsIdentity()) && !foldersSame(next, defaultDownloadsIdentity())
    }


    fun parent(tree: Uri, file: Uri): Uri? = runCatching {
        val id = DocumentsContract.getDocumentId(file)
        val parent = id.substringBeforeLast('/')
        if (parent == id) null else DocumentsContract.buildDocumentUriUsingTree(tree, parent)
    }.getOrNull()


    private fun stored(preferences: android.content.SharedPreferences, key: String): Uri? =
        preferences.getString(key, null)?.takeIf { it.startsWith("content:") }?.let(Uri::parse)


    private fun folderName(uri: Uri?): String? = uri?.let { DocumentFile.fromTreeUri(context, it)?.name?.takeIf(String::isNotBlank) }


    private fun treePath(uri: Uri?): String? {
        if (uri == null) return null
        val id = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return folderName(uri)
        val split = id.split(':', limit = 2)
        if (split.size != 2) return folderName(uri) ?: uri.toString()
        val root = if (split[0].equals("primary", true)) Environment.getExternalStorageDirectory() else File("/storage/${split[0]}")
        return if (split[1].isBlank()) root.absolutePath else File(root, split[1]).absolutePath
    }


    companion object {
        const val BACKUP_PREFS = "backup_recovery"
        const val BACKUP_DESTINATION = "destination"
        private const val PATHS = "storage_paths"
        private const val LIBRARY = "library_tree"
        private const val DOWNLOADS = "downloads_tree"
    }
}


internal fun storageMessage(message: String): String {
    val moved = Regex("^Moved (\\d+) (library files|saved files|backup folders)$").matchEntire(message)
    if (moved != null) return dev.noloquideus.nothingplayer.settings.trNow("Moved %d ${moved.groupValues[2]}").format(moved.groupValues[1].toInt())
    return dev.noloquideus.nothingplayer.settings.trNow(message)
}


internal fun Context.persistTree(uri: Uri) {
    contentResolver.takePersistableUriPermission(
        uri,
        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
    )
}


internal fun Context.copyToDocument(source: java.io.InputStream, destination: Uri) {
    source.use { input ->
        requireNotNull(contentResolver.openOutputStream(destination, "w")) { "Cannot write file" }.use { input.copyTo(it) }
    }
}
