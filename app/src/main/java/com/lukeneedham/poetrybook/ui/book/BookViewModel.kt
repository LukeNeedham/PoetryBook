package com.lukeneedham.poetrybook.ui.book

import com.lukeneedham.poetrybook.data.Shelf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lukeneedham.poetrybook.data.Book
import com.lukeneedham.poetrybook.data.NewTag
import com.lukeneedham.poetrybook.data.HistoryList
import com.lukeneedham.poetrybook.data.HistoryRepository
import com.lukeneedham.poetrybook.data.Poem
import com.lukeneedham.poetrybook.data.PoetryRepository
import com.lukeneedham.poetrybook.data.ReadingPlaces
import com.lukeneedham.poetrybook.data.db.OtherBookName
import com.lukeneedham.poetrybook.data.sortedFor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * One book being read: the poems that have its tag. The poems live in the database; this keeps
 * them in memory so typing is instant, and writes a poem as a new version when an edit is
 * finished (see [commit]). The book is the one in the page's route, so this view model is its own
 * and is not shared with any other page.
 */
class BookViewModel(
    private val bookId: String,
    poemToShow: String?,
    private val poetry: PoetryRepository,
    private val history: HistoryRepository,
    private val places: ReadingPlaces,
) : ViewModel() {

    /** True once the book's poems have been read. */
    var isLoaded by mutableStateOf(false)
        private set

    /** The shelf of the book, once it has been read. */
    var shelf by mutableStateOf(Shelf.Personal)
        private set

    /** True if the book could not be read, e.g. it was deleted: there is nothing to show. */
    var loadFailed by mutableStateOf(false)
        private set

    /** The book's poems in page order, as they are being edited. */
    val poems = mutableStateListOf<Poem>()

    /** What each poem looked like when it was last written to the database. */
    private val stored = mutableStateMapOf<String, Poem>()

    /** Every book of both shelves, from the database. */
    private var books: List<Book> by mutableStateOf(emptyList())

    /** The tags a poem of this book can have, in the order the bookshelf shows them. */
    val tags: List<Book>
        get() = shelfBooks().sortedFor(poetry.settings.bookSort)

    private fun shelfBooks(): List<Book> = books.filter { it.shelf == shelf && !it.isOther }

    /** The poem whose tags are being chosen, or null. */
    var taggedPoemId: String? by mutableStateOf(null)
        private set

    /** The ids of the books the poem whose tags are being chosen has the tag of. */
    var selectedTagIds: Set<String> by mutableStateOf(emptySet())
        private set

    /** The poem to open the book on, once: the one a search result wants, else the one the book was left on. */
    var poemToShow: String? by mutableStateOf(poemToShow ?: places.poemId(bookId))
        private set

    init {
        viewModelScope.launch { poetry.observeBooks().collect { books = it } }
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val book = poetry.observeBooks().first().firstOrNull { it.id == bookId }
        if (book != null) shelf = book.shelf
        val loaded = if (book != null) poetry.poems(bookId) else null
        if (loaded == null) {
            loadFailed = true
            return
        }
        loaded.forEach { stored[it.id] = it }
        poems.addAll(loaded)
        isLoaded = true
    }

    /** The poem to show has been shown. */
    fun poemShown() {
        poemToShow = null
    }

    /** The page of the poem [poemId] is on show, or the contents page if null. */
    fun pageShown(poemId: String?) = places.remember(bookId, poemId)

    // --- Editing poems ---

    fun updateTitle(id: String, title: String) = update(id) { it.copy(title = title) }

    fun updateBody(id: String, body: String) = update(id) { it.copy(body = body) }

    fun updateAuthor(id: String, author: String) = update(id) { it.copy(author = author) }

    private fun update(id: String, change: (Poem) -> Poem) {
        val index = poems.indexOfFirst { it.id == id }
        if (index < 0) return
        val updated = change(poems[index])
        if (updated == poems[index]) return
        poems[index] = updated
    }

    /** Finishes the edit of the poem [id]: if it now differs from what is stored, saves it. */
    fun commit(id: String) {
        val poem = poems.firstOrNull { it.id == id } ?: return
        save(poem)
    }

    /** Commits every poem with unsaved changes, e.g. when the app goes to the background. */
    fun commitAll() {
        poems.toList().forEach { save(it) }
    }

    private fun save(poem: Poem) {
        if (stored[poem.id] == poem) return
        stored[poem.id] = poem
        poetry.savePoem(bookId, poem)
    }

    /** Moves the poem to the bin, out of every book it is in, and returns the index of the page to show instead. */
    fun deletePoem(id: String): Int {
        val index = poems.indexOfFirst { it.id == id }
        if (index < 0) return 0
        poems.removeAt(index)
        stored.remove(id)
        poetry.binPoem(id)
        return index.coerceAtMost(poems.lastIndex)
    }

    /** Moves the poem at page [from] to page [to]. */
    fun movePoem(from: Int, to: Int) {
        val movable = poems.indices
        if (from == to || from !in movable || to !in movable) return
        poems.add(to, poems.removeAt(from))
        poetry.reorder(bookId, poems.map { it.id })
    }

    // --- Tags ---

    /** Starts choosing the tags of the poem [id]. Finish its edit with [commit] first. */
    fun openTags(id: String) {
        taggedPoemId = id
        selectedTagIds = emptySet()
        viewModelScope.launch {
            val tagged = poetry.bookIdsOf(id).filterNot(Shelf::isOtherBookId).toSet()
            if (taggedPoemId == id) selectedTagIds = tagged
        }
    }

    /** Adds the tag of the book to the poem being tagged if it hasn't it, takes it away if it has. */
    fun toggleTag(tagId: String) {
        val id = taggedPoemId ?: return
        setTags(id, if (tagId in selectedTagIds) selectedTagIds - tagId else selectedTagIds + tagId)
    }

    /** Makes a new book called [name] and gives the poem being tagged its tag; an existing book of that name is just tagged. */
    fun createTag(name: String) {
        val id = taggedPoemId ?: return
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.equals(OtherBookName, ignoreCase = true)) return
        val existing = shelfBooks().firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
        if (existing != null) {
            setTags(id, selectedTagIds + existing.id)
            return
        }
        // The book is made together with the poem getting it, so no book is ever made without a poem.
        val tag = NewTag(UUID.randomUUID().toString(), trimmed)
        setTags(id, selectedTagIds + tag.id, listOf(tag))
    }

    private fun setTags(poemId: String, tagIds: Set<String>, newTags: List<NewTag> = emptyList()) {
        selectedTagIds = tagIds
        poetry.setBooks(poemId, tagIds, newTags)
    }

    /**
     * Finishes choosing tags. If the poem no longer has the tag of this book it leaves the book, and
     * this returns the index of the page to show instead; otherwise null.
     */
    fun closeTags(): Int? {
        val id = taggedPoemId ?: return null
        taggedPoemId = null
        // The poem stays in Other exactly while it has no other tag.
        val stays = if (Shelf.isOtherBookId(bookId)) selectedTagIds.isEmpty() else bookId in selectedTagIds
        if (stays) return null
        val index = poems.indexOfFirst { it.id == id }
        if (index < 0) return null
        poems.removeAt(index)
        stored.remove(id)
        return index.coerceAtMost(poems.lastIndex)
    }

    // --- Notepad and history: kept in memory by the repository, which the history page shares ---

    /** The poem's notes if [loadNotes] has read them, else null. */
    fun loadedNotes(poemId: String): String? = history.loadedNotes(poemId)

    /** Reads the poem's notes into memory, unless that has been done already. */
    suspend fun loadNotes(poemId: String) = history.loadNotes(poemId)

    /** Saves the poem's notepad. This is not an edit of the poem, so it makes no new version. */
    fun saveNotes(poemId: String, notes: String) = history.saveNotes(poemId, notes)

    /** The poem's history if [trackHistory] has read it, else null. */
    fun loadedHistory(poemId: String): HistoryList? = history.loadedHistory(poemId)

    /** Keeps the poem's history up to date in memory until cancelled. */
    suspend fun trackHistory(poemId: String) = history.trackHistory(poemId)

    /** Works out the changes of the newest [count] versions of the poem, if that hasn't been done. */
    fun loadMoreHistory(poemId: String, count: Int) = history.loadMoreHistory(poemId, count)

    /** The finished edits are saved when the book is left, however it is left. */
    override fun onCleared() {
        commitAll()
    }
}
