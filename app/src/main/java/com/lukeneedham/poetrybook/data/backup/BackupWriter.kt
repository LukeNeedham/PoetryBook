package com.lukeneedham.poetrybook.data.backup

import com.lukeneedham.common.logger.Logger
import java.io.IOException

/**
 * Brings the backup up to date with the app, once. The rule that matters is that a poem leaves the backup
 * only when the user chose that:
 *
 * - A poem in the app is written to its file, if the file differs from what the last backup wrote.
 * - A poem the app **doesn't have any more** stays in the backup, file and manifest entry, unless the
 *   user deleted it forever ([write]'s `deletedForever`). So a database that was lost, wiped or rolled back
 *   to an older state can't empty the backup: what it lost is still there to restore.
 * - Only a poem's own file is ever deleted: that of a poem deleted forever, and the old file of a poem
 *   whose title changed once its new file is written. Nothing is ever deleted by guessing from its name.
 *
 * A poem whose saved text in the backup is newer than the app's (the app was rolled back to an older state)
 * is left as it is: the newer text must not be written over by an older one. An edit made since has a newer
 * time than the backup's and is written as usual.
 *
 * It is careful about being cut short. Every file written is read back and compared with what was meant
 * to be there, a poem file of the wrong size is written again, the manifest is written last, and the
 * manifest it replaces is kept as a second copy ([BackupFormat.previousManifestName]) that [BackupReader]
 * falls back on.
 *
 * It refuses, with an [IOException], to write over a folder whose manifest can't be read and that holds poem
 * files the app doesn't have: it can't tell what those are, and a new manifest would leave them unlisted.
 */
class BackupWriter(private val storage: BackupStorage) {
    private class Good(val text: String, val manifest: Manifest)

    /** Returns how many poem files were written. */
    fun write(contents: BackupContents, deletedForever: Set<String>, savedAt: Long): Int {
        val entries = storage.list().filter { !it.isDirectory }.associateBy { it.name }
        val last = lastGoodManifest(entries)
        val names = BackupFormat.fileNames(contents.poems)

        if (last == null) {
            val strangers = entries.keys.filter { BackupFormat.isPoemFile(it) && it !in names.values }
            if (strangers.isNotEmpty()) {
                throw IOException("The backup's manifest can't be read but the folder has ${strangers.size} poem files the app doesn't have: not writing over them")
            }
        }
        val before = last?.manifest?.poems.orEmpty().associateBy { it.id }

        var written = 0
        val current = contents.poems.map { poem ->
            val wanted = names.getValue(poem.id)
            val old = before[poem.id]
            val text = poem.body
            val size = text.toByteArray(Charsets.UTF_8).size.toLong()
            val file = entries[wanted]
            val hash = BackupFormat.sha256(text)
            val unchanged = old != null && old.file == wanted && old.sha256 == hash &&
                file != null && (file.size == null || file.size == size)
            when {
                // The backup has newer text of this poem than the app: keep it.
                old != null && old.modifiedAt > poem.modifiedAt && (old.sha256 != hash || old.author != poem.author) &&
                    old.file in entries -> {
                    Logger.w("Backup of poem ${poem.id} is newer than the app's: left as it is")
                    old
                }
                unchanged -> BackupFormat.entryOf(poem, wanted)
                else -> {
                    val actual = storage.write(wanted, text, file)
                    requireWritten(actual, text)
                    written++
                    BackupFormat.entryOf(poem, actual.name)
                }
            }
        }

        // What the app doesn't have and the user didn't delete is kept, and so are the books it is tagged with.
        val inApp = contents.poems.map { it.id }.toSet()
        val carried = before.values.filter { it.id !in inApp && it.id !in deletedForever }
        val bookIds = (current + carried).flatMap { it.bookIds }.toSet() - contents.books.map { it.id }.toSet()
        val carriedBooks = last?.manifest?.books.orEmpty().filter { it.id in bookIds }
        val text = BackupFormat.manifest(contents.books + carriedBooks, current + carried, savedAt)

        // The manifest this one replaces is kept as a second copy first, so one of the two is always whole.
        if (last != null) {
            requireWritten(storage.write(BackupFormat.previousManifestName, last.text, entries[BackupFormat.previousManifestName]), last.text)
        }
        requireWritten(storage.write(BackupFormat.manifestName, text, entries[BackupFormat.manifestName]), text)

        // Only now, with everything written, are files removed: those of poems deleted forever, and old names of renamed poems.
        val kept = current.map { it.file }.toSet()
        val gone = before.values.filter { it.id in deletedForever && it.id !in inApp }.map { it.file } +
            current.mapNotNull { entry -> before[entry.id]?.file?.takeIf { it != entry.file } }
        gone.filter { it !in kept && BackupFormat.isPoemFile(it) }.mapNotNull { entries[it] }.forEach {
            try {
                storage.delete(it)
            } catch (e: IOException) {
                Logger.w("Backup file ${it.name} could not be removed: ${e.message}")
            }
        }
        return written
    }

    /** The newest manifest that can be read: the manifest, else the copy of the one before it. */
    private fun lastGoodManifest(entries: Map<String, BackupEntry>): Good? =
        listOf(BackupFormat.manifestName, BackupFormat.previousManifestName).firstNotNullOfOrNull { name ->
            val text = entries[name]?.let { runCatching { storage.read(it) }.getOrNull() } ?: return@firstNotNullOfOrNull null
            BackupFormat.parseManifest(text)?.let { Good(text, it) }
        }

    /** Reads [file] back: it must hold exactly [text]. A provider can report success for a write that didn't all arrive. */
    private fun requireWritten(file: BackupEntry, text: String) {
        val stored = storage.read(file)
        if (stored != text) throw IOException("${file.name} was not written completely: ${stored.length} of ${text.length} characters")
    }
}
