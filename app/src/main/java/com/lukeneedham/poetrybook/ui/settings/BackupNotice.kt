package com.lukeneedham.poetrybook.ui.settings

/** What the settings page says about the last time a backup folder was chosen or a backup restored from. */
internal sealed interface BackupNotice {
    data object None : BackupNotice

    /** The folder chosen for backups has things in it that a backup could overwrite. */
    data object NotEmpty : BackupNotice

    /** The app can't read or write the folder. */
    data object Unusable : BackupNotice

    /** The folder to restore from has no backup of this app. */
    data object NoBackup : BackupNotice

    data object Failed : BackupNotice

    /** [poems] poems were put back from the backup. */
    data class Restored(val poems: Int) : BackupNotice
}
