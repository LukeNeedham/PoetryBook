package com.lukeneedham.poetrybook.data

/**
 * The page each book was left on, so it opens there again. Held in memory only: after the app
 * restarts every book opens on its contents page.
 */
class ReadingPlaces {
    private val poemIds = mutableMapOf<String, String>()

    /** The poem whose page the book was left on, or null for the contents page. */
    fun poemId(bookId: String): String? = poemIds[bookId]

    /** The book is on the page of the poem [poemId], or its contents page if null. */
    fun remember(bookId: String, poemId: String?) {
        if (poemId == null) poemIds.remove(bookId) else poemIds[bookId] = poemId
    }
}
