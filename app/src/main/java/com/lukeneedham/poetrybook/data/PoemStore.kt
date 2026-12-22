package com.lukeneedham.poetrybook.data

import androidx.room.withTransaction
import com.lukeneedham.poetrybook.data.backup.BackupBook
import com.lukeneedham.poetrybook.data.backup.BackupContents
import com.lukeneedham.poetrybook.data.backup.BackupPoem
import com.lukeneedham.poetrybook.data.db.BookEntity
import com.lukeneedham.poetrybook.data.db.BookRow
import com.lukeneedham.poetrybook.data.db.OtherBookId
import com.lukeneedham.poetrybook.data.db.OtherBookName
import com.lukeneedham.poetrybook.data.db.PoemBookEntity
import com.lukeneedham.poetrybook.data.db.PoemEntity
import com.lukeneedham.poetrybook.data.db.PoemVersionEntity
import com.lukeneedham.poetrybook.data.db.PoetryDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/** A poem read from a directory, on its way into the database. */
data class ImportedPoem(val title: String, val body: String, val modifiedAt: Long)

/** A book read from a directory, on its way into the database. [updatedAt] 0 means unknown. */
data class ImportedBook(val name: String, val color: Int?, val poems: List<ImportedPoem>, val updatedAt: Long)

/**
 * Everything the app does with books, poems, their history and the bin. A book is a tag: a poem
 * is in every book that has it as a tag, which may be none. A poem's current title and text are
 * its latest version. Each call is one transaction.
 */
class PoemStore(
    private val db: PoetryDatabase,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val books = db.bookDao()
    private val poems = db.poemDao()

    // --- Books ---

    fun observeBooks(): Flow<List<Book>> = books.observeShelf().map { rows -> rows.map { it.toBook() } }

    suspend fun createBook(name: String, color: Int? = null): Book = db.withTransaction {
        val at = now()
        val entity = BookEntity(newId(), name.trim(), color, updatedAt = at)
        books.insert(entity)
        Book(entity.id, entity.name, poemCount = 0, color = color, updatedAt = at)
    }

    suspend fun editBook(id: String, name: String, color: Int) {
        books.edit(id, name.trim(), color)
    }

    // --- Poems ---

    /** The live poems of the book, in page order. */
    suspend fun poems(bookId: String): List<Poem> =
        poems.poems(bookId).map { Poem(it.id, it.title, it.body) }

    /** The poem with its current title and text, in the bin or not, or null if there is none. */
    suspend fun poem(poemId: String): Poem? = poems.row(poemId)?.let { Poem(it.id, it.title, it.body) }

    /** The ids of the books the poem is in: its tags. */
    suspend fun bookIdsOf(poemId: String): Set<String> = poems.placements(poemId).map { it.bookId }.toSet()

    /**
     * Saves [poem] as the poem's newest version, if that differs from the version it has now, and
     * makes sure it is in the book. A poem that isn't stored yet is added, and is put at the end of
     * the book if it wasn't in it. Returns true if a version was written.
     */
    suspend fun save(bookId: String, poem: Poem): Boolean = db.withTransaction {
        val at = now()
        val wrote = writeVersion(poem, at)
        val placed = poems.placements(poem.id).any { it.bookId == bookId }
        if (!wrote && placed) return@withTransaction false
        if (!placed) poems.insert(PoemBookEntity(poem.id, bookId, position = poems.count(bookId)))
        keepOtherTagRight(poem.id, at)
        if (wrote) touchBooksOf(poem.id, at) else books.touch(bookId, at)
        wrote
    }

    /**
     * Saves [poem] as the poem's newest version, if that differs from the version it has now, and
     * makes [bookIds] its tags, exactly. [newTags] are tags that don't exist yet; each is made, as a
     * book, if [bookIds] has its id. Returns true if a version was written.
     */
    suspend fun savePoem(poem: Poem, bookIds: Set<String>, newTags: List<NewTag> = emptyList()): Boolean =
        db.withTransaction {
            val at = now()
            val wrote = writeVersion(poem, at)
            createTags(newTags, bookIds, at)
            setBooksInTransaction(poem.id, bookIds, at)
            if (wrote) touchBooksOf(poem.id, at)
            wrote
        }

    /** Makes the books of the [newTags] that [bookIds] has, so that the poem about to get them has them to be in. */
    private suspend fun createTags(newTags: List<NewTag>, bookIds: Set<String>, at: Long) {
        newTags.filter { it.id in bookIds && books.count(it.id) == 0 }.forEach {
            books.insert(BookEntity(it.id, it.name.trim(), null, updatedAt = at))
        }
    }

    /**
     * Makes [bookIds] the poem's tags, exactly. A book it is added to takes it as the last page;
     * a book it leaves closes the gap it leaves. The book Other isn't chosen: a poem is in it
     * exactly when it has no other tag, so an empty [bookIds] puts the poem in Other.
     */
    suspend fun setBooks(poemId: String, bookIds: Set<String>, newTags: List<NewTag> = emptyList()) =
        db.withTransaction {
            val at = now()
            createTags(newTags, bookIds, at)
            setBooksInTransaction(poemId, bookIds, at)
        }

    private suspend fun setBooksInTransaction(poemId: String, bookIds: Set<String>, at: Long) {
        val poem = poems.poem(poemId) ?: return
        val existing = poems.placements(poemId)
        val wanted = bookIds - OtherBookId
        existing.filter { it.bookId != OtherBookId && it.bookId !in wanted }.forEach { placement ->
            poems.removePlacement(poemId, placement.bookId)
            val page = placement.position
            if (page != null) closeGap(placement.bookId, page)
            books.touch(placement.bookId, at)
            // A book nobody has the tag of any more is gone.
            books.deleteIfUnused(placement.bookId)
        }
        val existingIds = existing.map { it.bookId }.toSet()
        (wanted - existingIds).forEach { bookId ->
            val page = if (poem.deletedAt == null) poems.count(bookId) else null
            poems.insert(PoemBookEntity(poemId, bookId, page))
            books.touch(bookId, at)
        }
        keepOtherTagRight(poemId, at)
    }

    /**
     * Keeps the rule that a poem is never without a tag: a poem with no tag but Other has only
     * Other, and a poem with none at all is put in Other, which is made if it isn't there yet.
     */
    private suspend fun keepOtherTagRight(poemId: String, at: Long) {
        val poem = poems.poem(poemId) ?: return
        val placements = poems.placements(poemId)
        val other = placements.firstOrNull { it.bookId == OtherBookId }
        val hasRealTag = placements.any { it.bookId != OtherBookId }
        if (!hasRealTag && other == null) {
            if (books.count(OtherBookId) == 0) books.insert(BookEntity(OtherBookId, OtherBookName, null, updatedAt = at))
            val page = if (poem.deletedAt == null) poems.count(OtherBookId) else null
            poems.insert(PoemBookEntity(poemId, OtherBookId, page))
            books.touch(OtherBookId, at)
        } else if (hasRealTag && other != null) {
            poems.removePlacement(poemId, OtherBookId)
            other.position?.let { closeGap(OtherBookId, it) }
            books.touch(OtherBookId, at)
        }
    }

    /** Writes the poem's new version, and the poem with it if it is new. False if it is the same as the newest. */
    private suspend fun writeVersion(poem: Poem, at: Long): Boolean {
        val latest = poems.latestVersion(poem.id)
        if (!isNewVersion(latest?.toVersion(), poem.title, poem.body)) return false
        if (latest == null) poems.insert(PoemEntity(poem.id))
        // Versions of one poem are keyed by time, so keep them strictly increasing.
        val createdAt = maxOf(at, (latest?.createdAt ?: Long.MIN_VALUE) + 1)
        poems.insert(PoemVersionEntity(poem.id, createdAt, poem.title, poem.body))
        return true
    }

    private suspend fun touchBooksOf(poemId: String, at: Long) {
        poems.placements(poemId).forEach { books.touch(it.bookId, at) }
    }

    /** The pages after [page] of the book move up one, to fill the gap a poem left there. */
    private suspend fun closeGap(bookId: String, page: Int) {
        poems.parkAfter(bookId, page)
        poems.settleParkedDown(bookId)
    }

    /**
     * Stores the page order: [orderedIds] are the book's stored poems, first page first. Any live
     * poem missing from the list keeps its relative order after the listed ones, so the pages stay
     * a complete 0..n-1 whatever is passed in.
     */
    suspend fun reorder(bookId: String, orderedIds: List<String>) = db.withTransaction {
        val live = poems.liveIds(bookId)
        val liveSet = live.toSet()
        val wanted = orderedIds.filter { it in liveSet }.distinct()
        val order = wanted + live.filter { it !in wanted.toSet() }
        poems.parkPositions(bookId)
        order.forEachIndexed { index, id -> poems.setPosition(id, bookId, index) }
        books.touch(bookId, now())
    }

    /** Every live poem on the shelf, for searching. */
    suspend fun searchablePoems(): List<SearchPoem> =
        poems.searchable().map { SearchPoem(it.id, it.bookId, it.bookName.orEmpty(), it.title, it.body, it.bookColor) }

    suspend fun notes(poemId: String): String = poems.notes(poemId).orEmpty()

    suspend fun setNotes(poemId: String, notes: String) = poems.setNotes(poemId, notes)

    /** The poem's versions, newest first. */
    fun observeHistory(poemId: String): Flow<List<PoemVersion>> =
        poems.observeVersions(poemId).map { rows -> rows.map { it.toVersion() } }

    suspend fun version(poemId: String, createdAt: Long): PoemVersion? =
        poems.version(poemId, createdAt)?.toVersion()

    // --- Bin ---

    /** Moves the poem to the bin. It loses its page in every book, and the poems after it move up one. */
    suspend fun binPoem(poemId: String) = db.withTransaction {
        val poem = poems.poem(poemId) ?: return@withTransaction
        if (poem.deletedAt != null) return@withTransaction // already in the bin
        val at = now()
        poems.bin(poemId, at)
        poems.placements(poemId).forEach { placement ->
            val page = placement.position ?: return@forEach
            poems.setPosition(poemId, placement.bookId, null)
            closeGap(placement.bookId, page)
            books.touch(placement.bookId, at)
        }
    }

    fun observeBinPoems(): Flow<List<BinPoem>> = poems.observeBin().map { rows ->
        rows.map { BinPoem(it.id, it.title, it.body, it.bookName, it.deletedAt) }
    }

    /** Puts the poem back in its books, as the last page of each. It doesn't get its old pages back. */
    suspend fun restorePoem(poemId: String) = db.withTransaction {
        val poem = poems.poem(poemId) ?: return@withTransaction
        if (poem.deletedAt == null) return@withTransaction // not in the bin
        poems.restore(poemId)
        val at = now()
        poems.placements(poemId).forEach { placement ->
            poems.setPosition(poemId, placement.bookId, poems.count(placement.bookId))
            books.touch(placement.bookId, at)
        }
    }

    /** Wipes the poem and all its history, and the books only it had the tag of. */
    suspend fun deletePoemForever(poemId: String) = db.withTransaction {
        val placements = poems.placements(poemId)
        // A poem that is deleted without being binned first leaves no gap behind.
        placements.forEach { placement ->
            val page = placement.position ?: return@forEach
            poems.removePlacement(poemId, placement.bookId)
            closeGap(placement.bookId, page)
        }
        poems.delete(poemId)
        // A book nobody has the tag of any more is gone.
        placements.forEach { books.deleteIfUnused(it.bookId) }
    }

    // --- Backup ---

    /** Every book and every poem, in the bin or not, with its current title and text and its tags, read in one transaction. */
    suspend fun backupContents(): BackupContents = db.withTransaction {
        val tags = poems.allPlacements().groupBy({ it.poemId }, { it.bookId })
        BackupContents(
            books = books.all().map { BackupBook(it.id, it.name, it.color, it.updatedAt) },
            poems = poems.backupRows().map {
                BackupPoem(it.id, it.title, it.body, it.modifiedAt, it.deletedAt, tags[it.id].orEmpty().sorted())
            },
        )
    }

    /**
     * Puts the poems of a backup back, in one transaction: every poem in [restored] that isn't stored
     * yet (by id), with its text, its time, whether it is in the bin and its tags. A tag is a book that
     * is made from [backupBooks] if it isn't there; one that isn't in [backupBooks] is left off. A poem is the last
     * page of each of its books, and a poem left with no tag goes in Other. A poem that is already
     * stored is left alone. Returns how many poems were put back.
     */
    suspend fun restoreFromBackup(backupBooks: List<BackupBook>, restored: List<BackupPoem>): Int = db.withTransaction {
        val at = now()
        val backedUpBooks = backupBooks.associateBy { it.id }
        var count = 0
        // Page order isn't kept in a backup: the poems come back in the order they were last saved.
        restored.sortedWith(compareBy({ it.modifiedAt }, { it.id })).forEach { poem ->
            if (poems.poem(poem.id) != null) return@forEach
            poems.insert(PoemEntity(poem.id, deletedAt = poem.deletedAt))
            poems.insert(PoemVersionEntity(poem.id, if (poem.modifiedAt > 0) poem.modifiedAt else at, poem.title, poem.body))
            poem.bookIds.filter { it != OtherBookId }.distinct().forEach { bookId ->
                if (books.count(bookId) == 0) {
                    val book = backedUpBooks[bookId] ?: return@forEach
                    books.insert(BookEntity(book.id, book.name, book.color, book.updatedAt))
                }
                val page = if (poem.deletedAt == null) poems.count(bookId) else null
                poems.insert(PoemBookEntity(poem.id, bookId, page))
            }
            keepOtherTagRight(poem.id, at)
            count++
        }
        count
    }

    /** The ids of every poem stored, live or in the bin. */
    suspend fun poemIds(): Set<String> = poems.backupRows().map { it.id }.toSet()

    // --- Import ---

    /** Adds a book with these poems, each with a first version. Returns the new book's id. */
    suspend fun importBook(name: String, color: Int?, imported: List<ImportedPoem>, updatedAt: Long): String =
        db.withTransaction {
            val at = now()
            val book = BookEntity(newId(), name.trim(), color, updatedAt = if (updatedAt > 0) updatedAt else at)
            books.insert(book)
            imported.forEachIndexed { index, poem ->
                val id = newId()
                poems.insert(PoemEntity(id))
                poems.insert(PoemBookEntity(id, book.id, position = index))
                poems.insert(
                    PoemVersionEntity(id, if (poem.modifiedAt > 0) poem.modifiedAt else at, poem.title, poem.body),
                )
            }
            // A folder with no poems makes no book: a book is only there while a poem has its tag.
            books.deleteIfUnused(book.id)
            book.id
        }

    /** Adds all these books in one transaction: either every one of them is imported, or none is. */
    suspend fun importBooks(imported: List<ImportedBook>): List<String> = db.withTransaction {
        imported.map { importBook(it.name, it.color, it.poems, it.updatedAt) }
    }

    private fun BookRow.toBook() = Book(id, name, poemCount, color, updatedAt)

    private fun PoemVersionEntity.toVersion() = PoemVersion(createdAt, title, body)

    private fun newId() = UUID.randomUUID().toString()
}
