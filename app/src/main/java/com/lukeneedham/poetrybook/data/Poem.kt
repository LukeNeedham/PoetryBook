package com.lukeneedham.poetrybook.data

/**
 * One page of the book: the current title and text of a poem. Line breaks in [body] are the poem's lines.
 *
 * @property shelf the shelf it is on, which never changes once it is saved.
 * @property author who wrote a collected poem, empty if not known. A personal poem has none.
 */
data class Poem(
    val id: String,
    val title: String = "",
    val body: String = "",
    val shelf: Shelf = Shelf.Personal,
    val author: String = "",
) {
    /** Nothing written yet: a new poem like that is not saved. */
    val isBlank: Boolean
        get() = title.isBlank() && body.isBlank()
}

/**
 * One entry in a poem's history: the title and text the poem had from [createdAt] (epoch millis)
 * until the next version. The notepad isn't part of a version; it belongs to the whole poem.
 */
data class PoemVersion(
    val createdAt: Long,
    val title: String,
    val body: String,
)

/** A deleted poem waiting in the bin, as it was when it was deleted. [bookName] names the books it was in, joined by commas, and is empty if it was in none. It goes back to its [shelf]. */
data class BinPoem(
    val id: String,
    val title: String,
    val body: String,
    val bookName: String,
    val deletedAt: Long,
    val shelf: Shelf = Shelf.Personal,
    val author: String = "",
)

/** True if saving [title] and [body] would change a poem whose latest version is [latest]. */
fun isNewVersion(latest: PoemVersion?, title: String, body: String): Boolean =
    latest == null || latest.title != title || latest.body != body
