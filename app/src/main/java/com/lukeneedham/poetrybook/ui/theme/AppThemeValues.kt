package com.lukeneedham.poetrybook.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/**
 * What the theme holds, in groups: the [colors] and the [typefaces]. Read with `AppTheme.current`, so a colour is
 * `AppTheme.current.colors.background`. No text styles: each composable sets its own size.
 */
@Immutable
data class AppThemeValues(
    val colors: Colors,
    val typefaces: Typefaces,
) {
    /** Every colour the app uses, named for what it is used for, never for a Material slot. */
    @Immutable
    data class Colors(
        /** Behind the settings and bin pages. */
        val background: Color,
        /** The text on the [background] and on a [sheet]. */
        val textPrimary: Color,
        /** Descriptions, hints and numbers on the [background] and on a [sheet]. */
        val textSecondary: Color,
        /** The brand colour: the selected row, cursors, headings of sheets. */
        val accent: Color,
        /** Text and icons on the [accent]. */
        val onAccent: Color,
        /** Outlines and dividers. */
        val border: Color,
        /** Error text. */
        val failed: Color,
        /** Needs attention, but nothing is broken. */
        val warning: Color,
        /** The bottom sheets. */
        val sheet: Color,
        /** The highlighted row of a [sheet]. */
        val sheetHighlight: Color,
        /** The page of the book. */
        val paper: Color,
        /** The poem text on the [paper]. */
        val ink: Color,
        /** Faint text and icons on the [paper]. */
        val faintInk: Color,
        /** Accent on the [paper]. */
        val paperAccent: Color,
    )

    /** Every typeface the app uses, named for its use. */
    @Immutable
    data class Typefaces(
        /** Buttons, descriptions, hints. */
        val body: FontFamily,
        /** Titles: the bookshelf, settings, sheets, and headings in general. */
        val title: FontFamily,
        /** The poems themselves, book names, and page and contents numbers. */
        val poem: FontFamily,
    )
}
