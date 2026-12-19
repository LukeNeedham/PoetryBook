package com.lukeneedham.poetrybook

import androidx.compose.runtime.Composable
import com.lukeneedham.poetrybook.navigation.AppNavigation
import com.lukeneedham.poetrybook.ui.theme.AppTheme
import com.lukeneedham.common.ui.ProvideDebugSettings
import com.lukeneedham.poetrybook.ui.theme.toDebugTheme

/**
 * The one composable [MainActivity] calls: everything the UI sits in, then the navigation. Keep it wrapped in
 * [ProvideDebugSettings] even if no screen reads a setting yet, so a setting added to the library later reaches every
 * screen.
 */
@Composable
fun Root() {
    AppTheme {
        ProvideDebugSettings(theme = AppTheme.current.toDebugTheme()) {
            AppNavigation()
        }
    }
}
