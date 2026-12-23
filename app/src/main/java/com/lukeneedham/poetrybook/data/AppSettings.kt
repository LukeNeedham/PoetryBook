package com.lukeneedham.poetrybook.data

import android.content.Context

/** Small app-private preferences: how the shelf is sorted and laid out, and the backup folder. */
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
     * The ids of poems the user deleted forever and the backup hasn't dropped yet. The backup keeps every poem the
     * app no longer has, unless it is in here: that is what tells a poem deleted on purpose from one that was lost.
     */
    val deletedForever: Set<String>
        @Synchronized get() = prefs.getStringSet(KEY_DELETED_FOREVER, null)?.toSet().orEmpty()

    @Synchronized
    fun addDeletedForever(id: String) {
        prefs.edit().putStringSet(KEY_DELETED_FOREVER, deletedForever + id).apply()
    }

    /** Forgets [ids] once the backup has dropped them. */
    @Synchronized
    fun removeDeletedForever(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_DELETED_FOREVER, deletedForever - ids).apply()
    }

    companion object {
        const val MIN_SHELF_COLUMNS = 1
        const val DEFAULT_SHELF_COLUMNS = 2
        const val MAX_SHELF_COLUMNS = 4
        private const val KEY_SORT = "bookSort"
        private const val KEY_COLUMNS = "shelfColumns"
        private const val KEY_HISTORY_CHANGES = "showHistoryChanges"
        private const val KEY_BACKUP_FOLDER = "backupFolder"
        private const val KEY_LAST_BACKUP = "lastBackupAt"
        private const val KEY_DELETED_FOREVER = "deletedForever"
    }
}
