package com.lukeneedham.poetrybook.ui.theme

import androidx.compose.runtime.Immutable

/**
 * What the theme holds, in groups: the [colors] and the [typefaces]. Read with `AppTheme.current`, so a colour is
 * `AppTheme.current.colors.background`. No text styles: each composable sets its own size.
 */
@Immutable
data class AppThemeValues(
    val colors: AppColors,
    val typefaces: AppTypefaces,
)
