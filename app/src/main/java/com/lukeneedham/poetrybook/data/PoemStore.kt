package com.lukeneedham.poetrybook.data

import androidx.room.withTransaction
import com.lukeneedham.poetrybook.data.backup.BackupBook
import com.lukeneedham.poetrybook.data.backup.BackupContents
import com.lukeneedham.poetrybook.data.backup.BackupPoem
import com.lukeneedham.poetrybook.data.db.BookEntity
import com.lukeneedham.poetrybook.data.db.BookRow
import com.lukeneedham.poetrybook.data.db.OtherBookName
import com.lukeneedham.poetrybook.data.db.PoemBookEntity
import com.lukeneedham.poetrybook.data.db.PoemEntity
import com.lukeneedham.poetrybook.data.db.PoemRow
import com.lukeneedham.poetrybook.data.db.PoemVersionEntity
import com.lukeneedham.poetrybook.data.db.PoetryDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Everything the app does with books, poems, their history and the bin. A book is a tag: a poem
 * is in every book that has it as a tag, which may be none. A poem's current title and text are
 * its latest version. Books and poems are each on one [Shelf], and a poem only has tags of its own
 * shelf. Each call is one transaction.
 */
class PoemStore(
    private val db: PoetryDatabase,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val books = db.bookDao()
    private val poems = db.poemDao()

    // --- Books ---

    fun observeBooks(): Flow<List<Book>> = books.observeShelf().map { rows -> rows.map { it.toBook() } }

    suspend fun createBook(name: String, color: Int? = null, shelf: Shelf = Shelf.Personal): Book = db.withTransaction {
        val at = now()
        val entity = BookEntity(newId(), name.trim(), color, updatedAt = at, shelf = shelf.name)
        books.insert(entity)
        Book(entity.id, entity.name, poemCount = 0, color = color, updatedAt = at, shelf = shelf)
    }

    suspend fun editBook(id: String, name: String, color: Int) {
        books.edit(id, name.trim(), color)
    }

    // --- Poems ---

    /** The live poems of the book, in page order. */
    suspend fun poems(bookId: String): List<Poem> =
        poems.poems(bookId).map { it.toPoem() }

    /** The poem with its current title and text, in the bin or not, or null if there is none. */
    suspend fun poem(poemId: String): Poem? = poems.row(poemId)?.toPoem()

    /** The ids of the books the poem is in: its tags. */
    suspend fun bookIdsOf(poemId: String): Set<String> = poems.placements(poemId).map { it.bookId }.toSet()

    /**
     * Saves [poem] as the poem's newest version, if that differs from the version it has now, and
     * makes sure it is in the book. A poem that isn't stored yet is added on its [Poem.shelf], and is put at
     * the end of the book if it wasn't in it; a book of the other shelf never takes it. A collected poem keeps
     * no history: the change overwrites it. Returns true if the poem changed.
     */
    suspend fun save(bookId: String, poem: Poem): Boolean = db.withTransaction {
        val at = now()
        val wrote = writeVersion(poem, at)
        val placed = poems.placements(poem.id).any { it.bookId == bookId }
        if (!wrote && placed) return@withTransaction false
        val bookShelf = shelfOfBook(bookId)
        // A book that doesn't exist is let through, to fail on the foreign key.
        if (!placed && (bookShelf == null || bookShelf == shelfOfPoem(poem.id))) {
            poems.insert(PoemBookEntity(poem.id, bookId, position = poems.count(bookId)))
        }
        keepOtherTagRight(poem.id, at)
        if (wrote) touchBooksOf(poem.id, at) else books.touch(bookId, at)
        wrote
    }

    /**
     * Saves [poem] as the poem's newest version, if that differs from the version it has now, and
     * makes [bookIds] its tags, exactly. [newTags] are tags that don't exist yet; each is made, as a
     * book of the poem's shelf, if [bookIds] has its id. Returns true if the poem changed.
     */
    suspend fun savePoem(poem: Poem, bookIds: Set<String>, newTags: List<NewTag> = emptyList()): Boolean =
        db.withTransaction {
            val at = now()
            val wrote = writeVersion(poem, at)
            createTags(newTags, bookIds, shelfOfPoem(poem.id) ?: poem.shelf, at)
            setBooksInTransaction(poem.id, bookIds, at)
            if (wrote) touchBooksOf(poem.id, at)
            wrote
        }

    /** Makes the books of the [newTags] that [bookIds] has, so that the poem about to get them has them to be in. */
    private suspend fun createTags(newTags: List<NewTag>, bookIds: Set<String>, shelf: Shelf, at: Long) {
        newTags.filter { it.id in bookIds && books.count(it.id) == 0 }.forEach {
            books.insert(BookEntity(it.id, it.name.trim(), null, updatedAt = at, shelf = shelf.name))
        }
    }

    /**
     * Makes [bookIds] the poem's tags, exactly. A book it is added to takes it as the last page;
     * a book it leaves closes the gap it leaves. The book Other isn't chosen: a poem is in it
     * exactly when it has no other tag, so an empty [bookIds] puts the poem in Other. A book of
     * the other shelf is left out.
     */
    suspend fun setBooks(poemId: String, bookIds: Set<String>, newTags: List<NewTag> = emptyList()) =
        db.withTransaction {
            val at = now()
            createTags(newTags, bookIds, shelfOfPoem(poemId) ?: return@withTransaction, at)
            setBooksInTransaction(poemId, bookIds, at)
        }

    private suspend fun setBooksInTransaction(poemId: String, bookIds: Set<String>, at: Long) {
        val poem = poems.poem(poemId) ?: return
        val existing = poems.placements(poemId)
        val shelf = Shelf.fromName(poem.shelf)
        val wanted = bookIds.filter { !Shelf.isOtherBookId(it) && shelfOfBook(it) == shelf }.toSet()
        existing.filter { !Shelf.isOtherBookId(it.bookId) && it.bookId !in wanted }.forEach { placement ->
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
        val shelf = Shelf.fromName(poem.shelf)
        val otherId = shelf.otherBookId
        val placements = poems.placements(poemId)
        val other = placements.firstOrNull { it.bookId == otherId }
        val hasRealTag = placements.any { it.bookId != otherId }
        if (!hasRealTag && other == null) {
            if (books.count(otherId) == 0) {
                books.insert(BookEntity(otherId, OtherBookName, null, updatedAt = at, shelf = shelf.name))
            }
            val page = if (poem.deletedAt == null) poems.count(otherId) else null
            poems.insert(PoemBookEntity(poemId, otherId, page))
            books.touch(otherId, at)
        } else if (hasRealTag && other != null) {
            poems.removePlacement(poemId, otherId)
            other.position?.let { closeGap(otherId, it) }
            books.touch(otherId, at)
        }
    }

    /**
     * Writes what changed of the poem, and the poem itself if it is new. A personal poem gets a new version; a
     * collected one keeps no history, so its version is overwritten, also when only its author changed, so that
     * the time says when it was last saved. False if nothing changed.
     */
    private suspend fun writeVersion(poem: Poem, at: Long): Boolean {
        val latest = poems.latestVersion(poem.id)
        val stored = poems.poem(poem.id)
        val shelf = stored?.let { Shelf.fromName(it.shelf) } ?: poem.shelf
        val author = if (shelf == Shelf.Collected) poem.author.trim() else ""
        val authorChanged = stored != null && stored.author != author
        if (!isNewVersion(latest?.toVersion(), poem.title, poem.body) && !authorChanged) return false
        if (stored == null) poems.insert(PoemEntity(poem.id, shelf = shelf.name, author = author))
        if (authorChanged) poems.setAuthor(poem.id, author)
        // Versions of one poem are keyed by time, so keep them strictly increasing.
        val createdAt = maxOf(at, (latest?.createdAt ?: Long.MIN_VALUE) + 1)
        if (latest != null && shelf == Shelf.Collected) {
            poems.overwriteVersion(poem.id, latest.createdAt, createdAt, poem.title, poem.body)
        } else {
            poems.insert(PoemVersionEntity(poem.id, createdAt, poem.title, poem.body))
        }
        return true
    }

    private suspend fun shelfOfPoem(poemId: String): Shelf? = poems.poem(poemId)?.let { Shelf.fromName(it.shelf) }

    private suspend fun shelfOfBook(bookId: String): Shelf? = books.shelf(bookId)?.let(Shelf::fromName)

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

    /** Every live poem on the [shelf], for searching. */
    suspend fun searchablePoems(shelf: Shelf = Shelf.Personal): List<SearchPoem> =
        poems.searchable(collected = shelf == Shelf.Collected).groupBy { it.id }.values.map { rows ->
            val poem = rows.first()
            val tags = rows.mapNotNull { row ->
                row.bookId?.takeIf { !Shelf.isOtherBookId(it) }?.let { SearchTag(it, row.bookName.orEmpty(), row.bookColor) }
            }
            SearchPoem(poem.id, poem.bookId, poem.title, poem.body, tags, poem.author)
        }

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
        rows.map { BinPoem(it.id, it.title, it.body, it.bookName, it.deletedAt, Shelf.fromName(it.shelf), it.author) }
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
            books = books.all().map { BackupBook(it.id, it.name, it.color, it.updatedAt, Shelf.fromName(it.shelf)) },
            poems = poems.backupRows().map {
                BackupPoem(
                    it.id, it.title, it.body, it.modifiedAt, it.deletedAt, tags[it.id].orEmpty().sorted(),
                    Shelf.fromName(it.shelf), it.author,
                )
            },
        )
    }

    /**
     * Puts the poems of a backup back, in one transaction: every poem in [restored] that isn't stored
     * yet (by id), with its text, its time, whether it is in the bin and its tags. A tag is a book that
     * is made from [backupBooks] if it isn't there; one that isn't in [backupBooks] is left off. A poem is the last
     * page of each of its books, and a poem left with no tag goes in Other. A poem that is already
     * stored is left as it is, except that if the backup's is newer and differs, its text is added to its
     * history as its newest version (a collected poem, which keeps no history, has its text and author
     * overwritten). Poems come back on their shelf, with tags of that shelf only. Returns how many poems were
     * put back or updated.
     */
    suspend fun restoreFromBackup(backupBooks: List<BackupBook>, restored: List<BackupPoem>): Int = db.withTransaction {
        val at = now()
        val backedUpBooks = backupBooks.associateBy { it.id }
        var count = 0
        // Page order isn't kept in a backup: the poems come back in the order they were last saved.
        restored.sortedWith(compareBy({ it.modifiedAt }, { it.id })).forEach { poem ->
            val stored = poems.poem(poem.id)
            if (stored != null) {
                // A poem the app has keeps everything it has, apart from older text than the backup's.
                val latest = poems.latestVersion(poem.id) ?: return@forEach
                if (poem.modifiedAt <= latest.createdAt) return@forEach
                val textDiffers = latest.title != poem.title || latest.body != poem.body
                if (Shelf.fromName(stored.shelf) == Shelf.Collected) {
                    if (!textDiffers && stored.author == poem.author) return@forEach
                    poems.overwriteVersion(poem.id, latest.createdAt, poem.modifiedAt, poem.title, poem.body)
                    poems.setAuthor(poem.id, poem.author)
                } else {
                    if (!textDiffers) return@forEach
                    poems.insert(PoemVersionEntity(poem.id, poem.modifiedAt, poem.title, poem.body))
                }
                count++
                return@forEach
            }
            poems.insert(PoemEntity(poem.id, deletedAt = poem.deletedAt, shelf = poem.shelf.name, author = poem.author))
            poems.insert(PoemVersionEntity(poem.id, if (poem.modifiedAt > 0) poem.modifiedAt else at, poem.title, poem.body))
            poem.bookIds.filter { !Shelf.isOtherBookId(it) }.distinct().forEach { bookId ->
                if (books.count(bookId) == 0) {
                    val book = backedUpBooks[bookId]?.takeIf { it.shelf == poem.shelf } ?: return@forEach
                    books.insert(BookEntity(book.id, book.name, book.color, book.updatedAt, book.shelf.name))
                } else if (shelfOfBook(bookId) != poem.shelf) {
                    return@forEach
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

    private fun BookRow.toBook() = Book(id, name, poemCount, color, updatedAt, Shelf.fromName(shelf))

    private fun PoemRow.toPoem() = Poem(id, title, body, Shelf.fromName(shelf), author)

    private fun PoemVersionEntity.toVersion() = PoemVersion(createdAt, title, body)

    private fun newId() = UUID.randomUUID().toString()
}
