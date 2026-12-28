// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.pocketnutrition.api.ApiException
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.ReportRefusal
import org.pocketnutrition.core.ReportWait
import org.pocketnutrition.core.recentQuantityText
import org.pocketnutrition.core.strings.AppTexts

// Which text goes with which case of the app's own types. The words are the deck's: a function here only chooses
// between keys, so that a translator sees each case as its own entry.

fun AppTexts.mealSlotName(slot: MealSlot): String = when (slot) {
    MealSlot.BREAKFAST -> mealSlotsNameBreakfast
    MealSlot.LUNCH -> mealSlotsNameLunch
    MealSlot.SNACK -> mealSlotsNameSnack
    MealSlot.DINNER -> mealSlotsNameDinner
}

fun AppTexts.mealSlotAddTo(slot: MealSlot): String = when (slot) {
    MealSlot.BREAKFAST -> mealSlotsAddToBreakfast
    MealSlot.LUNCH -> mealSlotsAddToLunch
    MealSlot.SNACK -> mealSlotsAddToSnack
    MealSlot.DINNER -> mealSlotsAddToDinner
}

fun AppTexts.mealSlotOptions(slot: MealSlot): String = when (slot) {
    MealSlot.BREAKFAST -> mealSlotsOptionsBreakfast
    MealSlot.LUNCH -> mealSlotsOptionsLunch
    MealSlot.SNACK -> mealSlotsOptionsSnack
    MealSlot.DINNER -> mealSlotsOptionsDinner
}

fun AppTexts.mealSlotDelete(slot: MealSlot): String = when (slot) {
    MealSlot.BREAKFAST -> mealSlotsDeleteBreakfast
    MealSlot.LUNCH -> mealSlotsDeleteLunch
    MealSlot.SNACK -> mealSlotsDeleteSnack
    MealSlot.DINNER -> mealSlotsDeleteDinner
}

fun AppTexts.mealSlotDeleteConfirm(slot: MealSlot): String = when (slot) {
    MealSlot.BREAKFAST -> mealSlotsDeleteConfirmBreakfast
    MealSlot.LUNCH -> mealSlotsDeleteConfirmLunch
    MealSlot.SNACK -> mealSlotsDeleteConfirmSnack
    MealSlot.DINNER -> mealSlotsDeleteConfirmDinner
}

fun AppTexts.mealPageOpenA11y(slot: MealSlot): String = when (slot) {
    MealSlot.BREAKFAST -> mealSlotsOpenBreakfast
    MealSlot.LUNCH -> mealSlotsOpenLunch
    MealSlot.SNACK -> mealSlotsOpenSnack
    MealSlot.DINNER -> mealSlotsOpenDinner
}

/** The title of the meal tray once pulled up, "Mon déjeuner". */
fun AppTexts.trayTitle(slot: MealSlot): String = when (slot) {
    MealSlot.BREAKFAST -> mealSlotsTrayTitleBreakfast
    MealSlot.LUNCH -> mealSlotsTrayTitleLunch
    MealSlot.SNACK -> mealSlotsTrayTitleSnack
    MealSlot.DINNER -> mealSlotsTrayTitleDinner
}

/** "Souvent au déjeuner", the header of the foods often eaten in this slot. */
fun AppTexts.recentsTitle(slot: MealSlot): String = when (slot) {
    MealSlot.BREAKFAST -> mealSlotsUsuallyBreakfast
    MealSlot.LUNCH -> mealSlotsUsuallyLunch
    MealSlot.SNACK -> mealSlotsUsuallySnack
    MealSlot.DINNER -> mealSlotsUsuallyDinner
}

fun AppTexts.recentsYesterday(slot: MealSlot): String = when (slot) {
    MealSlot.BREAKFAST -> mealSlotsYesterdayBreakfast
    MealSlot.LUNCH -> mealSlotsYesterdayLunch
    MealSlot.SNACK -> mealSlotsYesterdaySnack
    MealSlot.DINNER -> mealSlotsYesterdayDinner
}

fun AppTexts.cookingMethod(id: String): String = when (id) {
    "raw" -> cookingMethodsRaw
    "boiled" -> cookingMethodsBoiled
    "steamed" -> cookingMethodsSteamed
    "grilled" -> cookingMethodsGrilled
    "roasted" -> cookingMethodsRoasted
    "fried" -> cookingMethodsFried
    else -> cookingMethodsCookedGeneric
}

/**
 * The method inside a line, "150 g · grillé". Its own entries, because not every language lowercases a word there.
 * Null for a raw food, which the line does not mention.
 */
private fun AppTexts.cookingMethodInline(id: String): String? = when (id) {
    "", "raw" -> null
    "boiled" -> cookingMethodsInlineBoiled
    "steamed" -> cookingMethodsInlineSteamed
    "grilled" -> cookingMethodsInlineGrilled
    "roasted" -> cookingMethodsInlineRoasted
    "fried" -> cookingMethodsInlineFried
    else -> cookingMethodsInlineCookedGeneric
}

fun AppTexts.journalFoodDetail(quantity: Int, unit: String, method: String): String =
    cookingMethodInline(method)?.let { journalDayFoodDetail(quantity = "$quantity", unit = unit, method = it) }
        ?: "$quantity $unit"

fun AppTexts.recentDetail(quantity: Double, portionUnit: String?, method: String): String {
    val amount = recentQuantityText(quantity, portionUnit)
    return cookingMethodInline(method)?.let { recentsDetail(quantity = amount, method = it) } ?: amount
}

/** "(pesé avant cuisson)". */
fun AppTexts.weighedInline(measuredState: String): String =
    if (measuredState == "cooked") ingredientCardWeighedAfter else ingredientCardWeighedBefore

fun AppTexts.yieldHint(display: String, heavier: Boolean): String =
    if (heavier) yieldHintHeavier(display) else yieldHintLighter(display)

fun AppTexts.dishPartsUnit(servings: Int): String = if (servings > 1) dishPartsOfServings(servings) else "×"

/**
 * What to show for a failed request: the message [AppTexts.errorsPrefix] then introduces. Anything that is not an
 * [ApiException] keeps its own message, which no copy exists for.
 */
fun AppTexts.failureText(failure: Throwable): String? = when (failure) {
    ApiException.Offline -> errorsOffline
    ApiException.TimedOut -> errorsTimedOut
    ApiException.Unreachable -> errorsUnreachable
    is ApiException.BadStatus -> errorsBadStatus(failure.code)
    ApiException.Malformed -> errorsMalformed
    else -> failure.message
}

/** What to tell someone whose report was not taken. */
fun AppTexts.reportRefusalText(refusal: ReportRefusal): String = when (refusal) {
    ReportRefusal.AccountNeeded -> feedbackAccountBody
    ReportRefusal.SignedOut -> vaultErrDeviceRevoked
    ReportRefusal.Blocked -> feedbackErrBlocked
    is ReportRefusal.Quota -> when (val wait = refusal.retryAfterSeconds?.let(ReportWait::of)) {
        is ReportWait.Minutes -> feedbackErrQuotaMinutes(wait.count)
        is ReportWait.Hours -> feedbackErrQuotaHours(wait.count)
        null -> feedbackFailure
    }
    ReportRefusal.VaultNotTrusted -> feedbackErrVaultNotTrusted
    ReportRefusal.VaultTooOld -> feedbackErrVaultTooOld
    ReportRefusal.Unavailable -> feedbackFailure
}

/** The data sources, each a Markdown paragraph with its own links. */
val AppTexts.aboutSources: List<String>
    get() = listOf(
        aboutSourceCiqual, aboutSourceMccance, aboutSourceUsda, aboutSourceBls,
        aboutSourceNevo, aboutSourceMatvaretabellen, aboutSourceLivsmedelsverket, aboutSourceFrida,
        aboutSourceFineli, aboutSourceIsgem, aboutSourceCrea, aboutSourceEfsaFcdb, aboutSourceFsanz,
        aboutSourceOpenFoodFacts, aboutSourceEfsa,
    )

/** "Kotlin and AndroidX (including Compose) — Apache License 2.0". */
fun AppTexts.aboutThirdParty(names: List<String>, including: String?, partOf: String?, licence: String): String {
    var component = names.last()
    if (names.size > 1) component = aboutThirdPartyAnd(components = names.dropLast(1).joinToString(", "), last = component)
    if (including != null) component = aboutThirdPartyIncluding(component = component, included = including)
    if (partOf != null) component = aboutThirdPartyPartOf(component = component, parent = partOf)
    return aboutThirdPartyLicence(component = component, licence = licence)
}
