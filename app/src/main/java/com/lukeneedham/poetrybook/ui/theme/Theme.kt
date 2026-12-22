package com.lukeneedham.poetrybook.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily

val LocalAppTheme = staticCompositionLocalOf<AppThemeValues> { error("No AppTheme provided") }

private val LightPaper = Paper(
    paper = Color(0xFFFBF6EA),
    ink = Color(0xFF2B2620),
    faintInk = Color(0xFF8A8174),
    accent = Color(0xFF8B4A2B),
)

private val DarkPaper = Paper(
    paper = Color(0xFF211F1B),
    ink = Color(0xFFE9E2D3),
    faintInk = Color(0xFF8F887B),
    accent = Color(0xFFD9A06F),
)

private class Paper(val paper: Color, val ink: Color, val faintInk: Color, val accent: Color)

/**
 * The app's own theme, set up by hand with a composition local. Light and dark are decided here. The pages of the book have
 * their own colours; the rest follows the system's dynamic colour (Android 12 and up).
 */
@Composable
fun AppTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme()
        else -> lightColorScheme()
    }
    val paper = if (darkTheme) DarkPaper else LightPaper
    val values = AppThemeValues(
        colors = AppThemeValues.Colors(
            background = colorScheme.background,
            text = AppThemeValues.Colors.Text(
                primary = colorScheme.onSurface,
                secondary = colorScheme.onSurfaceVariant,
            ),
            accent = AppThemeValues.Colors.Accent(
                background = colorScheme.primary,
                text = colorScheme.onPrimary,
            ),
            border = colorScheme.outline,
            status = AppThemeValues.Colors.Status(
                failed = colorScheme.error,
                warning = colorScheme.tertiary,
            ),
            sheet = AppThemeValues.Colors.Sheet(
                background = colorScheme.surfaceContainerHigh,
                highlight = colorScheme.surfaceContainerHighest,
            ),
            paper = AppThemeValues.Colors.Paper(
                background = paper.paper,
                text = paper.ink,
                faintText = paper.faintInk,
                accent = paper.accent,
            ),
        ),
        typefaces = AppThemeValues.Typefaces(body = FontFamily.Default, title = FontFamily.Serif, poem = FontFamily.Serif),
    )
    // The Material components (Surface, Button, Switch, ...) read their defaults from here.
    @Suppress("NoMaterialTheme")
    androidx.compose.material3.MaterialTheme(colorScheme = colorScheme) { // lint:ignore no-material-theme: tolerated until wishlist/move-away-from-material-defaults.md is done
        CompositionLocalProvider(LocalAppTheme provides values, content = content)
    }
}

object AppTheme {
    val current: AppThemeValues
        @Composable get() = LocalAppTheme.current
}
