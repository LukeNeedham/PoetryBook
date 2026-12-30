package com.lukeneedham.poetrybook.ui.bin

import com.lukeneedham.poetrybook.data.Shelf
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lukeneedham.poetrybook.R
import com.lukeneedham.poetrybook.ui.book.formatTimestamp
import androidx.compose.ui.tooling.preview.Preview
import com.lukeneedham.poetrybook.ui.theme.AppTheme
import com.lukeneedham.poetrybook.data.BinPoem

@Composable
internal fun BinPoemPageContent(poem: BinPoem, onBack: () -> Unit, onRestore: () -> Unit, onDeleteForever: () -> Unit) {
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }

    BinScaffold(title = poem.title.ifBlank { stringResource(R.string.untitled) }, onBack = onBack) {
        Text(
            text = listOfNotNull(
                if (poem.shelf == Shelf.Collected) stringResource(R.string.shelf_collected) else null,
                poem.author.ifBlank { null },
                if (poem.bookName.isBlank()) null else stringResource(R.string.bin_poem_from, poem.bookName),
                formatTimestamp(poem.deletedAt),
            ).joinToString(" · "),
            style = TextStyle(fontFamily = AppTheme.current.typefaces.body, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.25.sp),
            color = AppTheme.current.colors.text.secondary,
            modifier = Modifier.padding(start = 8.dp, top = 8.dp),
        )
        Button(
            onClick = onRestore,
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 16.dp),
        ) { Text(stringResource(R.string.restore)) }
        OutlinedButton(
            onClick = { confirmingDelete = true },
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp),
        ) { Text(stringResource(R.string.delete_forever)) }

        SelectionContainer {
            Text(
                text = poem.body.ifBlank { stringResource(R.string.empty_poem_hint) },
                style = TextStyle(fontFamily = AppTheme.current.typefaces.poem, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp),
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 24.dp, bottom = 24.dp),
            )
        }
    }

    if (confirmingDelete) {
        DeleteForeverDialog(
            message = stringResource(
                if (poem.shelf == Shelf.Collected) {
                    R.string.delete_forever_collected_poem_message
                } else {
                    R.string.delete_forever_poem_message
                },
            ),
            onConfirm = {
                confirmingDelete = false
                onDeleteForever()
            },
            onDismiss = { confirmingDelete = false },
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun Preview() {
    AppTheme {
        BinPoemPageContent(
            poem = BinPoem("p", "Evening", "The light goes slowly\nover the roofs", "Love poems", deletedAt = 1_700_100_000_000),
            onBack = {},
            onRestore = {},
            onDeleteForever = {},
        )
    }
}
