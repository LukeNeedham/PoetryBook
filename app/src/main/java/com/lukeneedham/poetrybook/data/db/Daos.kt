package com.lukeneedham.poetrybook.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** A book with how many live poems it has. */
data class BookRow(
    val id: String,
    val name: String,
    val color: Int?,
    val updatedAt: Long,
    val poemCount: Int,
    val shelf: String,
)

/** A poem with its latest version. */
data class PoemRow(
    val id: String,
    val title: String,
    val body: String,
    val shelf: String,
    val author: String,
)

/**
 * A live poem with its latest version, for searching, and one of its live books. A poem in several
 * books has a row for each, and a poem in none has one row without a book.
 */
data class SearchRow(
    val id: String,
    val bookId: String?,
    val bookName: String?,
    val bookColor: Int?,
    val title: String,
    val body: String,
    val author: String,
)

/** A poem, live or in the bin, with its latest version and when that was saved, for the backup. */
data class BackupPoemRow(
    val id: String,
    val title: String,
    val body: String,
    val modifiedAt: Long,
    val deletedAt: Long?,
    val shelf: String,
    val author: String,
)

/** A deleted poem with its latest version and the names of the books it was in, joined by commas. */
data class BinPoemRow(
    val id: String,
    val title: String,
    val body: String,
    val bookName: String,
    val deletedAt: Long,
    val shelf: String,
    val author: String,
)

/**
 * Joins a poem `p` to its newest version `v`. The primary key of poem_versions starts with poemId
 * and then createdAt, so the MAX is an index lookup. Every poem has at least one version, because
 * a poem and its first version are always inserted in the same transaction.
 */
private const val LATEST = "v.createdAt = (SELECT MAX(createdAt) FROM poem_versions WHERE poemId = p.id)"

@Dao
interface BookDao {
    /** The books on the shelf: those with at least one live poem. */
    @Query(
        "SELECT b.id, b.name, b.color, b.updatedAt, b.shelf, " +
            "(SELECT COUNT(*) FROM poem_books pb WHERE pb.bookId = b.id AND pb.position IS NOT NULL) AS poemCount " +
            "FROM books b WHERE EXISTS (SELECT 1 FROM poem_books pb WHERE pb.bookId = b.id AND pb.position IS NOT NULL)",
    )
    fun observeShelf(): Flow<List<BookRow>>

    @Insert
    suspend fun insert(book: BookEntity)

    @Query("SELECT COUNT(*) FROM books WHERE id = :id")
    suspend fun count(id: String): Int

    /** Every book, for the backup. */
    @Query("SELECT * FROM books")
    suspend fun all(): List<BookEntity>

    @Query("SELECT shelf FROM books WHERE id = :id")
    suspend fun shelf(id: String): String?

    @Query("UPDATE books SET name = :name, color = :color WHERE id = :id")
    suspend fun edit(id: String, name: String, color: Int)

    @Query("UPDATE books SET updatedAt = :at WHERE id = :id")
    suspend fun touch(id: String, at: Long)

    /**
     * Removes the book if no poem, live or in the bin, has its tag any more. The book Other of
     * either shelf is never removed.
     */
    @Query(
        "DELETE FROM books WHERE id = :id AND id NOT IN ('other', 'other-collected') " +
            "AND NOT EXISTS (SELECT 1 FROM poem_books WHERE bookId = :id)",
    )
    suspend fun deleteIfUnused(id: String)
}

@Dao
interface PoemDao {
    @Insert
    suspend fun insert(poem: PoemEntity)

    @Insert
    suspend fun insert(version: PoemVersionEntity)

    @Insert
    suspend fun insert(placement: PoemBookEntity)

    @Query("SELECT * FROM poems WHERE id = :id")
    suspend fun poem(id: String): PoemEntity?

    @Query(
        "SELECT p.id, v.title, v.body, p.shelf, p.author FROM poems p " +
            "JOIN poem_books pb ON pb.poemId = p.id " +
            "JOIN poem_versions v ON v.poemId = p.id AND $LATEST " +
            "WHERE pb.bookId = :bookId AND pb.position IS NOT NULL ORDER BY pb.position",
    )
    suspend fun poems(bookId: String): List<PoemRow>

    /** A poem with its latest version, in the bin or not. */
    @Query(
        "SELECT p.id, v.title, v.body, p.shelf, p.author FROM poems p " +
            "JOIN poem_versions v ON v.poemId = p.id AND $LATEST WHERE p.id = :id",
    )
    suspend fun row(id: String): PoemRow?

    /** Every poem, live or in the bin, with its latest version, for the backup. */
    @Query(
        "SELECT p.id, v.title, v.body, v.createdAt AS modifiedAt, p.deletedAt, p.shelf, p.author FROM poems p " +
            "JOIN poem_versions v ON v.poemId = p.id AND $LATEST ORDER BY p.id",
    )
    suspend fun backupRows(): List<BackupPoemRow>

    /** Every tag of every poem, for the backup. */
    @Query("SELECT * FROM poem_books")
    suspend fun allPlacements(): List<PoemBookEntity>

    @Query("SELECT COUNT(*) FROM poem_books WHERE bookId = :bookId AND position IS NOT NULL")
    suspend fun count(bookId: String): Int

    @Query("SELECT * FROM poem_versions WHERE poemId = :poemId ORDER BY createdAt DESC LIMIT 1")
    suspend fun latestVersion(poemId: String): PoemVersionEntity?

    @Query("SELECT * FROM poem_versions WHERE poemId = :poemId ORDER BY createdAt DESC")
    fun observeVersions(poemId: String): Flow<List<PoemVersionEntity>>

    @Query("SELECT * FROM poem_versions WHERE poemId = :poemId AND createdAt = :createdAt")
    suspend fun version(poemId: String, createdAt: Long): PoemVersionEntity?

    /** Overwrites the text of the version saved at [createdAt] and gives it the time [newCreatedAt]: for collected poems, which keep no history. */
    @Query(
        "UPDATE poem_versions SET createdAt = :newCreatedAt, title = :title, body = :body " +
            "WHERE poemId = :poemId AND createdAt = :createdAt",
    )
    suspend fun overwriteVersion(poemId: String, createdAt: Long, newCreatedAt: Long, title: String, body: String)

    @Query("UPDATE poems SET author = :author WHERE id = :id")
    suspend fun setAuthor(id: String, author: String)

    @Query("SELECT notes FROM poems WHERE id = :id")
    suspend fun notes(id: String): String?

    @Query("UPDATE poems SET notes = :notes WHERE id = :id")
    suspend fun setNotes(id: String, notes: String)

    /** The ids of every poem that is in the book, live or binned, live ones in page order first. */
    @Query("SELECT poemId FROM poem_books WHERE bookId = :bookId ORDER BY position IS NULL, position")
    suspend fun poemIdsIn(bookId: String): List<String>

    /** The poem's tags: every book it is in, in the bin or not. */
    @Query("SELECT * FROM poem_books WHERE poemId = :poemId")
    suspend fun placements(poemId: String): List<PoemBookEntity>

    /** The ids of the book's live poems, first page first. */
    @Query("SELECT poemId FROM poem_books WHERE bookId = :bookId AND position IS NOT NULL ORDER BY position")
    suspend fun liveIds(bookId: String): List<String>

    /** Puts a poem on page [position] of the book. It must already be in it, and the page must be free: see [parkPositions]. */
    @Query("UPDATE poem_books SET position = :position WHERE poemId = :poemId AND bookId = :bookId")
    suspend fun setPosition(poemId: String, bookId: String, position: Int?)

    /** Takes the poem out of the book. */
    @Query("DELETE FROM poem_books WHERE poemId = :poemId AND bookId = :bookId")
    suspend fun removePlacement(poemId: String, bookId: String)

    /** Every live poem of the shelf (collected or not) with its latest version, once for each of its live books, books by name. */
    @Query(
        "SELECT p.id, b.id AS bookId, b.name AS bookName, b.color AS bookColor, v.title, v.body, p.author FROM poems p " +
            "JOIN poem_versions v ON v.poemId = p.id AND $LATEST " +
            "LEFT JOIN poem_books pb ON pb.poemId = p.id AND pb.position IS NOT NULL " +
            "LEFT JOIN books b ON b.id = pb.bookId " +
            "WHERE p.deletedAt IS NULL AND (p.shelf = 'Collected') = :collected ORDER BY p.id, b.name",
    )
    suspend fun searchable(collected: Boolean): List<SearchRow>

    /** Moves the poem to the bin: it gets a deletion time. Its pages are taken away separately, see [setPosition]. */
    @Query("UPDATE poems SET deletedAt = :at WHERE id = :id")
    suspend fun bin(id: String, at: Long)

    /** Takes the poem out of the bin. Its pages are given back separately, see [setPosition]. */
    @Query("UPDATE poems SET deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: String)

    // Positions are unique per book (a unique index), and SQLite checks that after every row it
    // changes, not at the end of the statement. So adding or subtracting 1 across a range could
    // briefly put two poems on one page and fail. Instead, rows are first parked on negative
    // pages, which can't clash with real ones or each other, and then moved to their final page.

    /** Step 1 of closing a gap: parks the live poems after page [after] on pages -(p). */
    @Query("UPDATE poem_books SET position = -position WHERE bookId = :bookId AND position > :after")
    suspend fun parkAfter(bookId: String, after: Int)

    /** Step 2 of closing a gap: moves parked poems (page -(p)) to page p - 1. */
    @Query("UPDATE poem_books SET position = -position - 1 WHERE bookId = :bookId AND position < 0")
    suspend fun settleParkedDown(bookId: String)

    /** Step 1 of reordering: parks all the book's live poems on pages -1, -2… */
    @Query("UPDATE poem_books SET position = -position - 1 WHERE bookId = :bookId AND position >= 0")
    suspend fun parkPositions(bookId: String)

    /** Removes the poem for good, with all its versions and tags. */
    @Query("DELETE FROM poems WHERE id = :id")
    suspend fun delete(id: String)

    @Query(
        "SELECT p.id, v.title, v.body, " +
            "COALESCE((SELECT group_concat(b.name, ', ') FROM poem_books pb JOIN books b ON b.id = pb.bookId " +
            "WHERE pb.poemId = p.id), '') AS bookName, p.deletedAt AS deletedAt, p.shelf, p.author FROM poems p " +
            "JOIN poem_versions v ON v.poemId = p.id AND $LATEST " +
            "WHERE p.deletedAt IS NOT NULL ORDER BY p.deletedAt DESC",
    )
    fun observeBin(): Flow<List<BinPoemRow>>
}
