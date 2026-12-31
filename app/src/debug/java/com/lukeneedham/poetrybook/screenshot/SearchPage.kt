package com.lukeneedham.poetrybook.screenshot

import com.lukeneedham.poetrybook.data.Shelf
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.lukeneedham.poetrybook.data.SearchPoem
import com.lukeneedham.poetrybook.data.SearchTag
import com.lukeneedham.poetrybook.ui.search.SearchPageContent
import com.lukeneedham.poetrybook.ui.theme.AppTheme

/** Rendered by CI to docs/screenshots/<position in order.txt>-SearchPage.png: the search across every poem. */
@Preview
@Composable
private fun SearchPageScreenshot() {
    AppTheme {
        SearchPageContent(
            shelf = Shelf.Personal,
            all = listOf(
                SearchPoem(
                    "1", "a", "Evening", "The light goes slowly",
                    listOf(SearchTag("a", "Love poems", 0xFF7A3340.toInt()), SearchTag("c", "Nature", 0xFF4E5E34.toInt())),
                ),
                SearchPoem("2", "b", "First frost", "Silver on the grass", listOf(SearchTag("b", "Winter", 0xFF35506E.toInt()))),
                SearchPoem("3", "other", "Snow", "Everything quiet"),
            ),
            onBack = {},
            onOpenPoem = {},
        )
    }
}
