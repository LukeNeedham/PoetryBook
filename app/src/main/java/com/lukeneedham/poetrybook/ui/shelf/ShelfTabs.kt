package com.lukeneedham.poetrybook.ui.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lukeneedham.poetrybook.R
import com.lukeneedham.poetrybook.data.Shelf
import com.lukeneedham.poetrybook.ui.theme.AppTheme

/**
 * The tabs along the bottom of the bookshelf, one for each shelf.
 *
 * @param tabModifier added to the tab of each shelf.
 */
@Composable
internal fun ShelfTabs(
    selected: Shelf,
    onSelect: (Shelf) -> Unit,
    modifier: Modifier = Modifier,
    tabModifier: (Shelf) -> Modifier = { Modifier },
) {
    val colors = AppTheme.current.colors.paper
    Column(modifier.fillMaxWidth()) {
        HorizontalDivider(color = colors.faintText.copy(alpha = 0.25f))
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            Shelf.entries.forEach { shelf ->
                val isSelected = shelf == selected
                Column(
                    modifier = tabModifier(shelf)
                        .weight(1f)
                        .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(shelf) })
                        .padding(top = 14.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(
                            when (shelf) {
                                Shelf.Personal -> R.string.shelf_personal
                                Shelf.Collected -> R.string.shelf_collected
                            },
                        ),
                        style = TextStyle(
                            fontFamily = AppTheme.current.typefaces.title,
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = if (isSelected) colors.accent else colors.faintText,
                    )
                    Box(
                        Modifier
                            .padding(top = 6.dp)
                            .width(32.dp)
                            .height(3.dp)
                            .background(if (isSelected) colors.accent else Color.Transparent),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun Preview() {
    AppTheme { ShelfTabs(selected = Shelf.Personal, onSelect = {}) }
}

@Preview(showBackground = true)
@Composable
private fun PreviewCollected() {
    AppTheme { ShelfTabs(selected = Shelf.Collected, onSelect = {}) }
}
