package com.lukeneedham.poetrybook.ui.book

import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.background
import com.lukeneedham.poetrybook.ui.theme.AppTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lukeneedham.poetrybook.R

/**
 * The buttons along the top of the book: the bookshelf and a ribbon for the contents on the left,
 * and on the right a share button, the poem's history, its notepad, and a pencil to edit it.
 * The history and notepad only work for a poem that has been saved, so they are greyed out for the
 * blank page at the end. A collected poem keeps no history, so [showHistory] leaves that button out.
 *
 *
 * It's a band of its own above the pages, with its own paper, so it never turns with them.
 * Whoever places it deals with the status bar inset.
 */
@Composable
internal fun BookToolbar(
    editing: Boolean,
    canEdit: Boolean,
    hasPoem: Boolean,
    canShare: Boolean,
    onShare: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenNotepad: () -> Unit,
    onOpenShelf: () -> Unit,
    onOpenContents: () -> Unit,
    onToggleEditing: () -> Unit,
    modifier: Modifier = Modifier,
    showHistory: Boolean = true,
    historyModifier: Modifier = Modifier,
    editModifier: Modifier = Modifier,
) {
    val colors = AppTheme.current.colors
    Column(modifier = modifier.fillMaxWidth().background(colors.paper.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onOpenShelf) {
                Icon(
                    painter = painterResource(R.drawable.ic_shelf),
                    contentDescription = stringResource(R.string.bookshelf),
                    tint = colors.paper.accent,
                )
            }
            IconButton(onClick = onOpenContents) {
                Icon(
                    painter = painterResource(R.drawable.ic_ribbon),
                    contentDescription = stringResource(R.string.contents),
                    tint = colors.paper.accent,
                )
            }
            Box(Modifier.weight(1f))
            IconButton(onClick = onShare, enabled = canShare) {
                Icon(
                    painter = painterResource(R.drawable.ic_share),
                    contentDescription = stringResource(R.string.share),
                    tint = colors.paper.accent.copy(alpha = if (canShare) 1f else 0.35f),
                )
            }
            if (showHistory) {
                IconButton(onClick = onOpenHistory, enabled = hasPoem, modifier = historyModifier) {
                    Icon(
                        painter = painterResource(R.drawable.ic_history),
                        contentDescription = stringResource(R.string.history),
                        tint = colors.paper.accent.copy(alpha = if (hasPoem) 1f else 0.35f),
                    )
                }
            }
            IconButton(onClick = onOpenNotepad, enabled = hasPoem) {
                Icon(
                    painter = painterResource(R.drawable.ic_notepad),
                    contentDescription = stringResource(R.string.notepad),
                    tint = colors.paper.accent.copy(alpha = if (hasPoem) 1f else 0.35f),
                )
            }
            // The contents page has no poem to edit.
            IconButton(onClick = onToggleEditing, enabled = editing || canEdit, modifier = editModifier) {
                Icon(
                    painter = painterResource(if (editing) R.drawable.ic_check else R.drawable.ic_pencil),
                    contentDescription = stringResource(if (editing) R.string.done else R.string.edit),
                    tint = colors.paper.accent.copy(alpha = if (editing || canEdit) 1f else 0.35f),
                )
            }
        }
        HorizontalDivider(color = colors.paper.faintText.copy(alpha = 0.25f))
    }
}

@Preview(showBackground = true)
@Composable
private fun Preview() {
    AppTheme {
        BookToolbar(
            editing = false,
            canEdit = true,
            hasPoem = true,
            canShare = true,
            onShare = {},
            onOpenHistory = {},
            onOpenNotepad = {},
            onOpenShelf = {},
            onOpenContents = {},
            onToggleEditing = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewWithoutHistory() {
    AppTheme {
        BookToolbar(
            editing = false,
            canEdit = true,
            hasPoem = true,
            canShare = true,
            onShare = {},
            onOpenHistory = {},
            onOpenNotepad = {},
            onOpenShelf = {},
            onOpenContents = {},
            onToggleEditing = {},
            showHistory = false,
        )
    }
}
