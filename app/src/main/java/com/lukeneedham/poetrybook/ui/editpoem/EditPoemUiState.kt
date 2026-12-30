package com.lukeneedham.poetrybook.ui.editpoem

import com.lukeneedham.poetrybook.data.Shelf
import com.lukeneedham.poetrybook.data.Book

/**
 * The page to write a poem and choose its tags.
 *
 * @property isLoaded false until a poem that already exists has been read.
 * @property loadFailed true if that poem could not be read, so there is nothing to edit.
 * @property shelf the shelf the poem is on.
 * @property author who wrote a collected poem, empty if not known.
 * @property tags every book of the poem's shelf, in the order the shelf shows them.
 * @property selectedTagIds the ids of the books the poem has the tag of.
 */
data class EditPoemUiState(
    val isLoaded: Boolean = false,
    val loadFailed: Boolean = false,
    val title: String = "",
    val body: String = "",
    val shelf: Shelf = Shelf.Personal,
    val author: String = "",
    val tags: List<Book> = emptyList(),
    val selectedTagIds: Set<String> = emptySet(),
)
