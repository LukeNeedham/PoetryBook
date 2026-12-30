package com.lukeneedham.poetrybook.ui.poem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import com.lukeneedham.poetrybook.R
import com.lukeneedham.poetrybook.ui.theme.AppTheme

/** Where the author of a collected poem is typed, under its title. It can be left empty. */
@Composable
internal fun AuthorField(state: TextFieldState, modifier: Modifier = Modifier) {
    val colors = AppTheme.current.colors.paper
    val style = TextStyle(
        fontFamily = AppTheme.current.typefaces.poem,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        textAlign = TextAlign.Center,
        color = colors.text,
    )
    BasicTextField(
        state = state,
        textStyle = style,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        cursorBrush = SolidColor(colors.accent),
        decorator = { inner ->
            Box(contentAlignment = Alignment.Center) {
                if (state.text.isEmpty()) {
                    Text(text = stringResource(R.string.author_placeholder), style = style.copy(color = colors.faintText))
                }
                inner()
            }
        },
        modifier = modifier.fillMaxWidth(),
    )
}

@Preview(showBackground = true)
@Composable
private fun Preview() {
    AppTheme { AuthorField(rememberTextFieldState("Emily Dickinson")) }
}

@Preview(showBackground = true)
@Composable
private fun PreviewUnknown() {
    AppTheme { AuthorField(rememberTextFieldState()) }
}
