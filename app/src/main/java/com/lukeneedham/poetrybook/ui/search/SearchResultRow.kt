package com.lukeneedham.poetrybook.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lukeneedham.poetrybook.R
import com.lukeneedham.poetrybook.data.Book
import com.lukeneedham.poetrybook.data.SearchPoem
import com.lukeneedham.poetrybook.data.SearchTag
import com.lukeneedham.poetrybook.ui.poem.AuthorLine
import com.lukeneedham.poetrybook.ui.shelf.coverColor
import com.lukeneedham.poetrybook.ui.tags.TagPill
import com.lukeneedham.poetrybook.ui.theme.AppTheme

/** One poem found by the search: its title, its author if it has one, and under them a pill for each of its tags. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SearchResultRow(poem: SearchPoem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.current.colors
    val untitled = poem.title.isBlank()
    Column(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(
            text = poem.title.ifBlank { stringResource(R.string.untitled) },
            style = TextStyle(
                fontFamily = AppTheme.current.typefaces.poem,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.15.sp,
                fontStyle = if (untitled) FontStyle.Italic else FontStyle.Normal,
            ),
            color = if (untitled) colors.paper.faintText else colors.paper.text,
        )
        if (poem.author.isNotBlank()) AuthorLine(poem.author)
        if (poem.tags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 6.dp),
            ) {
                poem.tags.forEach { tag ->
                    // A tag is a book, so it wears that book's cover colour.
                    TagPill(name = tag.name, color = coverColor(Book(tag.bookId, tag.name, poemCount = 0, color = tag.color)))
                }
            }
        }
    }
}

@Preview
@Composable
private fun Preview() {
    PreviewRow(SearchPoem("1", "a", "Evening", "", listOf(SearchTag("a", "Love poems"))))
}

@Preview
@Composable
private fun PreviewNoTags() {
    PreviewRow(SearchPoem("2", "other", "First frost", ""))
}

@Preview
@Composable
private fun PreviewUntitledManyTags() {
    val tags = listOf("Love poems", "Winter", "Nature", "Misc", "Blog", "Loose").map { SearchTag(it, it) }
    PreviewRow(SearchPoem("3", "Blog", "", "", tags))
}

@Preview
@Composable
private fun PreviewCollected() {
    PreviewRow(SearchPoem("4", "a", "Hope", "", listOf(SearchTag("a", "Birds")), "Emily Dickinson"))
}

@Composable
private fun PreviewRow(poem: SearchPoem) {
    AppTheme {
        SearchResultRow(poem = poem, onClick = {}, modifier = Modifier.background(AppTheme.current.colors.paper.background))
    }
}
