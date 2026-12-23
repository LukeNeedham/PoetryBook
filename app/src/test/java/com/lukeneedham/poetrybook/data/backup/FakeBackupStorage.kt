package com.lukeneedham.poetrybook.data.backup

import java.io.IOException

/** A backup folder held in memory, that can be made to misbehave the way real ones do. */
class FakeBackupStorage : BackupStorage {
    /** The files by name, with their text. */
    val files = linkedMapOf<String, String>()

    /** Every change that was made, in order: `write name`, `delete name`. */
    val log = mutableListOf<String>()

    /** Files whose write is cut short: half the text arrives and the write fails, as when the app is killed. */
    val cutShort = mutableSetOf<String>()

    /** Files that a write reports as done but that arrive short: the end of the text is lost without an error. */
    val arriveShort = mutableSetOf<String>()

    /** What a provider that gives a new file another name does with the name it was asked for. */
    var renameNewFile: ((String) -> String)? = null

    /** A provider that doesn't say how big files are. */
    var sizesKnown = true

    override fun list(): List<BackupEntry> =
        files.map { (name, text) -> BackupEntry(name, name, isDirectory = false, size = if (sizesKnown) bytes(text) else null) }

    override fun read(entry: BackupEntry): String = files[entry.name] ?: throw IOException("no ${entry.name}")

    override fun write(name: String, text: String, existing: BackupEntry?): BackupEntry {
        val target = existing?.name ?: renameNewFile?.invoke(name) ?: name
        log += "write $target"
        if (name in cutShort || target in cutShort) {
            files[target] = text.take(text.length / 2)
            throw IOException("cut short while writing $target")
        }
        files[target] = if (name in arriveShort || target in arriveShort) text.dropLast(1) else text
        return BackupEntry(target, target, isDirectory = false, size = if (sizesKnown) bytes(text) else null)
    }

    override fun delete(entry: BackupEntry) {
        log += "delete ${entry.name}"
        files.remove(entry.name)
    }

    private fun bytes(text: String) = text.toByteArray(Charsets.UTF_8).size.toLong()
}
