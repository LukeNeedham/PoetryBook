package com.lukeneedham.poetrybook.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.lukeneedham.poetrybook.data.BackupState
import com.lukeneedham.poetrybook.data.ImportResult
import com.lukeneedham.poetrybook.ui.settings.ImportState
import com.lukeneedham.poetrybook.ui.settings.SettingsPageContent
import com.lukeneedham.poetrybook.ui.theme.AppTheme

/** Rendered by CI to docs/screenshots/<position in order.txt>-SettingsPage.png: the settings with a backup folder chosen and an import done. */
@Preview
@Composable
private fun SettingsPageScreenshot() {
    AppTheme {
        SettingsPageContent(
            importState = ImportState.Done(ImportResult(books = 3, poems = 42)),
            backupState = BackupState(folderName = "PoetryBook Backup", hasFolder = true, lastBackupAt = 1_767_225_600_000L),
            onChooseBackupFolder = {},
            onBackUpNow = {},
            onChooseFolder = {},
            onBack = {},
            onOpenBin = {},
        )
    }
}
