// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.api

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import org.pocketnutrition.core.design.PnTheme

/**
 * The look the app wears, chosen in the Theme section of Settings: one of [PnTheme.All], kept on this device
 * only (not in the vault, not synced). Nothing stored, or an id this build does not have, is [PnTheme.Default].
 *
 * Backed by `mutableStateOf` for the reason [LanguageSettings] gives: every screen reads it while composing, so
 * a choice redraws them at once, with no restart.
 *
 * [init] must run once, from `MainActivity.onCreate`, before the first frame.
 */
object ThemeSettings {

    private const val PREFS_NAME = "theme_settings"

    private val choice = mutableStateOf<ThemeChoice?>(null)

    fun init(context: Context) {
        if (choice.value != null) return
        choice.value = ThemeChoice(context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }

    /** The theme to draw with now. */
    val current: PnTheme get() = choice.value?.current ?: PnTheme.Default

    /** Applies [theme] at once and keeps it for the next launches. */
    fun choose(theme: PnTheme) {
        choice.value?.choose(theme)
    }
}

/** The stored choice, apart from [Context] so a test can give it its own preferences. */
internal class ThemeChoice(private val prefs: SharedPreferences) {

    private val id = mutableStateOf(prefs.getString(PnTheme.StorageKey, null))

    val current: PnTheme get() = PnTheme.byId(id.value)

    fun choose(theme: PnTheme) {
        id.value = theme.id
        prefs.edit { putString(PnTheme.StorageKey, theme.id) }
    }
}
