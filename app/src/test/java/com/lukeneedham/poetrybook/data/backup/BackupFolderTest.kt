package com.lukeneedham.poetrybook.data.backup

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.lukeneedham.poetrybook.data.FakeDocumentsProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/** How the backup folder tells that the folder is gone. */
@RunWith(RobolectricTestRunner::class)
class BackupFolderTest {
    private lateinit var context: Application

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Robolectric.buildContentProvider(FakeDocumentsProvider::class.java).create("fake.docs").get()
    }

    @Test
    fun `the files in the Collected folder are listed with it, and no other folder is read`() {
        val provider = Robolectric.buildContentProvider(FakeDocumentsProvider::class.java).create("tree.docs").get()
        provider.file(provider.root, "Rain.txt")
        provider.file(provider.dir(provider.root, "Collected"), "Hope.txt")
        provider.file(provider.dir(provider.root, "Other things"), "notes.txt")

        val names = BackupFolder(context, Uri.parse("content://tree.docs/tree/root")).list().map { it.name }

        assertEquals(listOf("Rain.txt", "Collected", "Other things", "Collected/Hope.txt"), names)
    }

    @Test
    fun `a folder the provider no longer knows is missing`() {
        // A real document provider answers a deleted folder with no cursor, not with an error.
        val folder = BackupFolder(context, Uri.parse("content://fake.docs/tree/deleted"))

        assertEquals(FolderState.Missing, folder.state())
    }
}
