package dev.noloquideus.nothingplayer.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest


internal class StorageRelocation(
    private val context: Context,
    private val database: AppDatabase,
    private val dao: TrackDao,
    private val variantDao: TrackAudioVariantDao,
    private val protection: LibraryProtection,
) {
    private val locations = StorageLocations(context)
    private val journal = File(context.filesDir, "storage-move.json")


    suspend fun preview(kind: StorageMoveKind, uri: Uri): StorageMovePreview = withContext(Dispatchers.IO) {
        guard(kind, uri)
        val planned = collect(kind)
        StorageMovePreview(planned.size, planned.sumOf { it.bytes.coerceAtLeast(0L) })
    }


    suspend fun move(kind: StorageMoveKind, uri: Uri): String = withContext(Dispatchers.IO) {
        guard(kind, uri)
        context.persistTree(uri)
        val planned = collect(kind)
        val state = MoveJournal(kind.name, uri.toString(), sourceTree(kind), "PREPARE", mutableListOf(), mutableListOf())
        write(state)
        try {
            copyAll(state, planned)
            state.stage = "VERIFY"
            write(state)
            state.entries.forEach { verify(it) }
            state.stage = "COMMIT"
            write(state)
        } catch (cancelled: CancellationException) {
            rollback(readJournal() ?: state)
            throw cancelled
        } catch (error: Exception) {
            rollback(readJournal() ?: state)
            throw error
        }
        finish(state)
        movedMessage(kind, state)
    }


    suspend fun recover() = withContext(Dispatchers.IO) {
        val state = readJournal() ?: return@withContext
        if (state.stage == "COMMIT" || state.stage == "CLEANUP") finish(state) else rollback(state)
    }


    private fun guard(kind: StorageMoveKind, uri: Uri) {
        if (locations.matchesCurrent(kind, uri)) error("Already using this folder")
        if (locations.conflictsWithOtherStorage(kind, uri)) error("This folder overlaps another storage folder")
    }


    private suspend fun copyAll(state: MoveJournal, planned: List<PlannedFile>) {
        val root = locations.tree(Uri.parse(state.destination))
        state.stage = "COPY"
        write(state)
        planned.forEach { item ->
            val destination = place(root, item.relative, mimeFor(item.relative.last().substringAfterLast('.', "")), state)
            val copied = copyVerified(item, destination)
            state.entries += MoveEntry(item.source, destination.toString(), copied, item.bytes, item.kind, item.rewrite, item.relative.joinToString("/"))
            write(state)
        }
    }


    private suspend fun finish(state: MoveJournal) {
        database.withTransaction {
            state.entries.filter { it.rewrite }.forEach { entry ->
                dao.replaceLocalFilePath(entry.source, entry.destination)
                variantDao.replaceLocalFilePath(entry.source, entry.destination)
            }
        }
        val destination = Uri.parse(state.destination)
        when (StorageMoveKind.valueOf(state.kind)) {
            StorageMoveKind.LIBRARY -> locations.setLibraryTree(destination)
            StorageMoveKind.SAVED -> locations.setDownloadsTree(destination)
            StorageMoveKind.BACKUP -> locations.setBackupTree(destination)
        }
        state.stage = "CLEANUP"
        write(state)
        state.entries.forEach { deleteSource(state, it) }
        journal.delete()
    }


    private fun rollback(state: MoveJournal) {
        state.entries.asReversed().forEach { entry ->
            runCatching { DocumentFile.fromSingleUri(context, Uri.parse(entry.destination))?.delete() }
        }
        state.created.asReversed().forEach { created ->
            runCatching {
                val file = DocumentFile.fromSingleUri(context, Uri.parse(created))
                if (file?.listFiles()?.isEmpty() != false) file?.delete()
            }
        }
        journal.delete()
    }


    private suspend fun collect(kind: StorageMoveKind): List<PlannedFile> {
        val referenced = (dao.referencedLocalFilePaths() + variantDao.referencedLocalFilePaths()).toHashSet()
        return when (kind) {
            StorageMoveKind.LIBRARY -> locations.libraryTree()?.let { libraryTreeFiles(it, referenced) } ?: libraryFiles(locations.privateLibrary(), referenced)
            StorageMoveKind.SAVED -> locations.downloadsTree()?.let { savedTreeFiles(it, referenced) } ?: mediaFiles(referenced)
            StorageMoveKind.BACKUP -> locations.backupTree()?.let { backupFiles(it) }.orEmpty()
        }
    }


    private fun sourceTree(kind: StorageMoveKind): String? = when (kind) {
        StorageMoveKind.LIBRARY -> locations.libraryTree()?.toString()
        StorageMoveKind.SAVED -> locations.downloadsTree()?.toString()
        StorageMoveKind.BACKUP -> locations.backupTree()?.toString()
    }


    private fun libraryFiles(root: File, referenced: Set<String>): List<PlannedFile> {
        if (!root.isDirectory) return emptyList()
        val seen = linkedSetOf<String>()
        val items = mutableListOf<PlannedFile>()
        root.walkTopDown().filter { it.isDirectory && it.absolutePath != root.absolutePath }.forEach { directory ->
            val audio = directory.listFiles()?.any { it.isFile && it.name.startsWith("audio.") } == true
            if (!audio) return@forEach
            directory.walkTopDown().filter { it.isFile }.forEach { file ->
                if (!seen.add(file.absolutePath)) return@forEach
                items += PlannedFile(
                    file.absolutePath,
                    relativeParts(root, file),
                    file.length(),
                    "FILE",
                    file.name.startsWith("audio.") || referenced.contains(file.absolutePath),
                )
            }
        }
        return items
    }


    private fun libraryTreeFiles(tree: Uri, referenced: Set<String>): List<PlannedFile> {
        val items = mutableListOf<PlannedFile>()
        val seen = linkedSetOf<String>()
        locations.tree(tree).listFiles().filter { it.isDirectory && containsAudio(it) }.forEach { directory ->
            walkDocuments(directory, listOf(directory.name ?: "folder"), seen, items) { file, relative ->
                val name = file.name.orEmpty()
                PlannedFile(file.uri.toString(), relative, file.length(), "DOCUMENT", name.startsWith("audio.") || referenced.contains(file.uri.toString()))
            }
        }
        return items
    }


    private fun savedTreeFiles(tree: Uri, referenced: Set<String>): List<PlannedFile> {
        val items = mutableListOf<PlannedFile>()
        val seen = linkedSetOf<String>()
        walkDocuments(locations.tree(tree), emptyList(), seen, items) { file, relative ->
            val name = file.name.orEmpty()
            val uri = file.uri.toString()
            if (!referenced.contains(uri) && !savedName(name)) null
            else PlannedFile(uri, relative, file.length(), "DOCUMENT", referenced.contains(uri))
        }
        return items
    }


    private fun mediaFiles(referenced: Set<String>): List<PlannedFile> {
        return publishedDownloads().mapNotNull { (uri, name) ->
            val key = uri.toString()
            if (!referenced.contains(key) && !savedName(name)) null
            else PlannedFile(key, listOf(name), contentSize(uri), "MEDIA", referenced.contains(key))
        }
    }


    private fun backupFiles(tree: Uri): List<PlannedFile> {
        val items = mutableListOf<PlannedFile>()
        val seen = linkedSetOf<String>()
        locations.tree(tree).listFiles().filter { backupName(it.name.orEmpty()) }.forEach { directory ->
            if (!directory.isDirectory) return@forEach
            walkDocuments(directory, listOf(directory.name ?: "folder"), seen, items) { file, relative ->
                PlannedFile(file.uri.toString(), relative, file.length(), "DOCUMENT", false)
            }
        }
        return items
    }


    private fun walkDocuments(
        directory: DocumentFile,
        prefix: List<String>,
        seen: MutableSet<String>,
        items: MutableList<PlannedFile>,
        accept: (DocumentFile, List<String>) -> PlannedFile?,
    ) {
        directory.listFiles().forEach { child ->
            val name = child.name ?: return@forEach
            if (child.isDirectory) walkDocuments(child, prefix + name, seen, items, accept)
            else if (child.isFile && seen.add(child.uri.toString())) accept(child, prefix + name)?.let(items::add)
        }
    }


    private fun containsAudio(directory: DocumentFile): Boolean {
        val children = directory.listFiles()
        if (children.any { it.isFile && it.name.orEmpty().startsWith("audio.") }) return true
        return children.any { it.isDirectory && containsAudio(it) }
    }


    private fun place(root: DocumentFile, relative: List<String>, mime: String, state: MoveJournal): Uri {
        var current = root
        relative.dropLast(1).forEach { name ->
            val existing = current.findFile(name)
            if (existing != null && !existing.isDirectory) error("Folder already contains this library")
            val next = existing ?: requireNotNull(current.createDirectory(name)) { "Cannot create library folder" }.also { state.created += it.uri.toString() }
            current = next
        }
        val name = relative.last()
        if (current.findFile(name) != null) error("Folder already contains this library")
        val created = requireNotNull(current.createFile(mime, name)) { "Cannot create saved file" }
        state.created += created.uri.toString()
        return created.uri
    }


    private fun copyVerified(item: PlannedFile, destination: Uri): String {
        val sourceHash = when (item.kind) {
            "FILE" -> hashStream(File(item.source).inputStream()) { input -> writeDocument(input, destination) }
            else -> hashStream(requireNotNull(context.contentResolver.openInputStream(Uri.parse(item.source))) { "Audio unavailable" }) { input ->
                writeDocument(input, destination)
            }
        }
        val copiedHash = protection.hash(destination)
        check(copiedHash == sourceHash) { "Copied file checksum mismatch" }
        val copiedSize = contentSize(destination)
        if (item.bytes >= 0 && copiedSize >= 0) check(copiedSize == item.bytes) { "Copied file checksum mismatch" }
        return sourceHash
    }


    private fun verify(entry: MoveEntry) {
        check(protection.hash(Uri.parse(entry.destination)) == entry.hash) { "Copied file checksum mismatch" }
        val size = contentSize(Uri.parse(entry.destination))
        if (entry.bytes >= 0 && size >= 0) check(size == entry.bytes) { "Copied file checksum mismatch" }
    }


    private fun writeDocument(input: InputStream, destination: Uri): InputStream {
        context.copyToDocument(input, destination)
        return input
    }


    private fun hashStream(input: InputStream, copy: (InputStream) -> Unit): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hashing = object : InputStream() {
            override fun read(): Int {
                val value = input.read()
                if (value >= 0) digest.update(value.toByte())
                return value
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                val count = input.read(buffer, offset, length)
                if (count > 0) digest.update(buffer, offset, count)
                return count
            }

            override fun close() {
                input.close()
            }
        }
        try {
            copy(hashing)
            return digest.digest().joinToString("") { "%02x".format(it) }
        } finally {
            hashing.close()
        }
    }


    private fun deleteSource(state: MoveJournal, entry: MoveEntry) {
        when (entry.sourceKind) {
            "FILE" -> {
                File(entry.source).delete()
                prunePrivate(entry.source)
            }
            "MEDIA" -> protection.deleteManagedLocation(entry.source)
            else -> {
                val uri = Uri.parse(entry.source)
                DocumentFile.fromSingleUri(context, uri)?.delete()
                state.sourceTree?.let { pruneDocument(Uri.parse(it), uri) }
            }
        }
    }


    private fun prunePrivate(path: String) {
        var directory = File(path).parentFile
        val root = locations.privateLibrary().absolutePath
        while (directory != null && directory.absolutePath.startsWith(root) && directory.absolutePath != root) {
            if (directory.listFiles()?.isNotEmpty() != false) break
            if (!directory.delete()) break
            directory = directory.parentFile
        }
    }


    private fun pruneDocument(tree: Uri, file: Uri) {
        var current = locations.parent(tree, file)
        val rootId = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: return
        while (current != null) {
            val id = runCatching { DocumentsContract.getDocumentId(current) }.getOrNull() ?: break
            if (id == rootId) break
            val document = DocumentFile.fromSingleUri(context, current) ?: break
            if (document.listFiles().isNotEmpty()) break
            val parent = locations.parent(tree, current)
            if (!document.delete()) break
            current = parent
        }
    }


    private fun publishedDownloads(): List<Pair<Uri, String>> {
        val path = locations.downloadsRelativePath()
        val collection = android.provider.MediaStore.Downloads.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
        return context.contentResolver.query(
            collection,
            arrayOf(android.provider.MediaStore.MediaColumns._ID, android.provider.MediaStore.MediaColumns.DISPLAY_NAME),
            "${android.provider.MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${android.provider.MediaStore.MediaColumns.IS_PENDING} = 0",
            arrayOf(path),
            null,
        )?.use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(android.content.ContentUris.withAppendedId(collection, cursor.getLong(0)) to cursor.getString(1))
                }
            }
        }.orEmpty()
    }


    private fun contentSize(uri: Uri): Long {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else -1L
        } ?: -1L
    }


    private fun relativeParts(root: File, file: File): List<String> {
        val parts = mutableListOf<String>()
        var current: File? = file
        while (current != null && current.absolutePath != root.absolutePath) {
            parts.add(0, current.name)
            current = current.parentFile
        }
        return parts
    }


    private fun movedMessage(kind: StorageMoveKind, state: MoveJournal): String {
        val count = when (kind) {
            StorageMoveKind.LIBRARY -> state.entries.count { it.rewrite }
            StorageMoveKind.SAVED -> state.entries.size
            StorageMoveKind.BACKUP -> backupFolderCount(state)
        }
        if (count == 0) return when (kind) {
            StorageMoveKind.LIBRARY -> "Library folder saved"
            StorageMoveKind.SAVED -> "Saved files folder saved"
            StorageMoveKind.BACKUP -> "Backup folder saved"
        }
        val label = when (kind) {
            StorageMoveKind.LIBRARY -> "Moved %d library files"
            StorageMoveKind.SAVED -> "Moved %d saved files"
            StorageMoveKind.BACKUP -> "Moved %d backup folders"
        }
        return label.format(count)
    }


    private fun backupFolderCount(state: MoveJournal): Int {
        return state.entries.mapNotNull { entry ->
            val relative = entry.relative.substringBefore('/')
            relative.takeIf { it.isNotBlank() }
        }.distinct().size
    }


    private fun savedName(name: String): Boolean {
        val extension = name.substringAfterLast('.', "").lowercase()
        return extension in SAVED_EXTENSIONS
    }


    private fun backupName(name: String): Boolean {
        return name.startsWith("Nothing Player backup") || name.startsWith("Nothing Player quick backup")
    }


    private fun mimeFor(extension: String): String = when (extension.lowercase()) {
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "aac" -> "audio/aac"
        "wav" -> "audio/wav"
        "flac" -> "audio/flac"
        "ogg", "opus" -> "audio/ogg"
        "jpg", "jpeg" -> "image/jpeg"
        "txt", "lrc" -> "text/plain"
        "json" -> "application/json"
        else -> "application/octet-stream"
    }


    private fun write(state: MoveJournal) {
        val entries = JSONArray()
        state.entries.forEach { entry ->
            entries.put(JSONObject()
                .put("source", entry.source)
                .put("destination", entry.destination)
                .put("hash", entry.hash)
                .put("bytes", entry.bytes)
                .put("sourceKind", entry.sourceKind)
                .put("rewrite", entry.rewrite)
                .put("relative", entry.relative))
        }
        val created = JSONArray()
        state.created.distinct().forEach(created::put)
        val payload = JSONObject()
            .put("kind", state.kind)
            .put("destination", state.destination)
            .put("sourceTree", state.sourceTree)
            .put("stage", state.stage)
            .put("entries", entries)
            .put("created", created)
        val temporary = File(journal.path + ".tmp")
        temporary.writeText(payload.toString())
        if (!temporary.renameTo(journal)) {
            journal.writeText(temporary.readText())
            temporary.delete()
        }
    }


    private fun readJournal(): MoveJournal? {
        if (!journal.isFile) return null
        val payload = JSONObject(journal.readText())
        val entries = mutableListOf<MoveEntry>()
        val stored = payload.getJSONArray("entries")
        for (index in 0 until stored.length()) {
            val entry = stored.getJSONObject(index)
            entries += MoveEntry(
                entry.getString("source"),
                entry.getString("destination"),
                entry.getString("hash"),
                entry.getLong("bytes"),
                entry.getString("sourceKind"),
                entry.getBoolean("rewrite"),
                entry.optString("relative"),
            )
        }
        val created = mutableListOf<String>()
        val createdArray = payload.optJSONArray("created") ?: JSONArray()
        for (index in 0 until createdArray.length()) created += createdArray.getString(index)
        return MoveJournal(
            payload.getString("kind"),
            payload.getString("destination"),
            payload.optString("sourceTree").takeIf { it.isNotBlank() },
            payload.getString("stage"),
            entries,
            created,
        )
    }
}


private data class PlannedFile(
    val source: String,
    val relative: List<String>,
    val bytes: Long,
    val kind: String,
    val rewrite: Boolean,
)


private data class MoveEntry(
    val source: String,
    val destination: String,
    val hash: String,
    val bytes: Long,
    val sourceKind: String,
    val rewrite: Boolean,
    val relative: String = "",
)


private val SAVED_EXTENSIONS = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "txt", "lrc")


private data class MoveJournal(
    val kind: String,
    val destination: String,
    val sourceTree: String?,
    var stage: String,
    val entries: MutableList<MoveEntry>,
    val created: MutableList<String>,
)
