package com.lukeneedham.poetrybook.ui.gate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lukeneedham.poetrybook.R
import com.lukeneedham.poetrybook.ui.theme.AppTheme

/**
 * The full-screen interrupt that covers the app until a usable backup folder is chosen. It can't be
 * dismissed or skipped: it takes every touch, and the caller makes the back button close the app.
 * With [BackupGateState.Checking] it only hides the app; with [BackupGateState.Open] it shows nothing.
 */
@Composable
fun BackupFolderGate(
    state: BackupGateState,
    onChooseFolder: () -> Unit,
    onRestoreFromFolder: () -> Unit,
    onRestoreOffered: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state == BackupGateState.Open) return
    Surface(
        modifier = modifier
            .fillMaxSize()
            // Nothing under the gate gets a touch.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
        color = AppTheme.current.colors.background,
    ) {
        if (state == BackupGateState.Checking) return@Surface
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (state) {
                BackupGateState.Working -> Message(title = stringResource(R.string.gate_working), message = null, isError = false)
                is BackupGateState.OfferRestore -> {
                    Message(
                        title = stringResource(R.string.gate_restore_title),
                        message = pluralStringResource(R.plurals.gate_restore_message, state.poems, state.poems),
                        isError = false,
                    )
                    Button(onClick = onRestoreOffered, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.gate_restore))
                    }
                    OutlinedButton(onClick = onChooseFolder, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.gate_choose_another))
                    }
                }
                is BackupGateState.ChooseFolder -> {
                    Message(
                        title = stringResource(R.string.gate_title),
                        message = stringResource(
                            when (state.reason) {
                                BackupGateState.Reason.NotChosen -> R.string.gate_message_not_chosen
                                BackupGateState.Reason.Lost -> R.string.gate_message_lost
                                BackupGateState.Reason.Unusable -> R.string.gate_message_unusable
                                BackupGateState.Reason.NotEmpty -> R.string.gate_message_not_empty
                                BackupGateState.Reason.NoBackup -> R.string.gate_message_no_backup
                                BackupGateState.Reason.RestoreFailed -> R.string.gate_message_restore_failed
                            },
                        ),
                        isError = state.reason != BackupGateState.Reason.NotChosen,
                    )
                    Button(onClick = onChooseFolder, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.gate_choose_folder))
                    }
                    OutlinedButton(onClick = onRestoreFromFolder, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.gate_restore_from_folder))
                    }
                }
                BackupGateState.Checking, BackupGateState.Open -> Unit
            }
        }
    }
}

@Composable
private fun Message(title: String, message: String?, isError: Boolean) {
    Text(
        text = title,
        style = TextStyle(fontFamily = AppTheme.current.typefaces.title, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center),
        color = AppTheme.current.colors.text.primary,
    )
    if (message != null) {
        Text(
            text = message,
            style = TextStyle(fontFamily = AppTheme.current.typefaces.body, fontSize = 16.sp, lineHeight = 24.sp, textAlign = TextAlign.Center),
            color = if (isError) AppTheme.current.colors.status.failed else AppTheme.current.colors.text.secondary,
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun Preview() {
    AppTheme {
        BackupFolderGate(
            state = BackupGateState.ChooseFolder(BackupGateState.Reason.NotChosen),
            onChooseFolder = {},
            onRestoreFromFolder = {},
            onRestoreOffered = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun PreviewLost() {
    AppTheme {
        BackupFolderGate(
            state = BackupGateState.ChooseFolder(BackupGateState.Reason.Lost),
            onChooseFolder = {},
            onRestoreFromFolder = {},
            onRestoreOffered = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun PreviewNotEmpty() {
    AppTheme {
        BackupFolderGate(
            state = BackupGateState.ChooseFolder(BackupGateState.Reason.NotEmpty),
            onChooseFolder = {},
            onRestoreFromFolder = {},
            onRestoreOffered = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun PreviewOfferRestore() {
    AppTheme {
        BackupFolderGate(
            state = BackupGateState.OfferRestore(poems = 42),
            onChooseFolder = {},
            onRestoreFromFolder = {},
            onRestoreOffered = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun PreviewWorking() {
    AppTheme {
        BackupFolderGate(
            state = BackupGateState.Working,
            onChooseFolder = {},
            onRestoreFromFolder = {},
            onRestoreOffered = {},
        )
    }
}
