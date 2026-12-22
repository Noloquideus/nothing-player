package dev.noloquideus.nothingplayer.data


enum class StorageMoveKind { LIBRARY, SAVED, BACKUP }


data class FolderIdentity(val authority: String, val documentId: String)


data class StorageMovePreview(val files: Int, val bytes: Long)


fun foldersSame(left: FolderIdentity, right: FolderIdentity): Boolean {
    return left.authority.equals(right.authority, true) && left.documentId == right.documentId
}


fun foldersConflict(left: FolderIdentity, right: FolderIdentity): Boolean {
    if (!left.authority.equals(right.authority, true)) return false
    val first = left.documentId
    val second = right.documentId
    return first == second || first.startsWith("$second/") || second.startsWith("$first/")
}


fun defaultDownloadsIdentity(): FolderIdentity {
    return FolderIdentity("com.android.externalstorage.documents", "primary:Download/Nothing Player")
}


fun ownsDocument(treeAuthority: String, treeId: String, fileAuthority: String, fileId: String): Boolean {
    if (!treeAuthority.equals(fileAuthority, true)) return false
    return fileId == treeId || fileId.startsWith("$treeId/")
}
