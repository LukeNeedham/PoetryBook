package com.lukeneedham.poetrybook.data

import android.content.Context
import android.net.Uri
import com.lukeneedham.poetrybook.R
import com.lukeneedham.poetrybook.data.backup.BackupBook
import com.lukeneedham.poetrybook.data.backup.BackupContents
import com.lukeneedham.poetrybook.data.backup.BackupPoem
import com.lukeneedham.poetrybook.data.db.PoetryDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * What the pages of the app share: the books, poems and bin in the database, and the settings. Every
 * page has a view model of its own and none of them is shared; whatever two pages both need lives
 * here, below the view models.
 *
 * Database work runs one job at a time, in the order it was asked for. The writes that a page does
 * not wait for ([savePoem], [binPoem], ...) are done on this repository's own scope, so they still
 * finish when the page that asked for them, and its view model, is gone.
 */
class PoetryRepository(private val context: Context) {
    /** How the shelf is sorted and the other small preferences. */
    val settings = AppSettings(context)

    private val store = PoemStore(PoetryDatabase.get(context))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val storeLock = Mutex()
    private val writeCount = MutableStateFlow(0)

    /** Changes each time a write to the books or poems is done, so what shows them can read them again. */
    val writes: StateFlow<Int> = writeCount

    // --- Reading ---

    /** Every book on the shelf, from the database. */
    fun observeBooks(): Flow<List<Book>> = store.observeBooks()

    /** Deleted poems, for the bin. */
    fun observeBinPoems(): Flow<List<BinPoem>> = store.observeBinPoems()

    /** Every version of the poem, newest first, kept up to date. */
    fun observeHistory(poemId: String): Flow<List<PoemVersion>> = store.observeHistory(poemId)

    /** The poems of the book in page order, or null if they could not be read. */
    suspend fun poems(bookId: String): List<Poem>? = runCatching { locked { store.poems(bookId) } }.getOrNull()

    /** Every poem on the shelf with its current title and text, as of the last saved edit. */
    suspend fun searchablePoems(): List<SearchPoem> = locked { store.searchablePoems() }

    /** The poem with its current title and text, or null if there is none or it could not be read. */
    suspend fun poem(poemId: String): Poem? = runCatching { locked { store.poem(poemId) } }.getOrNull()

    /** The ids of the books the poem is in: its tags. Empty if they could not be read. */
    suspend fun bookIdsOf(poemId: String): Set<String> =
        runCatching { locked { store.bookIdsOf(poemId) } }.getOrDefault(emptySet())

    /** Everything the backup keeps, read at one moment. */
    suspend fun backupContents(): BackupContents = locked { store.backupContents() }

    /** Puts the poems of a backup back and returns how many it put back, or null if that failed. Poems that are stored already are left alone. */
    suspend fun restoreBackup(books: List<BackupBook>, poems: List<BackupPoem>): Int? =
        runCatching { write { store.restoreFromBackup(books, poems) } }.getOrNull()

    /** The ids of every poem stored, live or in the bin. */
    suspend fun poemIds(): Set<String> = locked { store.poemIds() }

    /** The notepad of the poem. */
    suspend fun notes(poemId: String): String = locked { store.notes(poemId) }

    // --- Books: each says whether it worked ---

    /** Renames the book and gives it the cover [color] (ARGB). */
    suspend fun editBook(id: String, name: String, color: Int): Boolean =
        runCatching { write { store.editBook(id, name, color) } }.isSuccess

    /**
     * Copies the books and poems in the directory [treeUri] into the app, once. Returns what was
     * imported, or null if it failed. It runs to the end even if what asked for it goes away.
     */
    suspend fun importDirectory(treeUri: Uri): ImportResult? = withContext(NonCancellable) {
        val importer = DirectoryImporter(context, settings, store, context.getString(R.string.misc_book))
        runCatching { write { withContext(Dispatchers.IO) { importer.importFrom(treeUri) } } }.getOrNull()
    }

    // --- Poems and the bin: done in the background ---

    /** Saves the poem as a new version, and puts it in the book if it wasn't. */
    fun savePoem(bookId: String, poem: Poem) = inBackground { save(bookId, poem) }

    /** Saves the poem as a new version, with exactly these books as its tags. [newTags] are made if they are in [bookIds]. */
    fun savePoem(poem: Poem, bookIds: Set<String>, newTags: List<NewTag> = emptyList()) =
        inBackground { savePoem(poem, bookIds, newTags) }

    /** Makes these books the poem's tags, exactly. [newTags] are made if they are in [bookIds]. */
    fun setBooks(poemId: String, bookIds: Set<String>, newTags: List<NewTag> = emptyList()) =
        inBackground { setBooks(poemId, bookIds, newTags) }

    /** Moves the poem to the bin, out of every book it is in. */
    fun binPoem(poemId: String) = inBackground { binPoem(poemId) }

    /** Puts the poems of the book in the order [orderedIds]. */
    fun reorder(bookId: String, orderedIds: List<String>) = inBackground { reorder(bookId, orderedIds) }

    /** Saves the poem's notepad. This is not an edit of the poem, so it makes no new version and is not a write that [writes] counts. */
    fun setNotes(poemId: String, notes: String) = inBackground(countsAsWrite = false) { setNotes(poemId, notes) }

    fun restorePoem(id: String) = inBackground { restorePoem(id) }

    fun deletePoemForever(id: String) = inBackground { deletePoemForever(id) }

    private suspend fun <T> locked(block: suspend () -> T): T = storeLock.withLock { block() }

    /** [block] as a write: under the lock, and counted in [writes] when it is done, however it ends. */
    private suspend fun <T> write(block: suspend () -> T): T = try {
        locked(block)
    } finally {
        writeCount.update { it + 1 }
    }

    private fun inBackground(countsAsWrite: Boolean = true, block: suspend PoemStore.() -> Unit) {
        scope.launch {
            runCatching {
                if (countsAsWrite) write { store.block() } else locked { store.block() }
            }
        }
    }
}
