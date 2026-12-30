package com.lukeneedham.poetrybook.ui.editpoem

import com.lukeneedham.common.uitag.testTag
import com.lukeneedham.poetrybook.ui.poem.AuthorField
import com.lukeneedham.poetrybook.data.Shelf
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lukeneedham.poetrybook.R
import com.lukeneedham.poetrybook.data.Book
import com.lukeneedham.poetrybook.ui.tags.TagPicker
import com.lukeneedham.poetrybook.ui.theme.AppTheme

/**
 * The page to write a poem: a title and the text on paper (and the author, of a collected poem), and below them the tags that put the
 * poem in books. [onSave] saves the poem and leaves the page, as does going back.
 */
@Composable
internal fun EditPoemPageContent(
    uiState: EditPoemUiState,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onAuthorChange: (String) -> Unit,
    onToggleTag: (bookId: String) -> Unit,
    onCreateTag: (name: String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.current.colors
    // The text fields hold their own state, which starts from the poem as it was read.
    val titleState = rememberTextFieldState(uiState.title)
    val bodyState = rememberTextFieldState(uiState.body)
    val authorState = rememberTextFieldState(uiState.author)
    LaunchedEffect(authorState) { snapshotFlow { authorState.text.toString() }.collect(onAuthorChange) }
    LaunchedEffect(titleState) { snapshotFlow { titleState.text.toString() }.collect(onTitleChange) }
    LaunchedEffect(bodyState) { snapshotFlow { bodyState.text.toString() }.collect(onBodyChange) }

    val titleStyle = TextStyle(
        fontFamily = AppTheme.current.typefaces.poem,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        textAlign = TextAlign.Center,
        color = colors.paper.text,
    )
    val bodyStyle = TextStyle(
        fontFamily = AppTheme.current.typefaces.poem,
        fontSize = 19.sp,
        lineHeight = 30.sp,
        color = colors.paper.text,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.paper.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onSave) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_left),
                    contentDescription = stringResource(R.string.back),
                    tint = colors.paper.accent,
                )
            }
            Box(Modifier.weight(1f))
            IconButton(onClick = onSave, modifier = Modifier.testTag(EditPoemPageTags.save)) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = stringResource(R.string.save),
                    tint = colors.paper.accent,
                )
            }
        }
        HorizontalDivider(color = colors.paper.faintText.copy(alpha = 0.25f))

        BasicTextField(
            state = titleState,
            textStyle = titleStyle,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            cursorBrush = SolidColor(colors.paper.accent),
            decorator = { inner ->
                Box(contentAlignment = Alignment.Center) {
                    if (titleState.text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.title_placeholder),
                            style = titleStyle.copy(color = colors.paper.faintText, fontWeight = FontWeight.Normal),
                        )
                    }
                    inner()
                }
            },
            modifier = Modifier
                .testTag(EditPoemPageTags.titleField)
                .fillMaxWidth()
                .padding(top = 16.dp, start = 32.dp, end = 32.dp),
        )

        if (uiState.shelf == Shelf.Collected) {
            AuthorField(
                state = authorState,
                modifier = Modifier
                    .testTag(EditPoemPageTags.authorField)
                    .padding(top = 8.dp, start = 32.dp, end = 32.dp),
            )
        }

        BasicTextField(
            state = bodyState,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            textStyle = bodyStyle,
            scrollState = rememberScrollState(),
            cursorBrush = SolidColor(colors.paper.accent),
            decorator = { inner ->
                Box {
                    if (bodyState.text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.body_placeholder),
                            style = bodyStyle.copy(color = colors.paper.faintText),
                        )
                    }
                    inner()
                }
            },
            modifier = Modifier
                .testTag(EditPoemPageTags.bodyField)
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 16.dp),
        )

        HorizontalDivider(color = colors.paper.faintText.copy(alpha = 0.25f))
        Text(
            text = stringResource(R.string.tags),
            style = TextStyle(
                fontFamily = AppTheme.current.typefaces.title,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = colors.paper.faintText,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 8.dp),
        )
        TagPicker(
            tags = uiState.tags,
            selected = uiState.selectedTagIds,
            onToggle = onToggleTag,
            onCreate = onCreateTag,
            fieldModifier = Modifier.testTag(EditPoemPageTags.newTagField),
            addModifier = Modifier.testTag(EditPoemPageTags.addTag),
            chipModifier = { Modifier.testTag(EditPoemPageTags.tagChip(it.name)) },
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun Preview() {
    AppTheme {
        EditPoemPageContent(
            uiState = EditPoemUiState(
                isLoaded = true,
                title = "Evening",
                body = "The light goes slowly\nover the roofs",
                tags = listOf(Book("a", "Love poems", 2), Book("b", "Winter", 1), Book("c", "Misc", 0)),
                selectedTagIds = setOf("a"),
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

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun PreviewCollected() {
    AppTheme {
        EditPoemPageContent(
            uiState = EditPoemUiState(isLoaded = true, shelf = Shelf.Collected, title = "Hope", author = "Emily Dickinson"),
            onTitleChange = {},
            onBodyChange = {},
            onAuthorChange = {},
            onToggleTag = {},
            onCreateTag = {},
            onSave = {},
        )
    }
}
