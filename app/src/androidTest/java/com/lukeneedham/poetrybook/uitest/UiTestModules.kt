package com.lukeneedham.poetrybook.uitest

import com.lukeneedham.poetrybook.data.BackupRequirement
import org.koin.dsl.module

/** What the UI tests replace of the app's own bindings. */
object UiTestModules {
    val noBackupFolder = module {
        single<BackupRequirement> { NoBackupRequirement() }
    }
}
