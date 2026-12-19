package com.lukeneedham.poetrybook.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.FontFamily

/**
 * What the theme holds, in groups: the [colors] and the typefaces. Read with `AppTheme.current`, so a colour is
 * `AppTheme.current.colors.background`. No text styles: each composable sets its own size.
 */
@Immutable
data class AppThemeValues(
    val colors: AppColors,
    /** Buttons, descriptions, hints. */
    val fontFamily: FontFamily,
    /** Titles: the bookshelf, settings, sheets, and headings in general. */
    val titleFontFamily: FontFamily,
    /** The poems themselves, book names, and page and contents numbers. */
    val poemFontFamily: FontFamily,
)
