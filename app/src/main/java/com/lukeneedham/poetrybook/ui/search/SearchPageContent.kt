package com.lukeneedham.poetrybook.ui.search

import com.lukeneedham.common.uitag.testTag
import com.lukeneedham.poetrybook.ui.poem.AuthorLine
import com.lukeneedham.poetrybook.data.Shelf
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lukeneedham.poetrybook.R
import com.lukeneedham.poetrybook.data.Book
import com.lukeneedham.poetrybook.data.SearchPoem
import com.lukeneedham.poetrybook.data.searchPoems
import com.lukeneedham.poetrybook.ui.shelf.BookCoverFace
import com.lukeneedham.poetrybook.ui.theme.AppTheme

/** How wide the book beside each result is; its height follows the shelf's proportions. */
private val SearchBookWidth = 54.dp

/** [all] is every poem to search, or null while they are still being read. */
@Composable
internal fun SearchPageContent(
    shelf: Shelf,
    all: List<SearchPoem>?,
    onBack: () -> Unit,
    onOpenPoem: (SearchPoem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.current.colors

    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    val results = remember(all, query) { all?.let { searchPoems(it, query) } }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val searchStyle = TextStyle(fontFamily = AppTheme.current.typefaces.poem, fontSize = 18.sp, color = colors.paper.text)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.paper.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_left),
                    contentDescription = stringResource(R.string.back),
                    tint = colors.paper.accent,
                )
            }
            BasicTextField(
                state = queryState,
                textStyle = searchStyle,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                cursorBrush = SolidColor(colors.paper.accent),
                decorator = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (queryState.text.isEmpty()) {
                            Text(
                                text = stringResource(
                                    if (shelf == Shelf.Collected) R.string.search_hint_collected else R.string.search_hint,
                                ),
                                style = searchStyle.copy(color = colors.paper.faintText),
                            )
                        }
                        inner()
                    }
                },
                modifier = Modifier.testTag(SearchPageTags.field).weight(1f).focusRequester(focusRequester),
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { queryState.edit { replace(0, length, "") } }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = null,
                        tint = colors.paper.accent,
                    )
                }
            }
        }
        HorizontalDivider(color = colors.paper.faintText.copy(alpha = 0.25f))

        if (results != null && results.isEmpty()) {
            Text(
                text = stringResource(R.string.search_no_results),
                style = TextStyle(fontFamily = AppTheme.current.typefaces.body, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp).copy(fontStyle = FontStyle.Italic),
                color = colors.paper.faintText,
                modifier = Modifier.padding(24.dp),
            )
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(results.orEmpty(), key = { it.id }) { poem ->
                Row(
                    Modifier
                        .testTag(SearchPageTags.result(poem.title))
                        .fillMaxWidth()
                        .clickable { onOpenPoem(poem) }
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = poem.title.ifBlank { stringResource(R.string.untitled) },
                            style = TextStyle(fontFamily = AppTheme.current.typefaces.poem, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.15.sp).copy(fontStyle = if (poem.title.isBlank()) FontStyle.Italic else FontStyle.Normal,
                            ),
                            color = if (poem.title.isBlank()) colors.paper.faintText else colors.paper.text,
                        )
                        if (poem.author.isNotBlank()) AuthorLine(poem.author)
                    }
                    // The same cover the bookshelf draws, just narrow: its name and spine scale down with it.
                    // A poem in no book has no cover.
                    if (poem.bookId != null) {
                        BookCoverFace(
                            book = Book(id = poem.bookId, name = poem.bookName, poemCount = 0, color = poem.bookColor),
                            modifier = Modifier.width(SearchBookWidth),
                            showCount = false,
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun Preview() {
    AppTheme {
        SearchPageContent(
            shelf = Shelf.Personal,
            all = listOf(
                SearchPoem("1", "a", "Love poems", "Evening", "The light goes slowly"),
                SearchPoem("2", "b", "Winter", "First frost", "Silver on the grass"),
            ),
            onBack = {},
            onOpenPoem = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun PreviewCollected() {
    AppTheme {
        SearchPageContent(
            shelf = Shelf.Collected,
            all = listOf(SearchPoem("1", "a", "Hope", "Hope", "The thing with feathers", author = "Emily Dickinson")),
            onBack = {},
            onOpenPoem = {},
        )
    }
}
