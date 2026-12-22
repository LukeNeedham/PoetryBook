package com.lukeneedham.poetrybook.data.backup

import java.io.IOException

/**
 * Brings the backup folder up to date with [contents], once. Poem files that are the same as the
 * last backup are not written again. The manifest is written last, so a backup cut short leaves
 * the earlier manifest in place next to files that are complete, and a poem file that is no longer
 * in the manifest is deleted only after the new manifest is safely written.
 *
 * It never replaces a backup that has poems with one that has none: if the database were ever
 * emptied by accident, the backup must be what survives. It throws [IOException] instead.
 */
class BackupWriter(private val folder: BackupFolder) {
    /** Returns how many poem files were written. */
    fun write(contents: BackupContents, savedAt: Long): Int {
        val entries = folder.list().filter { !it.isDirectory }.associateBy { it.name }
        val previous = entries[BackupFormat.manifestName]
            ?.let { runCatching { folder.read(it) }.getOrNull() }
            ?.let(BackupFormat::parseManifest)
            ?.poems
            .orEmpty()
            .associateBy { it.id }
        if (contents.poems.isEmpty() && previous.isNotEmpty()) {
            throw IOException("The library is empty but the backup has ${previous.size} poems: not replacing it")
        }

        val names = BackupFormat.fileNames(contents.poems)
        var written = 0
        contents.poems.forEach { poem ->
            val name = names.getValue(poem.id)
            val last = previous[poem.id]
            val unchanged = last != null && last.file == name && last.sha256 == BackupFormat.sha256(poem.body) && name in entries
            if (!unchanged) {
                folder.write(name, poem.body, entries[name])
                written++
            }
        }
        folder.write(BackupFormat.manifestName, BackupFormat.manifest(contents, names, savedAt), entries[BackupFormat.manifestName])

        val wanted = names.values.toSet()
        entries.values
            .filter { BackupFormat.isPoemFile(it.name) && it.name !in wanted }
            .forEach { folder.delete(it) }
        return written
    }
}
