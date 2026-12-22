package com.lukeneedham.poetrybook.ui.editpoem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lukeneedham.poetrybook.data.Book
import com.lukeneedham.poetrybook.data.NewTag
import com.lukeneedham.poetrybook.data.Poem
import com.lukeneedham.poetrybook.data.PoetryRepository
import com.lukeneedham.poetrybook.data.db.OtherBookId
import com.lukeneedham.poetrybook.data.db.OtherBookName
import com.lukeneedham.poetrybook.data.sortedFor
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Writing one poem outside any book, and choosing its tags. [poemId] is the poem to edit, or null
 * to write a new one. The poem is saved, as a new version if its text changed, when [save] is
 * called, which the page does when it is left.
 */
class EditPoemViewModel(
    private val poemId: String?,
    private val poetry: PoetryRepository,
) : ViewModel() {
    private val id = poemId ?: UUID.randomUUID().toString()

    private var books: List<Book> by mutableStateOf(emptyList())
    private var title by mutableStateOf("")
    private var body by mutableStateOf("")
    private var selectedTagIds by mutableStateOf(emptySet<String>())

    /** Tags written here that don't exist yet: they are made when the poem is saved, so no book is made without a poem. */
    private var newTags by mutableStateOf(emptyList<Book>())
    private var isLoaded by mutableStateOf(poemId == null)
    private var loadFailed by mutableStateOf(false)

    val uiState: EditPoemUiState
        get() = EditPoemUiState(
            isLoaded = isLoaded,
            loadFailed = loadFailed,
            title = title,
            body = body,
            // Other isn't chosen: a poem with no other tag is in it.
            tags = (books.filter { !it.isOther } + newTags).sortedFor(poetry.settings.bookSort),
            selectedTagIds = selectedTagIds,
        )

    init {
        viewModelScope.launch { poetry.observeBooks().collect { books = it } }
        if (poemId != null) viewModelScope.launch { load(poemId) }
    }

    private suspend fun load(poemId: String) {
        val poem = poetry.poem(poemId)
        if (poem == null) {
            loadFailed = true
            return
        }
        title = poem.title
        body = poem.body
        selectedTagIds = poetry.bookIdsOf(poemId) - OtherBookId
        isLoaded = true
    }

    fun updateTitle(value: String) {
        title = value
    }

    fun updateBody(value: String) {
        body = value
    }

    /** Adds the tag of the book if the poem doesn't have it, takes it away if it does. */
    fun toggleTag(bookId: String) {
        selectedTagIds = if (bookId in selectedTagIds) selectedTagIds - bookId else selectedTagIds + bookId
    }

    /** Makes a new book called [name] and gives the poem its tag; an existing book of that name is just tagged. */
    fun createTag(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.equals(OtherBookName, ignoreCase = true)) return
        val existing = (books + newTags).firstOrNull { !it.isOther && it.name.equals(trimmed, ignoreCase = true) }
        if (existing != null) {
            selectedTagIds = selectedTagIds + existing.id
            return
        }
        val tag = Book(id = UUID.randomUUID().toString(), name = trimmed, poemCount = 0)
        newTags = newTags + tag
        selectedTagIds = selectedTagIds + tag.id
    }

    /** Saves the poem with its tags. A new poem that nothing has been written in is not saved. */
    fun save() {
        if (!isLoaded) return
        val poem = Poem(id, title, body)
        if (poemId == null && poem.isBlank) return
        poetry.savePoem(poem, selectedTagIds, newTags.filter { it.id in selectedTagIds }.map { NewTag(it.id, it.name) })
    }
}
