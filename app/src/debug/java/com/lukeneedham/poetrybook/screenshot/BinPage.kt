package com.lukeneedham.poetrybook.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.lukeneedham.poetrybook.data.BinPoem
import com.lukeneedham.poetrybook.ui.bin.BinPageContent
import com.lukeneedham.poetrybook.ui.theme.AppTheme

/** Rendered by CI to docs/screenshots/<position in order.txt>-BinPage.png: the bin with a deleted poem. */
@Preview
@Composable
private fun BinPageScreenshot() {
    AppTheme {
        BinPageContent(
            poems = listOf(BinPoem("p", "Evening", "The light goes slowly", "Love poems", deletedAt = 1_700_100_000_000)),
            onBack = {},
            onOpenPoem = {},
        )
    }
}
