package com.lukeneedham.poetrybook.ui.settings

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lukeneedham.poetrybook.data.BackupRepository
import com.lukeneedham.poetrybook.data.BackupState
import com.lukeneedham.poetrybook.data.PoetryRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** The settings page: importing poems from a folder, and the folder poems are backed up to. */
internal class SettingsViewModel(
    private val poetry: PoetryRepository,
    private val backup: BackupRepository,
) : ViewModel() {

    /** How the backup stands. */
    val backupState: StateFlow<BackupState> = backup.state

    /** Makes [treeUri] the backup folder and backs up into it now. */
    fun chooseBackupFolder(treeUri: Uri) {
        // The backup repository's scope would outlive this page, but a backup the user waits for is short.
        viewModelScope.launch { backup.chooseFolder(treeUri) }
    }

    /** Backs up now. */
    fun backUpNow() {
        viewModelScope.launch { backup.backUp() }
    }

    /** How the import is going. */
    var importState: ImportState by mutableStateOf(ImportState.Idle)
        private set

    /** Copies the books and poems in the directory [treeUri] into the app, once. */
    fun importDirectory(treeUri: Uri) {
        importState = ImportState.Running
        viewModelScope.launch {
            val result = poetry.importDirectory(treeUri)
            importState = if (result == null) ImportState.Failed else ImportState.Done(result)
        }
    }
}
