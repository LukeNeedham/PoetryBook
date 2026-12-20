# Move away from the Material defaults

`AppTheme` in `ui/theme/Theme.kt` builds the app's colours from the system's dynamic colour scheme (`dynamicDarkColorScheme` and `dynamicLightColorScheme`, Android 12 and up) and also passes that scheme to `MaterialTheme`, so that Material components that are not given colours use it. There is no `toMaterial` function: the Material scheme is the system's own.

The Theme convention ([`docs/app-conventions.md`](https://github.com/LukeNeedham/ci-workflows/blob/main/docs/app-conventions.md) in ci-workflows) says the app does not rely on Material for its look: every Material component is given its colours explicitly from `AppTheme.current`. **The goal is to delete the `MaterialTheme` wrapper, and with it any conversion of the app's colours into Material colours**, so that no app needs a `toMaterial` function. There is no such function here today: nothing converts the app's colours into Material colours, because the Material scheme is the system's own and the app's colours are read *from* it. For now the wrapper is tolerated.

A scan of the code (approximate) finds 153 Material component calls, of which about 69 do not set their own colours: `IconButton` 20 of 20, `Text` 21 of 75, all 7 `TextButton`s, all 4 `AlertDialog`s, 4 of 10 `HorizontalDivider`s, all 3 `Button`s, 3 of 23 `Icon`s, both `OutlinedButton`s, 2 of 3 `ModalBottomSheet`s, and the `CircularProgressIndicator`, `DropdownMenu` and `DropdownMenuItem`. The dynamic scheme stays as the *source* of the app's colours (`AppTheme` reads it to fill `AppThemeValues.Colors`); only the `MaterialTheme` wrapper and the reads of its defaults go.

What to do:

1. **Give every Material component its colours explicitly** from `AppTheme.current`, as the Theme convention asks ("If a Material 3 component is used, give it its colours explicitly from the app theme. The component must not fall back to `MaterialTheme` defaults"). Shared helpers such as `appButtonColors()` and `appTextFieldColors()` keep that short; the numbers above show where the defaults are still used.
2. **Provide what the wrapper supplies besides colours**, as composition locals set from the app theme: the ripple (`LocalIndication`), the text selection colours (`LocalTextSelectionColors`), the content colour (`LocalContentColor`) and the default text style (`LocalTextStyle`).
3. **Delete the `MaterialTheme` wrapper** in `AppTheme` (with its `@Suppress("NoMaterialTheme")`). There is no `toMaterial` function to delete in this app, because nothing converts the app's colours into Material colours: the scheme is the system's (`dynamicDarkColorScheme` and `dynamicLightColorScheme`), and `AppTheme` reads the app's colours from it. Keep that read as the source of the app's colours, and do not add a `toMaterial` function.
4. Check the previews comparison of the PR: the app should look the same.

The same goal is tracked in the wishlist of `ci-workflows` (`no-materialtheme-bridge.md`) for every app.
