package com.lukeneedham.poetrybook.ui.shelf

import com.lukeneedham.poetrybook.data.Shelf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lukeneedham.poetrybook.data.AppSettings
import com.lukeneedham.poetrybook.data.Book
import com.lukeneedham.poetrybook.data.BookSort
import com.lukeneedham.poetrybook.data.PoetryRepository
import com.lukeneedham.poetrybook.data.sortedFor
import kotlinx.coroutines.launch

/** The bookshelf: which shelf is shown, its books, how they are ordered and how many fit in a row. */
class ShelfViewModel(private val poetry: PoetryRepository) : ViewModel() {
    private val settings = poetry.settings

    /** The shelf on show. The app opens on the personal one. */
    var shelf by mutableStateOf(Shelf.Personal)
        private set

    /** Every book of both shelves, from the database. */
    var books: List<Book> by mutableStateOf(emptyList())
        private set

    /** How the bookshelf is ordered. */
    var bookSort by mutableStateOf(settings.bookSort)
        private set

    /** How many books the bookshelf shows in a row; pinching the shelf changes it. */
    var shelfColumns by mutableStateOf(settings.shelfColumns)
        private set

    /** The books of [shelf] in the order the bookshelf shows them. */
    val shelfBooks: List<Book>
        get() = books.filter { it.shelf == shelf }.sortedFor(bookSort)

    init {
        viewModelScope.launch { poetry.observeBooks().collect { books = it } }
    }

    fun showShelf(value: Shelf) {
        shelf = value
    }

    fun sortBooks(sort: BookSort) {
        bookSort = sort
        settings.bookSort = sort
    }

    fun changeShelfColumns(columns: Int) {
        shelfColumns = columns.coerceIn(AppSettings.MIN_SHELF_COLUMNS, AppSettings.MAX_SHELF_COLUMNS)
        settings.shelfColumns = shelfColumns
    }

    /** Renames [book] and gives it the cover [color] (ARGB), and calls [onDone] with whether that worked. */
    fun editBook(book: Book, name: String, color: Int, onDone: (Boolean) -> Unit) {
        viewModelScope.launch { onDone(poetry.editBook(book.id, name, color)) }
    }
}
