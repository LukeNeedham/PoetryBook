package com.lukeneedham.poetrybook

import android.net.Uri
import com.lukeneedham.poetrybook.data.BackupRepository
import com.lukeneedham.poetrybook.data.BackupRequirement
import com.lukeneedham.poetrybook.data.FolderChoice
import com.lukeneedham.poetrybook.data.FolderStatus
import com.lukeneedham.poetrybook.data.RestoreOutcome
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
class RootCoordinator(
    private val backup: BackupRepository,
    private val requirement: BackupRequirement,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableGate = MutableStateFlow<BackupGateState>(BackupGateState.Checking)
    private var job: Job? = null

    val gate: StateFlow<BackupGateState> = mutableGate

    /**
     * Looks at the backup folder: at launch and on every resume, since the folder can be deleted
     * meanwhile. Does nothing while the user is in the middle of choosing one.
     */
    fun check() {
        if (!requirement.isRequired) {
            mutableGate.value = BackupGateState.Open
            return
        }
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

    /** The app left the screen: back up now if anything changed, instead of waiting for the quiet moment. */
    fun stopped() {
        if (mutableGate.value != BackupGateState.Open) return
        scope.launch { backup.backUpIfChanged() }
    }

    /** The user picked [treeUri] as the backup folder. It is only used if it is empty or holds just this app's backup. */
    fun chooseFolder(treeUri: Uri) {
        mutableGate.value = BackupGateState.Working
        job?.cancel() // a check that is still running must not undo this
        job = scope.launch {
            mutableGate.value = when (backup.choose(treeUri)) {
                FolderChoice.Ready -> BackupGateState.Open
                FolderChoice.Unusable -> BackupGateState.ChooseFolder(BackupGateState.Reason.Unusable)
                FolderChoice.NotEmpty -> BackupGateState.ChooseFolder(BackupGateState.Reason.NotEmpty)
            }
        }
    }

    /** The user picked [treeUri] as a folder to put the poems of a backup back from. */
    fun restoreFrom(treeUri: Uri) {
        mutableGate.value = BackupGateState.Working
        job?.cancel()
        job = scope.launch { mutableGate.value = gateAfter(backup.restoreFrom(treeUri)) }
    }

    /** The user chose to put back the poems the launch check found in the backup folder. */
    fun restoreOffered() {
        mutableGate.value = BackupGateState.Working
        job?.cancel()
        job = scope.launch { mutableGate.value = gateAfter(backup.restorePending()) }
    }

    private fun gateAfter(outcome: RestoreOutcome): BackupGateState = when (outcome) {
        is RestoreOutcome.Done -> BackupGateState.Open
        RestoreOutcome.NoBackup -> BackupGateState.ChooseFolder(BackupGateState.Reason.NoBackup)
        RestoreOutcome.Unusable -> BackupGateState.ChooseFolder(BackupGateState.Reason.Unusable)
        RestoreOutcome.NotEmpty -> BackupGateState.ChooseFolder(BackupGateState.Reason.NotEmpty)
        RestoreOutcome.Failed -> BackupGateState.ChooseFolder(BackupGateState.Reason.RestoreFailed)
    }
}
