package com.lukeneedham.poetrybook

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lukeneedham.common.ui.ProvideDebugSettings
import com.lukeneedham.poetrybook.navigation.AppNavigation
import com.lukeneedham.poetrybook.ui.gate.BackupFolderGate
import com.lukeneedham.poetrybook.ui.gate.BackupGateState
import com.lukeneedham.poetrybook.ui.theme.AppTheme
import com.lukeneedham.poetrybook.ui.theme.toDebugTheme
import org.koin.compose.koinInject

/**
 * The one composable [MainActivity] calls: everything the UI sits in, then the navigation. Keep it wrapped in
 * [ProvideDebugSettings] even if no screen reads a setting yet, so a setting added to the library later reaches every
 * screen.
 *
 * Over the navigation sits the backup gate, which is there until a usable backup folder is chosen. It is drawn over the
 * navigation, not instead of it, so a gate that appears while the app is open (the folder was deleted) keeps the user's place.
 * Back closes the app while it is there.
 */
@Composable
fun Root() {
    val coordinator = koinInject<RootCoordinator>()
    val gate by coordinator.gate.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) coordinator.chooseFolder(uri)
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) coordinator.restoreFrom(uri)
    }
    // At launch, and on every resume: the folder can be deleted while the app is in the background or beside another window.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { coordinator.check() }
    // A change made just before the app is left is backed up at once.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { coordinator.stopped() }

    AppTheme {
        ProvideDebugSettings(theme = AppTheme.current.toDebugTheme()) {
            Box(Modifier.fillMaxSize()) {
                AppNavigation()
                BackupFolderGate(
                    state = gate,
                    onChooseFolder = { picker.launch(null) },
                    onRestoreFromFolder = { restorePicker.launch(null) },
                    onRestoreOffered = coordinator::restoreOffered,
                )
                val activity = LocalActivity.current
                // Composed after the navigation, so it takes the back button from it.
                BackHandler(enabled = gate != BackupGateState.Open) { activity?.finish() }
            }
        }
    }
}
