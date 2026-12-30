package com.lukeneedham.poetrybook.data

import com.lukeneedham.poetrybook.data.db.OtherBookId

/**
 * One of the two bookshelves. Every book and every poem is on exactly one, chosen when it is made and never changed: a
 * tag is never shared between shelves. [Personal] holds the poems the user wrote, [Collected] those other people wrote.
 * Which shelf a poem is on is stored on its own, apart from its author, so that a collected poem with no known author
 * is never taken for one of the user's.
 *
 * @property otherBookId the id of this shelf's book "Other", which holds its poems that have no other tag.
 */
enum class Shelf(val otherBookId: String) {
    Personal(OtherBookId),
    Collected("other-collected"),
    ;

    companion object {
        /** The shelf stored as [name]. A name this build does not know is [Personal], so that nothing vanishes from both shelves. */
        fun fromName(name: String?): Shelf = entries.firstOrNull { it.name == name } ?: Personal

        /** Whether [bookId] is the book Other of either shelf. */
        fun isOtherBookId(bookId: String): Boolean = entries.any { it.otherBookId == bookId }
    }
}
