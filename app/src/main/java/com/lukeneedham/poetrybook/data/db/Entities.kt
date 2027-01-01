package com.lukeneedham.poetrybook.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// The schema, its relations and the reasons for them are written up in docs/database.md.
// Timestamps are epoch milliseconds (UTC). Ids are random UUID strings generated in the app.

/** The id of the personal shelf's book Other; see `Shelf.otherBookId` for the other shelf's. */
const val OtherBookId = "other"

/** The name of each shelf's book Other, which holds its poems that have no other tag. See [BookEntity] and `Shelf.otherBookId`. */
const val OtherBookName = "Other"

/**
 * A book on the shelf.
 *
 * - [color] is the cover colour as ARGB; null means "never chosen", and the UI derives a default from the name.
 * - [updatedAt] is deliberately stored rather than derived from the poems' versions: the shelf sorts
 *   by it, and it must also survive a restore (which sets it from the backup) and poems moving to the bin.
 *
 * A book is a tag: the poems in it are the poems that have it ([PoemBookEntity]). There is no way
 * to delete a book. It is on the shelf only while a live poem has its tag; a poem in the bin keeps
 * its tags, so the book comes back when the poem is restored. The row is deleted when no poem at all,
 * live or in the bin, has the tag any more, and that is the only way a book goes.
 *
 * Each shelf ([shelf], the name of a `Shelf`) has books of its own, and a poem only has tags of its own shelf.
 *
 * One book of each shelf is special: the one with id `Shelf.otherBookId`, called [OtherBookName]. A poem is never without a tag: a poem
 * with no other tag has this one, and loses it as soon as it gets another. It is made when the first
 * poem needs it, and unlike the others its row is never deleted.
 *
 * Book names are not unique: two books may share a name.
 */
@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val name: String,
    val color: Int?,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "Personal") val shelf: String = "Personal",
)

/**
 * A poem: the identity that all of its versions hang off, plus the things that belong to the poem
 * as a whole rather than to one version.
 *
 * The title and text are not here. They are in [PoemVersionEntity]; the poem's current title and
 * text are those of its newest version, which is looked up rather than copied here, so there is
 * exactly one place each fact is stored.
 *
 * A poem belongs to no book of its own: the books it is in are its tags, in [PoemBookEntity]
 * (many poems to many books). A poem may have no tag at all.
 *
 * - [shelf] is the name of the `Shelf` the poem is on. It never changes.
 * - [author] is who wrote a collected poem, or empty if that isn't known. It is not what says which shelf a poem is on.
 *   A personal poem has none. Like [notes] it isn't part of a version.
 * - [notes] is the poem's notepad: one per poem and shared by every version, which is why it is a
 *   column here (one-to-one) and not in the version table.
 * - [deletedAt] is null for a live poem; non-null means it is in the bin since then. A binned poem
 *   keeps its versions, notes and tags (but not its pages: see [PoemBookEntity.position]).
 */
@Entity(tableName = "poems")
data class PoemEntity(
    @PrimaryKey val id: String,
    val notes: String = "",
    val deletedAt: Long? = null,
    @ColumnInfo(defaultValue = "Personal") val shelf: String = "Personal",
    @ColumnInfo(defaultValue = "") val author: String = "",
)

/**
 * A poem being in a book: the tag. Many poems to many books.
 *
 * - [position] is the page number, counting from 0, among the book's live poems. It is dense
 *   (0, 1, 2… with no gaps) and unique within a book, which the unique index enforces. It is NULL
 *   exactly when the poem is in the bin: a binned poem has no page in any of its books, and a
 *   restored one goes to the end of each. SQLite treats NULLs as distinct, so any number of binned
 *   poems fit under the unique index. Moving a range of poems therefore has to avoid briefly
 *   duplicating a page: see the park/settle queries in [PoemDao].
 * - Deleting a book for good deletes its rows here, not its poems: they just lose that tag.
 *   Deleting a poem for good deletes its rows here, and the poems after it close the gap.
 *
 * The unique index enforces the page order, serves "the live poems of a book in page order", the
 * app's hottest query, and covers the foreign key to [BookEntity] (its first column). The foreign
 * key to [PoemEntity] is covered by the primary key (its first column).
 */
@Entity(
    tableName = "poem_books",
    primaryKeys = ["poemId", "bookId"],
    foreignKeys = [
        ForeignKey(
            entity = PoemEntity::class,
            parentColumns = ["id"],
            childColumns = ["poemId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["bookId", "position"], unique = true)],
)
data class PoemBookEntity(
    val poemId: String,
    val bookId: String,
    val position: Int?,
)

/**
 * One saved state of a poem's title and text: the poem as it was from [createdAt], when that edit
 * was saved, until the next version.
 *
 * Versions of a personal poem are append-only: the app never updates one. A collected poem has no history: it has one
 * version, which an edit overwrites. [createdAt] is what identifies a version
 * within its poem, so the key is the pair ([poemId], [createdAt]) — a timestamp alone would not be
 * unique across poems, as a restore creates many at once. The app keeps the timestamps of one
 * poem strictly increasing, so newest-first order is well defined.
 *
 * Deleting a poem for good deletes all its versions. The key's index also serves the foreign key
 * and "the newest version of a poem".
 */
@Entity(
    tableName = "poem_versions",
    primaryKeys = ["poemId", "createdAt"],
    foreignKeys = [
        ForeignKey(
            entity = PoemEntity::class,
            parentColumns = ["id"],
            childColumns = ["poemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class PoemVersionEntity(
    val poemId: String,
    val createdAt: Long,
    val title: String,
    val body: String,
)
