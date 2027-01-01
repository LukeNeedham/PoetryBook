package com.lukeneedham.poetrybook.data.backup

import com.lukeneedham.common.logger.Logger
import java.io.IOException

/**
 * Reads a backup folder written by [BackupWriter]. Blocking: call off the main thread. Only the
 * manifest is trusted, never a file name.
 */
class BackupReader(private val storage: BackupStorage) {
    private val entries = storage.list().filter { !it.isDirectory }.associateBy { it.name }

    /**
     * What the manifest says, or null if the folder has no backup. If the manifest can't be read (a backup
     * cut short can leave it so), the copy of the one before it is used.
     */
    fun manifest(): Manifest? = listOf(BackupFormat.manifestName, BackupFormat.previousManifestName).firstNotNullOfOrNull { name ->
        entries[name]?.let { runCatching { storage.read(it) }.getOrNull() }?.let(BackupFormat::parseManifest)
    }

    /**
     * The poems of [manifest] that [wanted] accepts, with their text. A poem whose file is missing or
     * can't be read is left out and logged: the rest are still worth having.
     */
    fun poems(manifest: Manifest, wanted: (ManifestPoem) -> Boolean): List<BackupPoem> =
        manifest.poems.filter(wanted).mapNotNull { poem ->
            val file = entries[poem.file]
            if (file == null) {
                Logger.w("Backup has no file ${poem.file} for poem ${poem.id}: left out")
                return@mapNotNull null
            }
            try {
                BackupPoem(
                    poem.id, poem.title, storage.read(file), poem.modifiedAt, poem.deletedAt, poem.bookIds, poem.shelf, poem.author,
                )
            } catch (e: IOException) {
                Logger.w("Backup file ${poem.file} can't be read: ${e.message}")
                null
            }
        }
}
