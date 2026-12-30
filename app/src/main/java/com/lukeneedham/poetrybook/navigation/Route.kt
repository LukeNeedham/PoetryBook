package com.lukeneedham.poetrybook.navigation

// Aliased: inside Route, the name Shelf is the bookshelf page's own route.
import com.lukeneedham.poetrybook.data.Shelf as BookShelf
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Navigation 3 back stack keys: one member per page, so [Shelf] is `ShelfPage`. */
@Serializable
sealed interface Route : NavKey {
    /** The bookshelf, the app's home. */
    @Serializable
    data object Shelf : Route

    /** A book being read. [poemId] is a poem of it to open on, from a search result, or null. */
    @Serializable
    data class Book(val bookId: String, val poemId: String? = null) : Route

    /** Writes a poem, outside any book, and chooses its tags. [poemId] is a poem to edit, or null to write a new one on [shelf]. */
    @Serializable
    data class EditPoem(val poemId: String? = null, val shelf: BookShelf = BookShelf.Personal) : Route

    /** An earlier version of a poem, read-only. [createdAt] is the version's timestamp. */
    @Serializable
    data class History(val poemId: String, val createdAt: Long) : Route

    /** Search across every poem of a shelf. */
    @Serializable
    data class Search(val shelf: BookShelf) : Route

    @Serializable
    data object Settings : Route

    /** Debug hub (debug builds only), with the logs and crashes pages below it. */
    @Serializable
    data object Debug : Route

    @Serializable
    data object Logs : Route

    @Serializable
    data object Crashes : Route

    /** Deleted poems. */
    @Serializable
    data object Bin : Route

    @Serializable
    data class BinPoem(val poemId: String) : Route

}
