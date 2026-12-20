package com.lukeneedham.poetrybook.ui.theme

import com.lukeneedham.common.ui.DebugTheme

/** What the shared library's debug pages are drawn with, so that they match the app. */
fun AppThemeValues.toDebugTheme() = DebugTheme(
    background = colors.background,
    onBackground = colors.text.primary,
    surface = colors.sheet.highlight,
    onSurface = colors.text.secondary,
    primary = colors.accent.background,
    onPrimary = colors.accent.text,
    outline = colors.border,
    error = colors.status.failed,
    warning = colors.status.warning,
    fontFamily = typefaces.body,
)
