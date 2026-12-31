// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import org.pocketnutrition.api.ThemeSettings
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnTheme

/**
 * Maps the shared design tokens onto Material3's colour slots.
 *
 * WHY THIS EXISTS
 * Without it, every Material3 component that is not hand-coloured renders in M3's *default baseline*
 * palette — which is purple. Nothing in `contract/kotlin/Tokens.kt` is purple. The symptom was visible
 * rather than theoretical: the meal builder's search field had a lavender container and a purple focus
 * underline, sitting inside a cream-and-green screen, because `TextField` was never given colours and
 * fell through to the default. Every future `Slider`, `Switch`, `Checkbox`, `RadioButton` and
 * `Snackbar` would have done the same.
 *
 * The tokens are still the source of truth; this only teaches Material3 where to find them, so a
 * component picks up the palette by default instead of each call site remembering to.
 *
 * ONE SCHEME PER THEME
 * The scheme is built from the [PnTheme] in use, so a Material3 component left to its defaults follows the
 * theme like the hand-coloured ones: what differs between themes comes from the theme's roles, the rest
 * from the tokens every theme shares.
 *
 * LIGHT AND DARK
 * A theme says which it is ([PnTheme.isDark]); the phone's own setting is never read. The two builders differ
 * where Material3 itself differs between light and dark, see [darkSchemeOf].
 *
 * Dynamic colour is deliberately not used: it would let the wallpaper repaint a nutrition app whose colours
 * carry meaning (`StatusOk` green, `StatusBad` red, the six cooking-method hues).
 */
internal fun colorSchemeOf(theme: PnTheme): ColorScheme = if (theme.isDark) darkSchemeOf(theme) else lightSchemeOf(theme)

private fun lightSchemeOf(theme: PnTheme): ColorScheme = lightColorScheme(
    primary = theme.actionBackground,
    onPrimary = theme.actionForeground,
    primaryContainer = PnColor.SurfaceInverse,
    onPrimaryContainer = theme.inverseForeground,

    secondary = PnColor.BrandLeaf,
    onSecondary = theme.inverseForeground,
    secondaryContainer = theme.okSoft,
    onSecondaryContainer = theme.foreground,

    // The accent, used for the few places that want warmth rather than green.
    tertiary = PnColor.BrandCarrot,
    onTertiary = theme.inverseForeground,
    tertiaryContainer = theme.carrotSoft,
    onTertiaryContainer = theme.foreground,

    background = theme.screenGround,
    onBackground = theme.foreground,
    surface = theme.cardBackground,
    onSurface = theme.foreground,
    // Where a filled field or a chip sits: the theme's soft surface, not a grey.
    surfaceVariant = theme.surfaceSoft,
    onSurfaceVariant = theme.foregroundSoft,
    surfaceContainerHighest = theme.surfaceSoft,

    outline = theme.foregroundSoft,
    outlineVariant = theme.hairline,

    error = theme.danger,
    onError = theme.inverseForeground,
    errorContainer = theme.badSoft,
    onErrorContainer = theme.foreground,

    inverseSurface = PnColor.SurfaceInverse,
    inverseOnSurface = theme.inverseForeground,
    // A snackbar's action ("Annuler") on the inverse surface: a pale leaf, not M3's lavender.
    inversePrimary = theme.inverseAccent,
)

/**
 * The scheme of a dark theme. Same roles as [lightSchemeOf], with three differences that are Material3's own
 * between light and dark:
 *
 * - `primary` is what Material3 writes as text and draws as a thin shape on a dark surface (a focused field's
 *   edge and label, a cursor, a text button, a spinner), so it is the theme's [PnTheme.tint], which reads there,
 *   and not the action fill, which does not. What is on it is the dark green of the tint's own pair. A filled
 *   action never takes its colours from the scheme: it names [PnTheme.actionBackground].
 * - `error` is written as text too: what is on it is the dark red of its pair, not white.
 * - Every surface container is set. Left alone they would be Material3's own dark greys, which no role names.
 */
private fun darkSchemeOf(theme: PnTheme): ColorScheme = darkColorScheme(
    primary = theme.tint,
    onPrimary = theme.okSoft,
    primaryContainer = PnColor.SurfaceInverse,
    onPrimaryContainer = theme.inverseForeground,

    secondary = PnColor.BrandLeaf,
    onSecondary = theme.inverseForeground,
    secondaryContainer = theme.okSoft,
    onSecondaryContainer = theme.foreground,

    tertiary = PnColor.BrandCarrot,
    onTertiary = theme.inverseForeground,
    tertiaryContainer = theme.carrotSoft,
    onTertiaryContainer = theme.foreground,

    background = theme.screenGround,
    onBackground = theme.foreground,
    surface = theme.cardBackground,
    onSurface = theme.foreground,
    surfaceVariant = theme.surfaceSoft,
    onSurfaceVariant = theme.foregroundSoft,
    surfaceTint = theme.tint,

    // From the ground up: the screen, a sheet, then what is drawn like a card (a menu, a dialog, a picker),
    // then the soft surface of a filled field and of a switch's track.
    surfaceDim = theme.screenGround,
    surfaceContainerLowest = theme.screenGround,
    surfaceContainerLow = theme.sheetGround,
    surfaceContainer = theme.cardBackground,
    surfaceContainerHigh = theme.cardBackground,
    surfaceBright = theme.cardBackground,
    surfaceContainerHighest = theme.surfaceSoft,

    outline = theme.foregroundSoft,
    outlineVariant = theme.hairline,

    error = theme.danger,
    onError = theme.badSoft,
    errorContainer = theme.badSoft,
    onErrorContainer = theme.foreground,

    inverseSurface = PnColor.SurfaceInverse,
    inverseOnSurface = theme.inverseForeground,
    inversePrimary = theme.inverseAccent,
)

/**
 * The theme a screen draws with. A screen reads it and names a role (`theme.screenGround`), never a theme.
 * Provided by [PocketNutritionTheme]; the default serves previews and tests.
 */
val LocalPnTheme = staticCompositionLocalOf { PnTheme.Default }

/** The theme in use, where a composable names a role without keeping the theme: `pnTheme.foreground`. */
internal val pnTheme: PnTheme
    @Composable @ReadOnlyComposable get() = LocalPnTheme.current

/**
 * The colours of every switch: one that is on is drawn like a filled action. Material3's own choice is the
 * scheme's primary, which a dark theme writes as text (see [colorSchemeOf]) and so is not a fill there.
 */
@Composable
internal fun pnSwitchColors(): SwitchColors =
    SwitchDefaults.colors(checkedTrackColor = pnTheme.actionBackground, checkedThumbColor = pnTheme.actionForeground)

/**
 * Wraps the app: gives every screen the chosen [theme] through [LocalPnTheme], and Material3 components a
 * colour scheme built from it instead of M3's defaults. [ThemeSettings.current] is observable state, so a
 * choice made in Settings redraws everything under this at once.
 *
 * In a dark theme the content colour is the theme's text from the root. A page pushed over the tabs sits in no
 * Material3 surface, and Compose's own default there is black: the press highlight of a row takes that colour
 * and would not show on a dark ground. A light theme keeps that default, as it always had.
 */
@Composable
fun PocketNutritionTheme(theme: PnTheme = ThemeSettings.current, content: @Composable () -> Unit) {
    val colorScheme = remember(theme) { colorSchemeOf(theme) }
    CompositionLocalProvider(LocalPnTheme provides theme) {
        MaterialTheme(colorScheme = colorScheme) {
            val contentColor = if (theme.isDark) theme.foreground else LocalContentColor.current
            CompositionLocalProvider(LocalContentColor provides contentColor, content = content)
        }
    }
}
