package com.lukeneedham.poetrybook.data

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The small preferences store: shelf sort order, columns, history changes and the backup folder. */
@RunWith(RobolectricTestRunner::class)
class AppSettingsTest {
    private lateinit var context: Application
    private lateinit var settings: AppSettings

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().clear().commit()
        settings = AppSettings(context)
    }

    private fun prefs() = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    @Test
    fun `history changes are hidden until switched on, and the choice is remembered`() {
        assertEquals(false, settings.showHistoryChanges)
        settings.showHistoryChanges = true
        assertEquals(true, AppSettings(context).showHistoryChanges)
        settings.showHistoryChanges = false
        assertEquals(false, AppSettings(context).showHistoryChanges)
    }

    // --- Shelf columns ---

    @Test
    fun `the shelf shows two books a row until the user zooms, and remembers the choice within 1 to 4`() {
        assertEquals(2, settings.shelfColumns)
        settings.shelfColumns = 3
        assertEquals(3, AppSettings(context).shelfColumns)
        settings.shelfColumns = 9
        assertEquals(4, settings.shelfColumns)
        settings.shelfColumns = 0
        assertEquals(1, settings.shelfColumns)
    }

    // --- Sort ---

    @Test
    fun `the shelf is sorted alphabetically until the user chooses otherwise`() {
        assertEquals(BookSort.ALPHABETICAL, settings.bookSort)
    }

    @Test
    fun `every sort order can be saved and read back`() {
        BookSort.entries.forEach { sort ->
            settings.bookSort = sort
            assertEquals(sort, settings.bookSort)
        }
    }

    @Test
    fun `the sort order is remembered by a new settings object`() {
        settings.bookSort = BookSort.LAST_UPDATED
        assertEquals(BookSort.LAST_UPDATED, AppSettings(context).bookSort)
    }

    @Test
    fun `the sort order can be changed back`() {
        settings.bookSort = BookSort.LAST_UPDATED
        settings.bookSort = BookSort.ALPHABETICAL
        assertEquals(BookSort.ALPHABETICAL, AppSettings(context).bookSort)
    }

    @Test
    fun `an unknown saved sort name falls back to alphabetical`() {
        prefs().edit().putString("bookSort", "BY_COLOUR").commit()
        assertEquals(BookSort.ALPHABETICAL, settings.bookSort)
    }

    @Test
    fun `an empty saved sort name falls back to alphabetical`() {
        prefs().edit().putString("bookSort", "").commit()
        assertEquals(BookSort.ALPHABETICAL, settings.bookSort)
    }

    @Test
    fun `sort names are matched exactly`() {
        prefs().edit().putString("bookSort", "last_updated").commit()
        assertEquals(BookSort.ALPHABETICAL, settings.bookSort)
    }

    // --- Backup ---

    @Test
    fun `there is no backup folder and no backup time until they are set, and both are remembered`() {
        assertNull(settings.backupFolderUri)
        assertEquals(0L, settings.lastBackupAt)
        settings.backupFolderUri = "content://docs/tree/backup"
        settings.lastBackupAt = 42L
        val again = AppSettings(context)
        assertEquals("content://docs/tree/backup", again.backupFolderUri)
        assertEquals(42L, again.lastBackupAt)
        settings.backupFolderUri = null
        assertNull(AppSettings(context).backupFolderUri)
    }
}
