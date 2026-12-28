// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import java.util.Locale

/**
 * The locale that writes dates and times in a language of the app: the app's language, not the phone's. English and
 * French keep the region their formats were designed with, "7:30 PM" and "19:30".
 */
fun appLocale(lang: String): Locale = when (lang) {
    "en" -> Locale.US
    "fr" -> Locale.FRANCE
    else -> Locale.forLanguageTag(lang)
}
