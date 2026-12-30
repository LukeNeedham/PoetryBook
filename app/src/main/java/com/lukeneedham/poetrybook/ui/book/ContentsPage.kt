package com.lukeneedham.poetrybook.ui.book

import androidx.compose.foundation.background
import com.lukeneedham.poetrybook.ui.theme.AppTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lukeneedham.poetrybook.R
import com.lukeneedham.poetrybook.data.Poem

/**
 * The first page of every book: a generated page listing every poem, like the contents sheet.
 * Tapping a row calls [onSelect] with that poem's index.
 */
@Composable
fun ContentsPage(
    poems: List<Poem>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    rowModifier: (Poem) -> Modifier = { Modifier },
) {
    val colors = AppTheme.current.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.paper.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp),
    ) {
        Text(
            text = stringResource(R.string.contents),
            style = TextStyle(
                fontFamily = AppTheme.current.typefaces.poem,
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                textAlign = TextAlign.Center,
                color = colors.paper.text,
            ),
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp),
        )
        HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = colors.paper.faintText.copy(alpha = 0.4f))
        LazyColumn(Modifier.weight(1f)) {
            itemsIndexed(poems, key = { _, poem -> poem.id }) { index, poem ->
                ContentsRow(
                    number = index + 1,
                    poem = poem,
                    current = false,
                    onClick = { onSelect(index) },
                    modifier = rowModifier(poem),
                    textColor = colors.paper.text,
                    currentColor = colors.paper.accent,
                    numberColor = colors.paper.faintText,
                )
            }
        }
    }
}
