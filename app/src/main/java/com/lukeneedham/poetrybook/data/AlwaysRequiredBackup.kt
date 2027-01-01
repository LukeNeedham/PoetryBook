package com.lukeneedham.poetrybook.data

/** The app's own rule: no poem is written without a backup folder to copy it to. */
class AlwaysRequiredBackup : BackupRequirement {
    override val isRequired = true
}
