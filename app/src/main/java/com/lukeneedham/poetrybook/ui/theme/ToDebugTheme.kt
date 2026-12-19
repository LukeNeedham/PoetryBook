package com.lukeneedham.poetrybook.ui.theme

import com.lukeneedham.common.ui.DebugTheme

/** What the shared library's debug pages are drawn with, so that they match the app. */
fun AppThemeValues.toDebugTheme() = DebugTheme(
    background = colors.background,
    onBackground = colors.textPrimary,
    surface = colors.sheetHighlight,
    onSurface = colors.textSecondary,
    primary = colors.accent,
    onPrimary = colors.onAccent,
    outline = colors.border,
    error = colors.failed,
    warning = colors.warning,
    fontFamily = typefaces.body,
)
