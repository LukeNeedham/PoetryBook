package com.lukeneedham.poetrybook.ui.poem

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import com.lukeneedham.poetrybook.R
import com.lukeneedham.poetrybook.ui.theme.AppTheme

/** Who wrote a collected poem, as it is read. Only shown when that is known. */
@Composable
internal fun AuthorLine(author: String, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.author_line, author),
        style = TextStyle(
            fontFamily = AppTheme.current.typefaces.poem,
            fontStyle = FontStyle.Italic,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            textAlign = TextAlign.Center,
        ),
        color = AppTheme.current.colors.paper.faintText,
        modifier = modifier,
    )
}

@Preview(showBackground = true)
@Composable
private fun Preview() {
    AppTheme { AuthorLine("Emily Dickinson") }
}

@Preview(showBackground = true, widthDp = 240)
@Composable
private fun PreviewLong() {
    AppTheme { AuthorLine("Elizabeth Barrett Browning, from a letter to a friend") }
}
