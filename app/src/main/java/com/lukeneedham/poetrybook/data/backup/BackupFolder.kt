package com.lukeneedham.poetrybook.data.backup

import android.content.Context
import android.database.Cursor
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
class BackupFolder(context: Context, private val treeUri: Uri) : BackupStorage {
    private val resolver = context.applicationContext.contentResolver
    private val rootId = DocumentsContract.getTreeDocumentId(treeUri)
    private val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId)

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

    override fun list(): List<BackupEntry> = io {
        val top = childrenOf(rootId)
        val collected = top.firstOrNull { it.isDirectory && it.name == BackupFormat.collectedFolder }
        top + collected?.let { folder ->
            childrenOf(folder.documentId).map { it.copy(name = "${folder.name}/${it.name}") }
        }.orEmpty()
    }

    private fun childrenOf(documentId: String): List<BackupEntry> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
        val cursor = resolver.query(childrenUri, entryColumns, null, null, null) ?: throw IOException("Folder can't be listed")
        return cursor.use {
            buildList {
                while (it.moveToNext()) add(entryOf(it) ?: continue)
            }
        }
    }

    override fun read(entry: BackupEntry): String = io {
        resolver.openInputStream(uriOf(entry))?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: throw IOException("Can't read ${entry.name}")
    }

    override fun write(name: String, text: String, existing: BackupEntry?): BackupEntry = io {
        val folder = name.substringBeforeLast('/', missingDelimiterValue = "")
        val fileName = name.substringAfterLast('/')
        val uri = existing?.let(::uriOf)
            ?: DocumentsContract.createDocument(resolver, folderUri(folder), mimeTypeOf(fileName), fileName)
            ?: throw IOException("Can't create $name")
        // "wt" truncates: a shorter text must not leave the end of the old one behind.
        val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Can't write $name")
        stream.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
        val written = describe(uri, fileName)
        if (folder.isEmpty()) written else written.copy(name = "$folder/${written.name}")
    }

    /** The folder called [name] in the backup folder, made if it isn't there; the backup folder itself if [name] is empty. */
    private fun folderUri(name: String): Uri {
        if (name.isEmpty()) return rootUri
        val existing = childrenOf(rootId).firstOrNull { it.isDirectory && it.name == name }
        return existing?.let(::uriOf)
            ?: DocumentsContract.createDocument(resolver, rootUri, Document.MIME_TYPE_DIR, name)
            ?: throw IOException("Can't create the folder $name")
    }

    override fun delete(entry: BackupEntry) = io {
        if (!DocumentsContract.deleteDocument(resolver, uriOf(entry))) throw IOException("Can't delete ${entry.name}")
    }

    /** The file at [uri] as it is now. If the provider can't say, it is called [fallbackName] and its size is unknown. */
    private fun describe(uri: Uri, fallbackName: String): BackupEntry {
        val described = try {
            resolver.query(uri, entryColumns, null, null, null)?.use { if (it.moveToFirst()) entryOf(it) else null }
        } catch (_: Exception) {
            null
        }
        return described ?: BackupEntry(DocumentsContract.getDocumentId(uri), fallbackName, isDirectory = false)
    }

    private fun entryOf(cursor: Cursor): BackupEntry? {
        val name = cursor.getString(1) ?: return null
        val size = if (cursor.isNull(3)) null else cursor.getLong(3)
        return BackupEntry(cursor.getString(0), name, cursor.getString(2) == Document.MIME_TYPE_DIR, size)
    }

    private fun uriOf(entry: BackupEntry): Uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, entry.documentId)

    private val entryColumns = arrayOf(
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_SIZE,
    )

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
