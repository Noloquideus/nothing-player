package dev.noloquideus.nothingplayer.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test


class StorageFolderRulesTest {
    @Test fun sameAuthorityAndIdConflict() {
        val folder = FolderIdentity("com.android.externalstorage.documents", "primary:Music")
        assertTrue(foldersConflict(folder, folder))
    }

    @Test fun differentAuthorityDoesNotConflict() {
        val primary = FolderIdentity("com.android.externalstorage.documents", "primary:Music")
        val other = FolderIdentity("com.example.documents", "primary:Music")
        assertFalse(foldersConflict(primary, other))
    }

    @Test fun nestedDocumentIdsConflict() {
        val parent = FolderIdentity("provider", "primary:Music")
        val child = FolderIdentity("provider", "primary:Music/Nothing")
        assertTrue(foldersConflict(parent, child))
        assertTrue(foldersConflict(child, parent))
    }

    @Test fun siblingDocumentIdsDoNotConflict() {
        val music = FolderIdentity("provider", "primary:Music")
        val downloads = FolderIdentity("provider", "primary:Download/Nothing Player")
        assertFalse(foldersConflict(music, downloads))
    }

    @Test fun ownershipRequiresMatchingAuthority() {
        assertTrue(ownsDocument("provider", "primary:Music", "provider", "primary:Music/track"))
        assertFalse(ownsDocument("provider", "primary:Music", "other", "primary:Music/track"))
    }
}
