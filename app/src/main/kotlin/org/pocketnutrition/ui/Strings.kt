// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.strings.AppTexts

/**
 * The app's texts, in whichever language is active.
 *
 * Every text lives in the copy deck of the contracts repository, one ICU file per language, and
 * `contract/kotlin/Strings.kt` turns each key into a member of [AppTexts]: `journal.empty` is
 * `Strings.active.journalEmpty`. To add or reword one, change the deck, never this app: nothing here holds a word
 * of its own. Texts that depend on a case of the app's own types are in `MealTexts.kt`, `CaptureTexts.kt`,
 * `targets/TargetTexts.kt` and `vault/VaultTexts.kt`.
 */
object Strings {
    /** Read again on every use, never cached, so a screen follows a change of language at once. */
    val active: AppTexts get() = AppTexts(LanguageSettings.effective)
}
