package com.lukeneedham.poetrybook.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.lukeneedham.poetrybook.data.Book
import com.lukeneedham.poetrybook.ui.editpoem.EditPoemPageContent
import com.lukeneedham.poetrybook.ui.editpoem.EditPoemUiState
import com.lukeneedham.poetrybook.ui.theme.AppTheme

/** Rendered by CI to docs/screenshots/<position in order.txt>-EditPoemPage.png: a poem being written, tagged with two books. */
@Preview
@Composable
private fun EditPoemPageScreenshot() {
    AppTheme {
        EditPoemPageContent(
            uiState = EditPoemUiState(
                isLoaded = true,
                title = "Evening",
                body = "The light goes slowly\nover the roofs,\nand the street lets go of the day.",
                tags = listOf(
                    Book("a", "Love poems", 12, 0xFF8E3B46.toInt()),
                    Book("b", "Winter", 7, 0xFF2F4858.toInt()),
                    Book("c", "Letters", 3, 0xFF5B7B4A.toInt()),
                    Book("d", "Misc", 1),
                ),
                selectedTagIds = setOf("a", "b"),
            ),
            onTitleChange = {},
            onBodyChange = {},
            onAuthorChange = {},
            onToggleTag = {},
            onCreateTag = {},
            onSave = {},
        )
    }
}
