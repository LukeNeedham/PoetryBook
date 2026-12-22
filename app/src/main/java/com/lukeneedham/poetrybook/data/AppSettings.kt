package com.lukeneedham.poetrybook.data

import android.content.Context
import org.json.JSONArray

/**
 * Small app-private preferences: how the shelf is sorted, plus what earlier versions of the app
 * remembered about books kept as folders, which is read once when such a folder is imported.
 */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** How the bookshelf is sorted. */
    var bookSort: BookSort
        get() = prefs.getString(KEY_SORT, null)
            ?.let { saved -> BookSort.entries.firstOrNull { it.name == saved } }
            ?: BookSort.ALPHABETICAL
        set(value) {
            prefs.edit().putString(KEY_SORT, value.name).apply()
        }

    /** How many books the bookshelf shows in a row, [MIN_SHELF_COLUMNS] to [MAX_SHELF_COLUMNS]. */
    var shelfColumns: Int
        get() = prefs.getInt(KEY_COLUMNS, DEFAULT_SHELF_COLUMNS).coerceIn(MIN_SHELF_COLUMNS, MAX_SHELF_COLUMNS)
        set(value) {
            prefs.edit().putInt(KEY_COLUMNS, value.coerceIn(MIN_SHELF_COLUMNS, MAX_SHELF_COLUMNS)).apply()
        }

    /** Whether an older version of a poem is shown with its differences from the current poem marked. */
    var showHistoryChanges: Boolean
        get() = prefs.getBoolean(KEY_HISTORY_CHANGES, false)
        set(value) {
            prefs.edit().putBoolean(KEY_HISTORY_CHANGES, value).apply()
        }

    /** The folder the user chose for backups (a tree uri from the system folder picker), or null if they haven't. */
    var backupFolderUri: String?
        get() = prefs.getString(KEY_BACKUP_FOLDER, null)
        set(value) {
            prefs.edit().putString(KEY_BACKUP_FOLDER, value).apply()
        }

    /** When the last backup was finished (epoch millis), or 0 if there has been none. */
    var lastBackupAt: Long
        get() = prefs.getLong(KEY_LAST_BACKUP, 0L)
        set(value) {
            prefs.edit().putLong(KEY_LAST_BACKUP, value).apply()
        }

    /**
     * The file names (without extension) in page order, as the old folder-based app last saved them
     * for the book folder with [folderKey] (see [PoemFolder.key]).
     */
    fun legacyPageOrder(folderKey: String): List<String> {
        val json = prefs.getString("order|$folderKey", null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            List(array.length()) { array.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** The cover colour (ARGB) the old app gave the book folder with [documentId], or null. */
    fun legacyBookColor(documentId: String): Int? =
        if (prefs.contains("color|$documentId")) prefs.getInt("color|$documentId", 0) else null

    /** When the old app last changed the book folder with [documentId], or 0. */
    fun legacyBookUpdated(documentId: String): Long = prefs.getLong("updated|$documentId", 0L)

    companion object {
        const val MIN_SHELF_COLUMNS = 1
        const val DEFAULT_SHELF_COLUMNS = 2
        const val MAX_SHELF_COLUMNS = 4
        private const val KEY_SORT = "bookSort"
        private const val KEY_COLUMNS = "shelfColumns"
        private const val KEY_HISTORY_CHANGES = "showHistoryChanges"
        private const val KEY_BACKUP_FOLDER = "backupFolder"
        private const val KEY_LAST_BACKUP = "lastBackupAt"
    }
}
