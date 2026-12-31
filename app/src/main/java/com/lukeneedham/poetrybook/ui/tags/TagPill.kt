package com.lukeneedham.poetrybook.ui.tags

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lukeneedham.poetrybook.ui.shelf.BookPalette
import com.lukeneedham.poetrybook.ui.shelf.CoverTextColor
import com.lukeneedham.poetrybook.ui.theme.AppTheme

/** A tag's name on a pill of its [color], the cover colour of its book. It only shows the tag: it is not tapped. */
@Composable
internal fun TagPill(name: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = name,
        style = TextStyle(
            fontFamily = AppTheme.current.typefaces.poem,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
        ),
        color = CoverTextColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .background(color, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Preview
@Composable
private fun Preview() {
    AppTheme { TagPill(name = "Nature", color = BookPalette[3]) }
}

@Preview
@Composable
private fun PreviewLongName() {
    AppTheme { TagPill(name = "Poems written on the long train home from the coast", color = BookPalette[6]) }
}
