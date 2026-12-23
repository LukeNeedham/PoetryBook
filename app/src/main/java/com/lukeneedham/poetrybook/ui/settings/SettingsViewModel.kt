package com.lukeneedham.poetrybook.ui.settings

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lukeneedham.poetrybook.data.BackupRepository
import com.lukeneedham.poetrybook.data.BackupState
import com.lukeneedham.poetrybook.data.FolderChoice
import com.lukeneedham.poetrybook.data.RestoreOutcome
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The settings page: the folder poems are backed up to, and putting poems back from a backup. */
internal class SettingsViewModel(private val backup: BackupRepository) : ViewModel() {

    /** How the backup stands. */
    val backupState: StateFlow<BackupState> = backup.state

    /** What happened the last time a folder was chosen or restored from. */
    var notice: BackupNotice by mutableStateOf(BackupNotice.None)
        private set

    /**
     * Makes [treeUri] the backup folder and backs up into it now, if it is empty or holds only this app's
     * backup. Nothing is read out of it into the app.
     */
    fun chooseBackupFolder(treeUri: Uri) {
        notice = BackupNotice.None
        viewModelScope.launch {
            // A choice that has begun runs to the end even if this page is left.
            notice = when (withContext(NonCancellable) { backup.choose(treeUri) }) {
                FolderChoice.Ready -> BackupNotice.None
                FolderChoice.Unusable -> BackupNotice.Unusable
                FolderChoice.NotEmpty -> BackupNotice.NotEmpty
            }
        }
    }

    /** Puts the poems of the backup in [treeUri] back, then makes it the backup folder. */
    fun restoreFromBackup(treeUri: Uri) {
        notice = BackupNotice.None
        viewModelScope.launch {
            notice = when (val outcome = withContext(NonCancellable) { backup.restoreFrom(treeUri) }) {
                is RestoreOutcome.Done -> BackupNotice.Restored(outcome.poems)
                RestoreOutcome.NoBackup -> BackupNotice.NoBackup
                RestoreOutcome.Unusable -> BackupNotice.Unusable
                RestoreOutcome.NotEmpty -> BackupNotice.NotEmpty
                RestoreOutcome.Failed -> BackupNotice.Failed
            }
        }
    }

    /** Backs up now. */
    fun backUpNow() {
        viewModelScope.launch { withContext(NonCancellable) { backup.backUp() } }
    }
}
