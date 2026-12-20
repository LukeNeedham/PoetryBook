package com.lukeneedham.poetrybook.ui.book

import androidx.compose.foundation.layout.Box
import com.lukeneedham.poetrybook.ui.theme.AppTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lukeneedham.poetrybook.R
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.debounce

private const val SaveDebounceMillis = 400L

/**
 * The poem's notepad in a bottom sheet. It is always a text field, ready to type in, and what is
 * typed is saved as it goes. The notes belong to the whole poem, not to one version of it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotepadSheet(
    onSaveNotes: (poemId: String, notes: String) -> Unit,
    poemId: String,
    notes: String,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.ime)
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.notepad),
                style = TextStyle(fontFamily = AppTheme.current.typefaces.title, fontSize = 22.sp, lineHeight = 28.sp),
            )
            // Bring up the keyboard only once the sheet is fully open, not while it slides in.
            NotepadField(onSaveNotes, poemId, notes, focusWhen = { sheetState.currentValue == SheetValue.Expanded })
        }
    }
}

@OptIn(FlowPreview::class) // debounce
@Composable
private fun NotepadField(
    onSaveNotes: (poemId: String, notes: String) -> Unit,
    poemId: String,
    initial: String,
    focusWhen: () -> Boolean,
) {
    val state = rememberTextFieldState(initial)
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        snapshotFlow(focusWhen).first { it }
        focusRequester.requestFocus()
    }

    // Save shortly after typing stops, and always when the sheet goes away.
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .drop(1)
            .debounce(SaveDebounceMillis)
            .collect { onSaveNotes(poemId, it) }
    }
    DisposableEffect(state) {
        onDispose {
            val text = state.text.toString()
            if (text != initial) onSaveNotes(poemId, text)
        }
    }

    val style = TextStyle(
        fontFamily = AppTheme.current.typefaces.poem,
        fontSize = 17.sp,
        lineHeight = 26.sp,
        color = AppTheme.current.colors.text.primary,
    )
    BasicTextField(
        state = state,
        textStyle = style,
        cursorBrush = SolidColor(AppTheme.current.colors.accent.background),
        decorator = { inner ->
            Box {
                if (state.text.isEmpty()) {
                    Text(
                        text = stringResource(R.string.notepad_hint),
                        style = style.copy(color = AppTheme.current.colors.text.secondary),
                        // One line, so the field is the same height empty as with a first line typed.
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                inner()
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp, max = 400.dp)
            .padding(top = 12.dp)
            .focusRequester(focusRequester),
    )
}
