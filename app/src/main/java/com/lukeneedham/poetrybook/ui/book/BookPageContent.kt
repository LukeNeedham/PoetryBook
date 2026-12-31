package com.lukeneedham.poetrybook.ui.book

import com.lukeneedham.common.uitag.testTag
import com.lukeneedham.poetrybook.data.Shelf
import android.content.Context
import androidx.compose.ui.unit.sp
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.unit.dp
import com.lukeneedham.poetrybook.ui.shelf.BookCoverFace
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.background
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.lukeneedham.poetrybook.R
import com.lukeneedham.poetrybook.data.Book
import com.lukeneedham.poetrybook.data.HistoryList
import com.lukeneedham.poetrybook.data.Poem
import com.lukeneedham.poetrybook.pageturn.PageTurnBook
import com.lukeneedham.poetrybook.pageturn.rememberPageTurnState
import com.lukeneedham.poetrybook.ui.tags.TagPicker
import com.lukeneedham.poetrybook.ui.theme.AppTheme

/**
 * [poems] are the open book's poems. [poemToShow] is a poem to turn to once, which [onPoemShown]
 * clears. [onPageShown] says which poem's page is on show, null for the contents page. [onDeletePoem] returns the index of the page to show instead, and so does [onCloseTags],
 * if the poem left the book, else it returns null. [tags] are all the books, and [selectedTagIds]
 * the ones the poem [taggedPoemId], whose tags are being chosen, has the tag of. A book of the
 * collected [shelf] has no history.
 */
@Composable
internal fun BookPageContent(
    poems: List<Poem>,
    currentBookId: String?,
    shelf: Shelf,
    tags: List<Book>,
    taggedPoemId: String?,
    selectedTagIds: Set<String>,
    poemToShow: String?,
    onPoemShown: () -> Unit,
    onPageShown: (poemId: String?) -> Unit,
    loadedHistory: (String) -> HistoryList?,
    loadedNotes: (String) -> String?,
    trackHistory: suspend (String) -> Unit,
    loadNotes: suspend (String) -> Unit,
    onLoadMoreHistory: (poemId: String, count: Int) -> Unit,
    onSaveNotes: (poemId: String, notes: String) -> Unit,
    onCommit: (String) -> Unit,
    onTitleChange: (poemId: String, title: String) -> Unit,
    onBodyChange: (poemId: String, body: String) -> Unit,
    onAuthorChange: (poemId: String, author: String) -> Unit,
    onMovePoem: (from: Int, to: Int) -> Unit,
    onOpenTags: (poemId: String) -> Unit,
    onToggleTag: (bookId: String) -> Unit,
    onCreateTag: (name: String) -> Unit,
    onCloseTags: () -> Int?,
    onDeletePoem: (poemId: String) -> Int,
    onOpenShelf: () -> Unit,
    onOpenVersion: (poemId: String, createdAt: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Starts on the poem to show, so the contents page is not on screen first.
    val pageState = rememberPageTurnState(initialPage = poems.indexOfFirst { it.id == poemToShow } + 1)
    var editing by rememberSaveable { mutableStateOf(false) }
    var contentsOpen by rememberSaveable { mutableStateOf(false) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    var historyOpen by rememberSaveable { mutableStateOf(false) }
    var notepadOpen by rememberSaveable { mutableStateOf(false) }
    var bodyFocusSignal by rememberSaveable { mutableIntStateOf(0) }
    val hasHistory = shelf == Shelf.Personal
    var shownBook by rememberSaveable { mutableStateOf(currentBookId) }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current

    // Page 0 is the generated contents page; the poems follow it.
    fun poemAt(page: Int) = poems.getOrNull(page - 1)

    // Finishing an edit saves the poem as a new version, if anything changed.
    fun stopEditing() {
        if (editing) poemAt(pageState.currentPage)?.let { onCommit(it.id) }
        focusManager.clearFocus()
        editing = false
    }

    // A different book starts from its first page.
    LaunchedEffect(currentBookId) {
        val book = currentBookId
        if (book != null && book != shownBook) {
            shownBook = book
            editing = false
            historyOpen = false
            notepadOpen = false
            pageState.snapTo(0)
        }
    }

    // A search result opens its book on the poem it found.
    LaunchedEffect(poemToShow, poems.size) {
        if (poemToShow == null) return@LaunchedEffect
        val index = poems.indexOfFirst { it.id == poemToShow }
        if (index >= 0) pageState.snapTo(index + 1)
        onPoemShown()
    }

    // Page 0, the contents page, has no poem.
    val shownPoemId = poemAt(pageState.currentPage)?.id
    LaunchedEffect(shownPoemId) { onPageShown(shownPoemId) }

    BackHandler(enabled = editing) { stopEditing() }

    Box(modifier = modifier.fillMaxSize().background(AppTheme.current.colors.paper.background)) {
        // The status bar and sides are dealt with here, once, so the toolbar sits below the status
        // bar and the pages (which only add what's left, e.g. the keyboard) sit below the toolbar.
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        ) {
            val currentPoem = poemAt(pageState.currentPage)
            BookToolbar(
                editing = editing,
                canEdit = currentPoem != null,
                hasPoem = currentPoem != null,
                canShare = currentPoem != null && !currentPoem.isBlank,
                onShare = { currentPoem?.let { sharePoem(context, it) } },
                showHistory = hasHistory,
                historyModifier = Modifier.testTag(BookPageTags.history),
                editModifier = Modifier.testTag(BookPageTags.edit),
                onOpenHistory = {
                    if (!pageState.isTurning) {
                        stopEditing()
                        historyOpen = true
                    }
                },
                onOpenNotepad = {
                    // Editing carries on underneath the notepad.
                    if (!pageState.isTurning) {
                        notepadOpen = true
                    }
                },
                onOpenShelf = {
                    stopEditing()
                    onOpenShelf()
                },
                onOpenContents = {
                    stopEditing()
                    contentsOpen = true
                },
                onToggleEditing = {
                    if (editing) stopEditing() else if (!pageState.isTurning && currentPoem != null) editing = true
                },
            )

            // The pages turn only in the space below the toolbar.
            PageTurnBook(
                state = pageState,
                pageCount = poems.size + 1,
                gesturesEnabled = !editing && !contentsOpen,
                modifier = Modifier.weight(1f),
            ) { index ->
                if (index == 0) {
                    ContentsPage(
                        poems = poems,
                        onSelect = { poemIndex ->
                            if (!pageState.isTurning) pageState.animateTo(poemIndex + 1)
                        },
                        rowModifier = { Modifier.testTag(BookPageTags.contentsRow(it.title)) },
                    )
                    return@PageTurnBook
                }
                val poem = poems.getOrNull(index - 1) ?: return@PageTurnBook
                PoemPage(
                    poem = poem,
                    pageNumber = index,
                    editing = editing && index == pageState.currentPage,
                    focusSignal = bodyFocusSignal,
                    onDelete = { if (!pageState.isTurning) confirmingDelete = true },
                    onEditTags = {
                        if (!pageState.isTurning) {
                            // The tags are of the poem as saved, so finish the edit first.
                            onCommit(poem.id)
                            onOpenTags(poem.id)
                        }
                    },
                    onTitleChange = { onTitleChange(poem.id, it) },
                    onBodyChange = { onBodyChange(poem.id, it) },
                    onAuthorChange = { onAuthorChange(poem.id, it) },
                    authorModifier = Modifier.testTag(BookPageTags.author),
                )
            }
        }

        ContentsSheet(
            visible = contentsOpen,
            poems = poems,
            currentIndex = pageState.currentPage - 1,
            onSelect = { index ->
                contentsOpen = false
                pageState.animateTo(index + 1)
            },
            onSelectContentsPage = {
                contentsOpen = false
                pageState.animateTo(0)
            },
            onMove = { from, to ->
                // The page on show follows its poem to wherever that goes.
                val shownId = poemAt(pageState.currentPage)?.id
                onMovePoem(from, to)
                val shownIndex = poems.indexOfFirst { it.id == shownId } + 1
                if (shownIndex > 0 && shownIndex != pageState.currentPage) pageState.snapTo(shownIndex)
            },
            onDismiss = { contentsOpen = false },
        )
    }

    // Work out the history of the poem on show as soon as it is shown, so the sheet opens ready.
    val historyPoem = poemAt(pageState.currentPage)
    val historyPoemId = historyPoem?.id
    LaunchedEffect(historyPoemId) { if (hasHistory) historyPoemId?.let { trackHistory(it) } }

    if (historyOpen && historyPoem != null) {
        HistorySheet(
            history = loadedHistory(historyPoem.id),
            onLoadMore = { count -> onLoadMoreHistory(historyPoem.id, count) },
            onSelect = { version ->
                historyOpen = false
                onOpenVersion(historyPoem.id, version.createdAt)
            },
            onDismiss = { historyOpen = false },
        )
    }

    // Read the notes of the poem on show as soon as it is shown, so the notepad opens ready.
    val notepadPoem = poemAt(pageState.currentPage)
    val notepadPoemId = notepadPoem?.id
    LaunchedEffect(notepadPoemId) { notepadPoemId?.let { loadNotes(it) } }
    val notepadNotes = notepadPoemId?.let { loadedNotes(it) }
    if (notepadOpen && notepadPoemId != null && notepadNotes != null) {
        NotepadSheet(
            onSaveNotes = onSaveNotes,
            poemId = notepadPoemId,
            notes = notepadNotes,
            onDismiss = {
                notepadOpen = false
                // Back to typing in the poem, if that's what was going on.
                if (editing) bodyFocusSignal++
            },
        )
    }

    if (taggedPoemId != null) {
        AlertDialog(
            onDismissRequest = { onCloseTags()?.let { pageState.snapTo(it + 1) } },
            title = { Text(stringResource(R.string.edit_tags_title)) },
            text = {
                TagPicker(
                    tags = tags,
                    selected = selectedTagIds,
                    onToggle = onToggleTag,
                    onCreate = onCreateTag,
                )
            },
            confirmButton = {
                TextButton(onClick = { onCloseTags()?.let { pageState.snapTo(it + 1) } }) {
                    Text(stringResource(R.string.done))
                }
            },
        )
    }

    val poemToDelete = poemAt(pageState.currentPage)
    if (confirmingDelete && poemToDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.delete_poem_title)) },
            text = { Text(stringResource(R.string.delete_poem_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDelete = false
                        stopEditing()
                        pageState.snapTo(onDeletePoem(poemToDelete.id) + 1)
                    },
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

/** Opens the share sheet with the poem's title and full text. */
private fun sharePoem(context: Context, poem: Poem) {
    val author = poem.author.trim().let { if (it.isEmpty()) "" else context.getString(R.string.author_line, it) }
    val text = listOf(poem.title.trim(), poem.body.trim(), author).filter { it.isNotEmpty() }.joinToString("\n\n")
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        if (poem.title.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, poem.title.trim())
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.share_poem)))
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun Preview() {
    AppTheme {
        BookPageContent(
            poems = listOf(
                Poem("1", "Evening", "The light goes slowly\nover the roofs"),
                Poem("2", "Frost", "Silver on the grass"),
            ),
            currentBookId = "a",
            shelf = Shelf.Personal,
            tags = listOf(Book("a", "Love poems", 2), Book("b", "Winter", 1)),
            taggedPoemId = null,
            selectedTagIds = emptySet(),
            poemToShow = null,
            onPoemShown = {},
            onPageShown = {},
            loadedHistory = { null },
            loadedNotes = { null },
            trackHistory = {},
            loadNotes = {},
            onLoadMoreHistory = { _, _ -> },
            onSaveNotes = { _, _ -> },
            onCommit = {},
            onTitleChange = { _, _ -> },
            onBodyChange = { _, _ -> },
            onAuthorChange = { _, _ -> },
            onMovePoem = { _, _ -> },
            onOpenTags = {},
            onToggleTag = {},
            onCreateTag = {},
            onCloseTags = { null },
            onDeletePoem = { 0 },
            onOpenShelf = {},
            onOpenVersion = { _, _ -> },
        )
    }
}
