package com.lukeneedham.poetrybook.data.backup

import java.io.IOException

/** A file or folder in the backup folder. [size] is its size in bytes, or null if the provider doesn't say. */
data class BackupEntry(val documentId: String, val name: String, val isDirectory: Boolean, val size: Long? = null)

/**
 * Where a backup is written: one flat folder. The real one is [BackupFolder], on the Storage Access
 * Framework; tests use one in memory. All calls block, and failures throw [IOException].
 */
interface BackupStorage {
    /** What is directly in the folder. */
    fun list(): List<BackupEntry>

    fun read(entry: BackupEntry): String

    /**
     * Writes [text] to the file called [name]: over [existing] if there is one, else in a new file. Returns the
     * file as it is now: a provider may give a new file another name than asked, and the size lets the caller
     * see that all of the text arrived.
     */
    fun write(name: String, text: String, existing: BackupEntry?): BackupEntry

    fun delete(entry: BackupEntry)
}
