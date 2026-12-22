package com.lukeneedham.poetrybook.ui.gate

/** What the full-screen backup gate shows, if anything. The app can't be used while it is anything but [Open]. */
sealed interface BackupGateState {
    /** The check at launch hasn't finished: the app is hidden, nothing is asked yet. */
    data object Checking : BackupGateState

    /** A usable backup folder is set: the gate is gone. */
    data object Open : BackupGateState

    /** The user has to pick a backup folder, for this [reason]. */
    data class ChooseFolder(val reason: Reason) : BackupGateState

    /** The folder holds a backup with [poems] poems the app doesn't have: restore them or pick another folder. */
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

        /** Poems couldn't be restored from the folder. */
        RestoreFailed,
    }
}
