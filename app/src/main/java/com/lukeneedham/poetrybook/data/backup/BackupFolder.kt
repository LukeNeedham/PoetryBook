package com.lukeneedham.poetrybook.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Whether the backup folder can be used. [Missing] is a folder the provider says is gone (it answers with no
 * cursor or an empty one) or that can't be written to or that the app may no longer use. [Unknown] is a provider
 * that failed in some other way (a cloud folder that is offline, say): the folder may well be fine, so it is not
 * a reason to lock anyone out.
 */
enum class FolderState { Usable, Missing, Unknown }

/**
 * The folder the user picked for backups, reached through the Storage Access Framework, so it can
 * be anywhere: outside the app's own storage, on an SD card or in a synced cloud folder. All calls
 * block and must run off the main thread. Failures throw [IOException].
 */
class BackupFolder(context: Context, private val treeUri: Uri) {
    private val resolver = context.applicationContext.contentResolver
    private val rootId = DocumentsContract.getTreeDocumentId(treeUri)
    private val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId)

    /** A file in the folder. */
    data class Entry(val documentId: String, val name: String, val isDirectory: Boolean)

    /** The folder's own name as the user knows it, or null if it can't be read. */
    fun displayName(): String? = try {
        resolver.query(rootUri, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }

    /** What state the folder is in: see [FolderState]. */
    fun state(): FolderState = try {
        val cursor = resolver.query(rootUri, arrayOf(Document.COLUMN_FLAGS), null, null, null)
        when {
            // A document provider answers a folder that no longer exists with no cursor at all, not with an error.
            cursor == null -> FolderState.Missing
            else -> cursor.use {
                when {
                    !it.moveToFirst() -> FolderState.Missing
                    (it.getInt(0) and Document.FLAG_DIR_SUPPORTS_CREATE) == 0 -> FolderState.Missing
                    else -> FolderState.Usable
                }
            }
        }
    } catch (_: SecurityException) {
        FolderState.Missing // access was taken away
    } catch (_: IllegalArgumentException) {
        FolderState.Missing // the provider no longer knows the folder
    } catch (_: FileNotFoundException) {
        FolderState.Missing
    } catch (_: Exception) {
        FolderState.Unknown
    }

    /** What is directly in the folder. */
    fun list(): List<Entry> = io {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootId)
        val projection = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
        val cursor = resolver.query(childrenUri, projection, null, null, null) ?: throw IOException("Folder can't be listed")
        cursor.use {
            buildList {
                while (it.moveToNext()) {
                    val name = it.getString(1) ?: continue
                    add(Entry(it.getString(0), name, it.getString(2) == Document.MIME_TYPE_DIR))
                }
            }
        }
    }

    fun read(entry: Entry): String = io {
        resolver.openInputStream(uriOf(entry))?.bufferedReader()?.use { it.readText() }
            ?: throw IOException("Can't read ${entry.name}")
    }

    /** Writes [text] to the file called [name]: over [existing] if there is one, else in a new file. */
    fun write(name: String, text: String, existing: Entry?) = io {
        val uri = existing?.let(::uriOf)
            ?: DocumentsContract.createDocument(resolver, rootUri, mimeTypeOf(name), name)
            ?: throw IOException("Can't create $name")
        // "wt" truncates: a shorter text must not leave the end of the old one behind.
        val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Can't write $name")
        stream.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
    }

    fun delete(entry: Entry) = io {
        if (!DocumentsContract.deleteDocument(resolver, uriOf(entry))) throw IOException("Can't delete ${entry.name}")
    }

    private fun uriOf(entry: Entry): Uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, entry.documentId)

    private fun mimeTypeOf(name: String) = if (name.endsWith(".json")) "application/json" else "text/plain"

    /** Providers report problems in many ways; callers only care that it failed. */
    private inline fun <T> io(block: () -> T): T = try {
        block()
    } catch (e: IOException) {
        throw e
    } catch (e: Exception) {
        throw IOException(e)
    }
}
