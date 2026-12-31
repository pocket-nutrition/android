// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnCooking
import org.pocketnutrition.core.design.PnRole
import org.pocketnutrition.core.design.PnTheme

/**
 * The Material3 colour scheme built from a theme: what a component the app does not colour itself draws with.
 * The two light themes keep the scheme they had before a dark theme existed; a dark theme leaves no slot a
 * component fills a surface with to Material3's own palette.
 */
class ThemeSchemeTest {

    @Test
    fun `the light themes keep the scheme they had when every colour was a token`() {
        listOf(PnTheme.WhiteGreen, PnTheme.Cream).forEach { theme ->
            assertEquals(theme.id, schemeBeforeRoles(theme).toString(), colorSchemeOf(theme).toString())
        }
    }

    @Test
    fun `a dark theme draws every Material surface with one of its own grounds`() {
        val theme = PnTheme.Dark
        val scheme = colorSchemeOf(theme)
        val grounds = setOf(theme.screenGround, theme.sheetGround, theme.cardBackground, theme.surfaceSoft)

        surfaces(scheme).forEach { (slot, colour) ->
            assertTrue("$slot is $colour, which is no ground of the dark theme", colour in grounds)
        }
    }

    @Test
    fun `a dark theme leaves no surface or text to the baseline dark palette`() {
        val scheme = colorSchemeOf(PnTheme.Dark)
        val baseline = darkColorScheme()

        (surfaces(scheme) + texts(scheme)).forEach { (slot, colour) ->
            assertTrue("$slot is still Material3's own", colour != (surfaces(baseline) + texts(baseline)).getValue(slot))
        }
    }

    @Test
    fun `what a scheme writes on a surface can be read on it, in every theme`() {
        PnTheme.All.forEach { theme ->
            val scheme = colorSchemeOf(theme)
            val pairs = mapOf(
                "onSurface on surface" to (scheme.onSurface to scheme.surface),
                "onSurfaceVariant on surface" to (scheme.onSurfaceVariant to scheme.surface),
                "onBackground on background" to (scheme.onBackground to scheme.background),
                "primary on surface" to (scheme.primary to scheme.surface),
                "primary on background" to (scheme.primary to scheme.background),
                "onPrimary on primary" to (scheme.onPrimary to scheme.primary),
                "error on surface" to (scheme.error to scheme.surface),
                "onError on error" to (scheme.onError to scheme.error),
                "inverseOnSurface on inverseSurface" to (scheme.inverseOnSurface to scheme.inverseSurface),
                "inversePrimary on inverseSurface" to (scheme.inversePrimary to scheme.inverseSurface),
            )

            pairs.forEach { (name, pair) ->
                val ratio = contrast(pair.first, pair.second)
                assertTrue("${theme.id}: $name is $ratio:1, under $TEXT_CONTRAST:1", ratio >= TEXT_CONTRAST)
            }
        }
    }

    @Test
    fun `a switch that is on is a filled action, whatever the scheme writes with`() {
        // The scheme's primary is text in a dark theme; the switch names the action roles instead (pnSwitchColors).
        // In a light theme the two are the same colours, which is why the light themes did not move.
        listOf(PnTheme.WhiteGreen, PnTheme.Cream).forEach { theme ->
            val scheme = colorSchemeOf(theme)

            assertEquals(theme.id, scheme.primary, theme.actionBackground)
            assertEquals(theme.id, scheme.onPrimary, theme.actionForeground)
        }
    }

    @Test
    fun `in the light themes a role is the token the screens named before it`() {
        // Every screen names roles since the dark theme. This is why the two light themes did not move: there,
        // each role the screens took is the very colour of the token it replaced.
        listOf(PnTheme.WhiteGreen, PnTheme.Cream).forEach { theme ->
            val before = mapOf(
                "foreground" to (theme.foreground to PnColor.InkDefault),
                "foregroundSoft" to (theme.foregroundSoft to PnColor.InkSoft),
                "hairline" to (theme.hairline to PnColor.InkLine),
                "cardBackground" to (theme.cardBackground to PnColor.SurfaceCard),
                "tabBarBackground" to (theme.tabBarBackground to PnColor.SurfaceCard),
                "accent" to (theme.accent to PnColor.BrandLeaf),
                "tint" to (theme.tint to PnColor.BrandLeafDeep),
                "danger" to (theme.danger to PnColor.StatusBad),
                "badSoft" to (theme.badSoft to PnColor.StatusBadSoft),
                "warnSoft" to (theme.warnSoft to PnColor.StatusWarnSoft),
                "seaSoft" to (theme.seaSoft to PnColor.HueSeaSoft),
                "goldSoft" to (theme.goldSoft to PnColor.HueGoldSoft),
                "plumSoft" to (theme.plumSoft to PnColor.HuePlumSoft),
                "onOkSoft" to (theme.onOkSoft to PnColor.OnSoftOk),
                "onWarnSoft" to (theme.onWarnSoft to PnColor.OnSoftWarn),
                "onBadSoft" to (theme.onBadSoft to PnColor.OnSoftBad),
                "onSeaSoft" to (theme.onSeaSoft to PnColor.OnSoftSea),
                "onGoldSoft" to (theme.onGoldSoft to PnColor.OnSoftGold),
                "onPlumSoft" to (theme.onPlumSoft to PnColor.OnSoftPlum),
                "scrim" to (theme.scrim to PnRole.DialogScrim),
                "sheetGround" to (theme.sheetGround to theme.screenGround),
                "fieldBorder" to (theme.fieldBorder to theme.cardBorder),
                "inverseAccent" to (theme.inverseAccent to theme.okSoft),
            )

            before.forEach { (role, pair) -> assertEquals("${theme.id}: $role", pair.second, pair.first) }
            PnCooking.Methods.forEach { method ->
                assertEquals("${theme.id}: ${method.id} pill", method.soft, method.soft(theme))
                assertEquals("${theme.id}: ${method.id} pill text", method.onSoft, method.onSoft(theme))
            }
        }
    }

    private companion object {
        /** WCAG AA for text. */
        const val TEXT_CONTRAST = 4.5

        /** The scheme `Theme.kt` built until contract 4.8.0, from the tokens and the roles that existed then. */
        fun schemeBeforeRoles(theme: PnTheme): ColorScheme = lightColorScheme(
            primary = theme.actionBackground,
            onPrimary = theme.actionForeground,
            primaryContainer = PnColor.SurfaceInverse,
            onPrimaryContainer = theme.inverseForeground,
            secondary = PnColor.BrandLeaf,
            onSecondary = theme.inverseForeground,
            secondaryContainer = theme.okSoft,
            onSecondaryContainer = PnColor.InkDefault,
            tertiary = PnColor.BrandCarrot,
            onTertiary = theme.inverseForeground,
            tertiaryContainer = theme.carrotSoft,
            onTertiaryContainer = PnColor.InkDefault,
            background = theme.screenGround,
            onBackground = PnColor.InkDefault,
            surface = PnColor.SurfaceCard,
            onSurface = PnColor.InkDefault,
            surfaceVariant = theme.surfaceSoft,
            onSurfaceVariant = PnColor.InkSoft,
            surfaceContainerHighest = theme.surfaceSoft,
            outline = PnColor.InkSoft,
            outlineVariant = PnColor.InkLine,
            error = PnColor.StatusBad,
            onError = theme.inverseForeground,
            errorContainer = PnColor.StatusBadSoft,
            onErrorContainer = PnColor.InkDefault,
            inverseSurface = PnColor.SurfaceInverse,
            inverseOnSurface = theme.inverseForeground,
            inversePrimary = theme.okSoft,
        )

        fun surfaces(scheme: ColorScheme): Map<String, Color> = mapOf(
            "background" to scheme.background,
            "surface" to scheme.surface,
            "surfaceVariant" to scheme.surfaceVariant,
            "surfaceDim" to scheme.surfaceDim,
            "surfaceBright" to scheme.surfaceBright,
            "surfaceContainerLowest" to scheme.surfaceContainerLowest,
            "surfaceContainerLow" to scheme.surfaceContainerLow,
            "surfaceContainer" to scheme.surfaceContainer,
            "surfaceContainerHigh" to scheme.surfaceContainerHigh,
            "surfaceContainerHighest" to scheme.surfaceContainerHighest,
        )

        fun texts(scheme: ColorScheme): Map<String, Color> = mapOf(
            "onBackground" to scheme.onBackground,
            "onSurface" to scheme.onSurface,
            "onSurfaceVariant" to scheme.onSurfaceVariant,
            "primary" to scheme.primary,
            "onPrimary" to scheme.onPrimary,
            "outline" to scheme.outline,
            "outlineVariant" to scheme.outlineVariant,
            "error" to scheme.error,
            "onError" to scheme.onError,
        )

        fun contrast(a: Color, b: Color): Double {
            val light = maxOf(a.luminance(), b.luminance()) + 0.05
            val dark = minOf(a.luminance(), b.luminance()) + 0.05
            return light / dark
        }
    }
}
