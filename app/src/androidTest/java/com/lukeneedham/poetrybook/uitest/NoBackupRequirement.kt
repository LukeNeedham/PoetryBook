package com.lukeneedham.poetrybook.uitest

import com.lukeneedham.poetrybook.data.BackupRequirement

/** Lets the app be used with no backup folder. */
class NoBackupRequirement : BackupRequirement {
    override val isRequired = false
}
