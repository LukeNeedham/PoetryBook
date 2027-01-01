package com.lukeneedham.poetrybook.ui.tags

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lukeneedham.poetrybook.R
import com.lukeneedham.poetrybook.data.Book
import com.lukeneedham.poetrybook.ui.shelf.coverColor
import com.lukeneedham.poetrybook.ui.theme.AppTheme

/**
 * Chooses the tags of a poem. Every tag is a book, and a poem is in every book it has the tag of.
 * Each existing book is a chip, tapped to add the tag or take it away, and below them a field
 * writes a new tag, which makes a new book.
 *
 * @param tags every book of the poem's shelf.
 * @param selected the ids of the books the poem has the tag of.
 * @param onToggle adds or takes away the tag of the book with this id.
 * @param onCreate makes a new tag, a new book, with this name, and adds it to the poem.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TagPicker(
    tags: List<Book>,
    selected: Set<String>,
    onToggle: (bookId: String) -> Unit,
    onCreate: (name: String) -> Unit,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    addModifier: Modifier = Modifier,
    chipModifier: (Book) -> Modifier = { Modifier },
) {
    val colors = AppTheme.current.colors
    val newTag = rememberTextFieldState()
    val name = newTag.text.toString().trim()
    fun create() {
        if (name.isEmpty()) return
        onCreate(name)
        newTag.edit { replace(0, length, "") }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tags.forEach { tag ->
                TagChip(
                    tag = tag,
                    selected = tag.id in selected,
                    onClick = { onToggle(tag.id) },
                    modifier = chipModifier(tag),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val style = TextStyle(fontFamily = AppTheme.current.typefaces.poem, fontSize = 16.sp, color = colors.paper.text)
            BasicTextField(
                state = newTag,
                textStyle = style,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                onKeyboardAction = KeyboardActionHandler { create() },
                cursorBrush = SolidColor(colors.paper.accent),
                decorator = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (newTag.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.new_tag_hint),
                                style = style.copy(color = colors.paper.faintText),
                            )
                        }
                        inner()
                    }
                },
                modifier = fieldModifier.weight(1f),
            )
            TextButton(onClick = ::create, enabled = name.isNotEmpty(), modifier = addModifier) {
                Text(stringResource(R.string.add_tag), color = colors.paper.accent)
            }
        }
    }
}

/** One book as a chip: filled with its cover colour when the poem has its tag, an outline when not. */
@Composable
private fun TagChip(tag: Book, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.current.colors
    val cover = coverColor(tag)
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(shape)
            .then(if (selected) Modifier.background(cover) else Modifier.border(1.dp, cover, shape))
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = tag.name,
            style = TextStyle(
                fontFamily = AppTheme.current.typefaces.poem,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = if (selected) colors.accent.text else colors.paper.text,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun Preview() {
    AppTheme {
        TagPicker(
            tags = listOf(Book("a", "Love poems", 2), Book("b", "Winter", 1), Book("c", "Misc", 0)),
            selected = setOf("b"),
            onToggle = {},
            onCreate = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
