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
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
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
    private val ownership = StorageOwnership(context)
    private val journal = File(context.filesDir, "storage-move.json")


    suspend fun preview(kind: StorageMoveKind, uri: Uri): StorageMovePreview = withContext(Dispatchers.IO) {
        resumePausedMove()
        guard(kind, uri)
        val planned = collect(kind)
        StorageMovePreview(planned.size, planned.sumOf { it.bytes.coerceAtLeast(0L) })
    }


    suspend fun move(kind: StorageMoveKind, uri: Uri): String = withContext(Dispatchers.IO) {
        resumePausedMove()
        guard(kind, uri)
        context.persistTree(uri)
        val planned = collect(kind)
        val state = MoveJournal(kind.name, uri.toString(), sourceTree(kind), "PREPARE", mutableListOf(), mutableListOf())
        rewrite(state)
        try {
            copyAll(state, planned)
            state.stage = "VERIFY"
            appendStage(state)
            state.entries.forEach { verify(it) }
            state.stage = "COMMIT"
            appendStage(state)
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


    private suspend fun resumePausedMove() {
        if (readJournal() == null) return
        recover()
        if (readJournal() != null) error("Reconnect the storage and retry the move")
    }


    private fun guard(kind: StorageMoveKind, uri: Uri) {
        if (locations.matchesCurrent(kind, uri)) error("Already using this folder")
        if (locations.conflictsWithCurrent(kind, uri)) error("This folder overlaps another storage folder")
        if (locations.conflictsWithOtherStorage(kind, uri)) error("This folder overlaps another storage folder")
    }


    private suspend fun copyAll(state: MoveJournal, planned: List<PlannedFile>) {
        val root = locations.tree(Uri.parse(state.destination))
        state.stage = "COPY"
        appendStage(state)
        planned.forEach { item ->
            val entry = MoveEntry(item.source, "", "", item.bytes, item.kind, item.rewrite, item.relative.joinToString("/"), "PLANNED")
            state.entries += entry
            appendFile(entry)
            val destination = place(root, item.relative, mimeFor(item.relative.last().substringAfterLast('.', "")), state)
            val created = entry.copy(destination = destination.toString(), state = "CREATED")
            replaceEntry(state, created)
            appendFile(created)
            val copying = created.copy(state = "COPYING")
            replaceEntry(state, copying)
            appendFile(copying)
            val copied = copyVerified(item, destination)
            val verified = copying.copy(hash = copied, state = "VERIFIED")
            replaceEntry(state, verified)
            appendFile(verified)
        }
    }


    private suspend fun finish(state: MoveJournal) {
        verifyDestinations(state)
        database.withTransaction {
            state.entries.filter { it.rewrite }.forEach { entry ->
                dao.replaceLocalFilePath(entry.source, entry.destination)
                variantDao.replaceLocalFilePath(entry.source, entry.destination)
            }
        }
        state.entries.forEach { ownership.replace(it.source, it.destination) }
        val destination = Uri.parse(state.destination)
        when (StorageMoveKind.valueOf(state.kind)) {
            StorageMoveKind.LIBRARY -> locations.setLibraryTree(destination)
            StorageMoveKind.SAVED -> locations.setDownloadsTree(destination)
            StorageMoveKind.BACKUP -> locations.setBackupTree(destination)
        }
        state.stage = "CLEANUP"
        appendStage(state)
        verifyDestinations(state)
        state.entries.forEach { entry ->
            deleteSource(state, entry)
            appendFile(entry.copy(state = "CLEANED"))
        }
        journal.delete()
    }


    private fun verifyDestinations(state: MoveJournal) {
        state.entries.forEach { entry ->
            val verified = runCatching { verify(entry) }
            if (verified.isFailure) error("Reconnect the storage and retry the move")
        }
    }


    private fun rollback(state: MoveJournal) {
        val tree = Uri.parse(state.destination)
        if (!destinationReady(tree)) error("Reconnect the storage and retry the move")
        state.entries.asReversed().forEach { entry ->
            val destination = entry.destination.ifBlank { existingDestination(state, entry.relative)?.toString().orEmpty() }
            if (destination.isNotBlank()) deleteDocument(Uri.parse(destination))
        }
        state.created.asReversed().forEach { created ->
            val uri = Uri.parse(created)
            if (documentEmpty(tree, uri)) deleteDocument(uri)
        }
        journal.delete()
    }


    private suspend fun collect(kind: StorageMoveKind): List<PlannedFile> {
        val referenced = (dao.referencedLocalFilePaths() + variantDao.referencedLocalFilePaths()).toHashSet()
        referenced.forEach(ownership::remember)
        val owned = referenced + ownership.read()
        return when (kind) {
            StorageMoveKind.LIBRARY -> locations.libraryTree()?.let { libraryTreeFiles(it, owned, referenced) } ?: libraryFiles(locations.privateLibrary(), owned, referenced)
            StorageMoveKind.SAVED -> locations.downloadsTree()?.let { savedTreeFiles(it, owned, referenced) } ?: mediaFiles(owned, referenced)
            StorageMoveKind.BACKUP -> locations.backupTree()?.let { backupFiles(it) }.orEmpty()
        }
    }


    private fun sourceTree(kind: StorageMoveKind): String? = when (kind) {
        StorageMoveKind.LIBRARY -> locations.libraryTree()?.toString()
        StorageMoveKind.SAVED -> locations.downloadsTree()?.toString()
        StorageMoveKind.BACKUP -> locations.backupTree()?.toString()
    }


    private fun libraryFiles(root: File, owned: Set<String>, referenced: Set<String>): List<PlannedFile> {
        if (!root.isDirectory) return emptyList()
        val files = root.walkTopDown().filter { it.isFile }.toList()
        val ownedDirs = files.filter { it.absolutePath in owned }.mapNotNull { it.parentFile?.absolutePath }.toSet()
        return files.mapNotNull { file ->
            val path = file.absolutePath
            val sidecar = sidecarName(file.name) && file.parentFile?.absolutePath in ownedDirs
            if (path !in owned && !sidecar) return@mapNotNull null
            PlannedFile(path, relativeParts(root, file), file.length(), "FILE", path in referenced)
        }
    }


    private fun libraryTreeFiles(tree: Uri, owned: Set<String>, referenced: Set<String>): List<PlannedFile> {
        val found = mutableListOf<Pair<DocumentFile, List<String>>>()
        walkDocuments(locations.tree(tree), emptyList(), found)
        val ownedParents = found.filter { it.first.uri.toString() in owned }.map { it.second.dropLast(1) }.toSet()
        return found.mapNotNull { (file, relative) ->
            val uri = file.uri.toString()
            val sidecar = sidecarName(file.name.orEmpty()) && relative.dropLast(1) in ownedParents
            if (uri !in owned && !sidecar) return@mapNotNull null
            PlannedFile(uri, relative, file.length(), "DOCUMENT", uri in referenced)
        }
    }


    private fun savedTreeFiles(tree: Uri, owned: Set<String>, referenced: Set<String>): List<PlannedFile> {
        val found = mutableListOf<Pair<DocumentFile, List<String>>>()
        walkDocuments(locations.tree(tree), emptyList(), found)
        return found.mapNotNull { (file, relative) ->
            val uri = file.uri.toString()
            if (uri !in owned) null else PlannedFile(uri, relative, file.length(), "DOCUMENT", uri in referenced)
        }
    }


    private fun mediaFiles(owned: Set<String>, referenced: Set<String>): List<PlannedFile> {
        return publishedDownloads().mapNotNull { (uri, name) ->
            val key = uri.toString()
            if (key !in owned) null else PlannedFile(key, listOf(name), contentSize(uri), "MEDIA", key in referenced)
        }
    }


    private fun backupFiles(tree: Uri): List<PlannedFile> {
        val items = mutableListOf<PlannedFile>()
        locations.tree(tree).listFiles().filter { backupName(it.name.orEmpty()) }.forEach { directory ->
            if (!directory.isDirectory) return@forEach
            val found = mutableListOf<Pair<DocumentFile, List<String>>>()
            walkDocuments(directory, listOf(directory.name ?: "folder"), found)
            found.forEach { (file, relative) ->
                items += PlannedFile(file.uri.toString(), relative, file.length(), "DOCUMENT", false)
            }
        }
        return items
    }


    private fun walkDocuments(
        directory: DocumentFile,
        prefix: List<String>,
        found: MutableList<Pair<DocumentFile, List<String>>>,
    ) {
        directory.listFiles().forEach { child ->
            val name = child.name ?: return@forEach
            if (child.isDirectory) walkDocuments(child, prefix + name, found)
            else if (child.isFile) found += child to (prefix + name)
        }
    }


    private fun place(root: DocumentFile, relative: List<String>, mime: String, state: MoveJournal): Uri {
        var current = root
        relative.dropLast(1).forEach { name ->
            val existing = current.findFile(name)
            if (existing != null && !existing.isDirectory) error("Folder already contains this library")
            val next = existing ?: requireNotNull(current.createDirectory(name)) { "Cannot create library folder" }.also {
                state.created += it.uri.toString()
                appendCreated(it.uri.toString())
            }
            current = next
        }
        val name = relative.last()
        if (current.findFile(name) != null) error("Folder already contains this library")
        val created = requireNotNull(current.createFile(mime, name)) { "Cannot create saved file" }
        state.created += created.uri.toString()
        appendCreated(created.uri.toString())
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
        check(entry.destination.isNotBlank() && entry.hash.isNotBlank()) { "Copied file checksum mismatch" }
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
                deleteDocument(uri)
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
            if (!documentEmpty(tree, current)) break
            val parent = locations.parent(tree, current)
            if (!deleteDocument(current)) break
            current = parent
        }
    }


    private fun documentEmpty(tree: Uri, document: Uri): Boolean {
        val id = runCatching { DocumentsContract.getDocumentId(document) }.getOrNull() ?: return false
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
        return context.contentResolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
            null,
            null,
            null,
        )?.use { cursor -> cursor.count == 0 } ?: false
    }


    private fun deleteDocument(uri: Uri): Boolean {
        return runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false)
    }


    private fun destinationReady(tree: Uri): Boolean {
        return runCatching { locations.tree(tree).canWrite() }.getOrDefault(false)
    }


    private fun existingDestination(state: MoveJournal, relative: String): Uri? {
        if (relative.isBlank()) return null
        return runCatching {
            var current = locations.tree(Uri.parse(state.destination))
            val parts = relative.split('/').filter { it.isNotBlank() }
            parts.dropLast(1).forEach { name ->
                current = current.findFile(name) ?: return null
            }
            current.findFile(parts.last())?.uri
        }.getOrNull()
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


    private fun sidecarName(name: String): Boolean {
        return name == "cover.jpg" || name == "lyrics.txt" || name == "lyrics.lrc"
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


    private fun replaceEntry(state: MoveJournal, entry: MoveEntry) {
        val index = state.entries.indexOfLast { it.source == entry.source }
        if (index >= 0) state.entries[index] = entry
    }


    private fun rewrite(state: MoveJournal) {
        journal.delete()
        append(JSONObject()
            .put("type", "header")
            .put("kind", state.kind)
            .put("destination", state.destination)
            .put("sourceTree", state.sourceTree)
            .put("stage", state.stage))
    }


    private fun appendStage(state: MoveJournal) {
        append(JSONObject().put("type", "stage").put("stage", state.stage))
    }


    private fun appendCreated(uri: String) {
        append(JSONObject().put("type", "created").put("uri", uri))
    }


    private fun appendFile(entry: MoveEntry) {
        append(JSONObject()
            .put("type", "file")
            .put("source", entry.source)
            .put("destination", entry.destination)
            .put("hash", entry.hash)
            .put("bytes", entry.bytes)
            .put("sourceKind", entry.sourceKind)
            .put("rewrite", entry.rewrite)
            .put("relative", entry.relative)
            .put("state", entry.state))
    }


    private fun append(payload: JSONObject) {
        FileOutputStream(journal, true).use { output ->
            output.write((payload.toString() + "\n").toByteArray())
            output.fd.sync()
        }
    }


    private fun readJournal(): MoveJournal? {
        if (!journal.isFile) return null
        val text = journal.readText()
        if (text.isBlank()) return null
        val trimmed = text.trim()
        if (!trimmed.contains('\n') && trimmed.startsWith("{") && JSONObject(trimmed).has("entries")) return readLegacy(JSONObject(trimmed))
        return readLines(text)
    }


    private fun readLines(text: String): MoveJournal? {
        var kind = ""
        var destination = ""
        var sourceTree: String? = null
        var stage = "PREPARE"
        val entries = linkedMapOf<String, MoveEntry>()
        val created = mutableListOf<String>()
        text.lineSequence().filter { it.isNotBlank() }.forEach { line ->
            val payload = JSONObject(line)
            when (payload.optString("type")) {
                "header" -> {
                    kind = payload.getString("kind")
                    destination = payload.getString("destination")
                    sourceTree = payload.optString("sourceTree").takeIf { it.isNotBlank() }
                    stage = payload.optString("stage", "PREPARE")
                }
                "stage" -> stage = payload.getString("stage")
                "created" -> created += payload.getString("uri")
                "file" -> entries[payload.getString("source")] = MoveEntry(
                    payload.getString("source"),
                    payload.optString("destination"),
                    payload.optString("hash"),
                    payload.getLong("bytes"),
                    payload.getString("sourceKind"),
                    payload.getBoolean("rewrite"),
                    payload.optString("relative"),
                    payload.optString("state", "PLANNED"),
                )
            }
        }
        if (kind.isBlank() || destination.isBlank()) return null
        return MoveJournal(kind, destination, sourceTree, stage, entries.values.toMutableList(), created)
    }


    private fun readLegacy(payload: JSONObject): MoveJournal {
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
                "VERIFIED",
            )
        }
        val created = mutableListOf<String>()
        val createdArray = payload.optJSONArray("created")
        if (createdArray != null) {
            for (index in 0 until createdArray.length()) created += createdArray.getString(index)
        }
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
    val state: String = "VERIFIED",
)


private data class MoveJournal(
    val kind: String,
    val destination: String,
    val sourceTree: String?,
    var stage: String,
    val entries: MutableList<MoveEntry>,
    val created: MutableList<String>,
)
