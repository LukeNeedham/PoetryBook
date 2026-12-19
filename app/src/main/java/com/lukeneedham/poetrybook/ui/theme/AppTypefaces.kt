package com.lukeneedham.poetrybook.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.FontFamily

/** Every typeface the app uses, named for its use. */
@Immutable
data class AppTypefaces(
    /** Buttons, descriptions, hints. */
    val body: FontFamily,
    /** Titles: the bookshelf, settings, sheets, and headings in general. */
    val title: FontFamily,
    /** The poems themselves, book names, and page and contents numbers. */
    val poem: FontFamily,
)
