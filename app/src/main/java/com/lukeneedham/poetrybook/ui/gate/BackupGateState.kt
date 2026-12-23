package com.lukeneedham.poetrybook.ui.gate

/** What the full-screen backup gate shows, if anything. The app can't be used while it is anything but [Open]. */
sealed interface BackupGateState {
    /** The check at launch hasn't finished: the app is hidden, nothing is asked yet. */
    data object Checking : BackupGateState

    /** A usable backup folder is set: the gate is gone. */
    data object Open : BackupGateState

    /** The user has to pick a backup folder, for this [reason]. */
    data class ChooseFolder(val reason: Reason) : BackupGateState

    /** The library is empty and the backup folder holds [poems] poems: put them back, or pick another folder. */
    data class OfferRestore(val poems: Int) : BackupGateState

    /** A folder is being looked at, or poems are being restored. */
    data object Working : BackupGateState

    enum class Reason {
        /** No folder has been chosen yet. */
        NotChosen,

        /** The chosen folder is gone, or the app may no longer use it. */
        Lost,

        /** The folder just picked can't be written to. */
        Unusable,

        /** The folder just picked has things in it that a backup could overwrite: it must be empty, or only a backup the app is not behind. */
        NotEmpty,

        /** The folder picked to restore from has no backup of this app. */
        NoBackup,

        /** Poems couldn't be restored from the folder. */
        RestoreFailed,
    }
}
