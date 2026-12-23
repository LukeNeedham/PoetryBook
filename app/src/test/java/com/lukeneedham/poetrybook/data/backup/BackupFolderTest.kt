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
    fun `a folder the provider no longer knows is missing`() {
        // A real document provider answers a deleted folder with no cursor, not with an error.
        val folder = BackupFolder(context, Uri.parse("content://fake.docs/tree/deleted"))

        assertEquals(FolderState.Missing, folder.state())
    }
}
