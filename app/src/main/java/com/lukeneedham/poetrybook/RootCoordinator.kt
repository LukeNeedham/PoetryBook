package com.lukeneedham.poetrybook

import android.net.Uri
import com.lukeneedham.poetrybook.data.BackupRepository
import com.lukeneedham.poetrybook.data.FolderChoice
import com.lukeneedham.poetrybook.data.FolderStatus
import com.lukeneedham.poetrybook.ui.gate.BackupGateState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * What [Root] needs that is not a page: whether the app may be used yet. It may be only once a
 * backup folder is chosen and still usable, so that no poem is ever written without a backup to go
 * to. [Root] holds it, not a view model: it is a plain class, a Koin `single`.
 */
class RootCoordinator(private val backup: BackupRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableGate = MutableStateFlow<BackupGateState>(BackupGateState.Checking)
    private var job: Job? = null

    val gate: StateFlow<BackupGateState> = mutableGate

    /**
     * Looks at the backup folder: at launch, and each time the app comes back to the screen, since the
     * folder can be deleted meanwhile. Does nothing while the user is in the middle of choosing one.
     */
    fun check() {
        val now = mutableGate.value
        if (now is BackupGateState.OfferRestore || now is BackupGateState.Working) return
        job?.cancel()
        job = scope.launch {
            mutableGate.value = when (backup.folderStatus()) {
                FolderStatus.NotChosen -> BackupGateState.ChooseFolder(BackupGateState.Reason.NotChosen)
                FolderStatus.Lost -> BackupGateState.ChooseFolder(BackupGateState.Reason.Lost)
                FolderStatus.Usable -> {
                    // A folder with a backup and an empty library: the app lost its data.
                    val poems = backup.restorableAtLaunch()
                    if (poems > 0) BackupGateState.OfferRestore(poems) else BackupGateState.Open
                }
            }
        }
    }

    /** The user picked [treeUri] as the backup folder. */
    fun chooseFolder(treeUri: Uri) {
        mutableGate.value = BackupGateState.Working
        job?.cancel() // a check that is still running must not undo this
        job = scope.launch {
            mutableGate.value = when (val choice = backup.choose(treeUri)) {
                FolderChoice.Ready -> BackupGateState.Open
                FolderChoice.Unusable -> BackupGateState.ChooseFolder(BackupGateState.Reason.Unusable)
                is FolderChoice.HasBackup -> BackupGateState.OfferRestore(choice.poems)
            }
        }
    }

    /** The user chose to put back the poems of the backup. */
    fun restore() {
        mutableGate.value = BackupGateState.Working
        scope.launch {
            mutableGate.value = if (backup.restorePending()) {
                BackupGateState.Open
            } else {
                BackupGateState.ChooseFolder(BackupGateState.Reason.RestoreFailed)
            }
        }
    }
}
