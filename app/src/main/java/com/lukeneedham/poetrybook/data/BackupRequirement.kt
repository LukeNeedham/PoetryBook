package com.lukeneedham.poetrybook.data

/**
 * Whether the app may only be used once it has a backup folder. It always is, except in the UI tests, which can't
 * choose one in the system's folder picker and replace this.
 */
interface BackupRequirement {
    val isRequired: Boolean
}
