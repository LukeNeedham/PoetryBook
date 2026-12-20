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
        val text: Text,
        val accent: Accent,
        /** Outlines and dividers. */
        val border: Color,
        val status: Status,
        val sheet: Sheet,
        val paper: Paper,
    ) {
        @Immutable
        data class Text(
            /** The text on the [background] and on a [sheet]. */
            val primary: Color,
            /** Descriptions, hints and numbers on the [background] and on a [sheet]. */
            val secondary: Color,
        )

        @Immutable
        data class Accent(
            /** The brand colour: the selected row, cursors, headings of sheets. */
            val background: Color,
            /** Text and icons on the [accent]. */
            val text: Color,
        )

        @Immutable
        data class Status(
            /** Error text. */
            val failed: Color,
            /** Needs attention, but nothing is broken. */
            val warning: Color,
        )

        @Immutable
        data class Sheet(
            /** The bottom sheets. */
            val background: Color,
            /** The highlighted row of a [sheet]. */
            val highlight: Color,
        )

        @Immutable
        data class Paper(
            /** The page of the book. */
            val background: Color,
            /** The poem text on the [paper]. */
            val text: Color,
            /** Faint text and icons on the [paper]. */
            val faintText: Color,
            /** Accent on the [paper]. */
            val accent: Color,
        )
    }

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
