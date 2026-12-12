// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.pocketnutrition.api.ApiException
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.recentQuantityText
import org.pocketnutrition.recognition.EntryIssue
import org.pocketnutrition.recognition.SkipReason

/**
 * English copy, added in contract 2.0.0. See [AppStrings] for where every entry comes from — the
 * contract-sourced ones are hand-translated against the French value and its context, not
 * machine-translated.
 */
object EnStrings : AppStrings {

    override val BRAND = "Pocket Nutrition"

    override val TAB_TODAY = "Today"
    override val TAB_JOURNAL = "Journal"
    override val TAB_DISHES = "My dishes"
    override val TAB_SETTINGS = "Settings"
    override val TODAY_TITLE = "Today"
    override val TODAY_ADD = "Add"
    override val DISHES_EMPTY_TITLE = "No dishes yet"
    override val DISHES_TITLE = "My dishes"
    override val DISHES_FILTER_PLACEHOLDER = "Search my dishes"
    override fun dishesIngredients(count: Int) = "$count ingredient${if (count == 1) "" else "s"}"
    override val DISHES_PER_PORTION = "per portion"
    override val DISHES_KCAL_PER_PORTION = "kcal per portion"
    override val DISHES_NEW = "New dish"
    override val DISHES_EMPTY_ACTION = "Create a dish"
    override val DISHES_RENAME_A11Y = "Rename the dish"
    override val DISHES_SERVINGS_LABEL = "Makes"
    override fun dishesServings(count: Int) = "$count portion${if (count == 1) "" else "s"}"
    override val DISHES_INGREDIENTS_HEADER = "Ingredients"
    override val DISHES_ADD_INGREDIENT = "Add an ingredient"
    override val DISHES_CHOOSE_OTHER_MEAL = "Choose another meal"
    override val DISHES_DUPLICATE = "Duplicate"
    override fun dishesDuplicateName(name: String) = "$name (copy)"
    override val DISHES_DELETE = "Delete"
    override fun dishesDeleteConfirm(name: String) = "Delete “$name”?"
    override val DISHES_DELETE_BODY = "The dish is removed from this phone. Meals already logged do not change."
    override val ADD_SAVE_DISH = "Save the dish"
    override val DISHES_TO_CHECK = "Check this"

    override val DISH_FILE_MENU_A11Y = "My dishes options"
    override val DISH_MENU_A11Y = "Dish options"
    override val DISH_FILE_EXPORT = "Export my dishes"
    override val DISH_FILE_IMPORT = "Import dishes"
    override val DISH_FILE_NAME_TEMPLATE = "My dishes {date}.pndishes"
    override fun dishFileSummaryDishes(count: Int) = "$count dish${if (count == 1) "" else "es"}"
    override fun dishFileSummaryFavourites(count: Int) = "$count favorite${if (count == 1) "" else "s"}"
    override val DISH_FILE_ALREADY_HERE = "Already in your dishes"
    override val DISH_FILE_RECALCULATED = "Calories will be recalculated on import."
    override fun dishFileImportAction(count: Int) = "Import $count dish${if (count == 1) "" else "es"}"
    override val DISH_FILE_CANCEL = "Cancel"
    override fun dishFileImported(count: Int) = "$count dish${if (count == 1) "" else "es"} imported"
    override val DISH_FILE_ERROR_NEWER = "This file comes from a newer version of the app. Update the app to import it."
    override val DISH_FILE_ERROR_INVALID = "This file is not a readable dishes file."
    override val DISH_FILE_ERROR_EMPTY = "This file contains no dishes."
    override val DISH_FILE_LABEL_FALLBACK = "Food not found in the catalog, matched by its name: check it."

    override fun mealSlotAddTo(slot: MealSlot) = when (slot) {
        MealSlot.BREAKFAST -> "Add to breakfast"
        MealSlot.LUNCH -> "Add to lunch"
        MealSlot.SNACK -> "Add as a snack"
        MealSlot.DINNER -> "Add to dinner"
    }
    override fun mealSlotOptions(slot: MealSlot) = "${mealSlotName(slot)} options"
    override fun mealSlotDelete(slot: MealSlot) = "Delete ${mealSlotName(slot).lowercase()}"
    override fun mealSlotDeleteConfirm(slot: MealSlot) = "Delete ${mealSlotName(slot).lowercase()}?"
    override val SLOT_MENU_DELETE_BODY = "Every food logged at this meal will be removed from the journal."
    override val SLOT_MENU_DELETE_ACTION = "Delete"
    override val SLOT_MENU_CANCEL = "Cancel"
    override val JOURNAL_DAY_CALENDAR_A11Y = "Pick a date"
    override fun journalDayLoggedA11y(date: String) = "$date, meals logged"
    override fun journalDayMacroSummary(protein: String, carbs: String, fat: String) =
        "P\u00A0$protein\u00A0g · C\u00A0$carbs\u00A0g · F\u00A0$fat\u00A0g"
    override fun journalSlotPickerA11y(slot: MealSlot) = "Meal: ${mealSlotName(slot)}"
    override val JOURNAL_SLOT_PICKER_HINT = "Change meal"
    override val TODAY_NOT_LOGGED_YET = "Nothing logged yet"
    override val SLOT_FOOD_EDIT_A11Y = "Edit"
    override val SLOT_FOOD_DELETE = "Delete food"
    override fun slotFoodDeleted(food: String) = "“$food” deleted"
    override val SLOT_FOOD_UNDO = "Undo"
    override val SLOT_FOOD_COMPUTING = "calculating…"
    override val SLOT_FOOD_SAVED = "saved"
    override val SLOT_SAME_AS_YESTERDAY = "I ate the same as yesterday"
    override val SLOT_SAME_AS_YESTERDAY_LUNCH = "Same as yesterday lunch"
    override val SLOT_SAME_AS_LAST_NIGHT = "Same as last night"
    override fun slotFoodsAdded(count: Int) = if (count == 1) "1 food added" else "$count foods added"
    override val SLOT_FOOD_TO_COMPUTE = "to calculate"
    override fun slotFoodRetryOffline(seconds: Int) = "Offline · retrying in $seconds s"
    override fun slotFoodRetryUnreachable(seconds: Int) = "Server unreachable · retrying in $seconds s"
    override val SLOT_FOOD_RETRY_OFFLINE_A11Y = "Offline, retrying in less than 30 seconds"
    override val SLOT_FOOD_RETRY_UNREACHABLE_A11Y = "Server unreachable, retrying in less than 30 seconds"
    override fun slotFoodAdded(food: String) = "“$food” added"
    override fun slotTrayComputing(count: Int) = "+ $count calculating…"
    override fun slotTrayToCompute(count: Int) = "+ $count to calculate"
    override fun todayHeaderRemaining(kcal: String, consumed: String, target: String) =
        "$kcal\u00A0kcal left · $consumed / $target"
    override fun todayHeaderBeyond(kcal: String, consumed: String, target: String) =
        "$kcal\u00A0kcal over · $consumed / $target"
    override fun todayHeaderConsumed(kcal: String) = "$kcal\u00A0kcal today"
    override val TODAY_MEALS_HEADER = "Today’s meals"
    override val TODAY_SUMMARY_HEADER = "Day summary"
    override val DAY_CARD_RING_REMAINING = "left"
    override val DAY_CARD_RING_BEYOND = "over"
    override fun dayCardRingA11yRemaining(kcal: String, target: String) = "$kcal kcal left of $target"
    override fun dayCardRingA11yBeyond(kcal: String, target: String) = "$kcal kcal over the $target target"
    override val DAY_CARD_CONSUMED = "Eaten"
    override val DAY_CARD_CONSUMED_TODAY = "Eaten today"
    override val DAY_CARD_OPEN_DETAIL_A11Y = "Open the day detail"
    override val NUTRIENTS_SHOWN_TITLE = "Nutrients shown"
    override val NUTRIENTS_SHOWN_SUBTITLE = "Calories always stay at the top of the card."
    override val NUTRIENTS_SHOWN_RESET = "Default"
    override fun nutrientsShownChosen(count: Int) = "On Today · $count chosen"
    override val NUTRIENTS_SHOWN_CAP_BAND = "Beyond six: in the Day detail"
    override val NUTRIENTS_SHOWN_OTHERS = "Other nutrients"
    override fun nutrientsShownReorderA11y(nutrient: String) = "Move $nutrient"
    override val SATURATED_FAT_SHORT = "Sat. fat"

    override val JOURNAL_TITLE = "My journal"
    override val JOURNAL_EMPTY = "No meals logged yet"
    override val JOURNAL_ADD = "Add a meal"
    override val JOURNAL_DELETE = "Delete"
    override val JOURNAL_DELETE_TITLE = "Delete this meal?"
    override val JOURNAL_DELETE_BODY = "This cannot be undone."
    override val JOURNAL_PRIVACY =
        "Your meals are stored on this device. With a vault account, an encrypted copy is kept there too."
    override val JOURNAL_WAYS_TITLE = "Four ways to add a meal"
    override val JOURNAL_WAY_SEARCH = "Search"
    override val JOURNAL_WAY_SEARCH_DETAIL = "Type a food, or several at once."
    override val JOURNAL_WAY_VOICE = "Dictate"
    override val JOURNAL_WAY_VOICE_DETAIL = "Say what you ate; this goes through your vault."
    override val JOURNAL_WAY_PHOTO = "Photograph"
    override val JOURNAL_WAY_PHOTO_DETAIL = "Take a photo of your plate; this also goes through your vault."
    override val JOURNAL_WAY_BARCODE = "Scan a barcode"
    override val JOURNAL_WAY_BARCODE_DETAIL = "Point the camera at a packaged product’s code."

    override val MEASURED_BEFORE_LONG = "Before cooking"
    override val MEASURED_AFTER_LONG = "After cooking"
    override val WEIGHED_LABEL = "Weighed:"
    override val CHANGE_COOKING = "Change cooking method and weighed state"
    override fun weighedInline(whenPart: String) = "(weighed $whenPart cooking)"
    override fun measuredWhen(state: String) = if (state == "cooked") "after" else "before"

    override val ABOUT_TITLE = "About"
    override fun aboutVersion(version: String) = "Version $version"
    override fun feedbackCurrent(value: String) = "current: $value"
    override val ABOUT_PRIVACY_TITLE = "Privacy"
    override val ABOUT_PRIVACY_SUMMARY =
        "Your journal is stored on this device. A cloud vault account is optional (a username, no email): " +
            "it keeps an encrypted copy of your journal and is needed for voice and photo capture. " +
            "No ads, no trackers."
    override val ABOUT_PRIVACY_NETWORK =
        "A search sends the text you typed. An analysis sends the foods, quantities and cooking " +
            "methods. No identifier accompanies these requests."
    override val ABOUT_PRIVACY_VAULT =
        "A voice recording or a meal photo is sent for analysis. A photo is sent without its location " +
            "or other metadata. The recognition server keeps the recording or photo only until it is " +
            "processed, at most 48 hours. This phone keeps a copy until the result arrives, at most " +
            "7 days after sending. The result is delivered to your own vault, encrypted so that only " +
            "your devices can read it. The same goes for the encrypted copy of your journal, which the " +
            "vault server cannot read. Your passphrase never leaves this phone."
    override val ABOUT_PRIVACY_LINK = "Read the privacy policy"
    override val ABOUT_CONTACT_TITLE = "Contact us"
    override val ABOUT_CONTACT_BODY = "A question, or something that does not work as it should? Write to us."
    override val ABOUT_CONTACT_COPIED = "No mail app opened: the address is copied."
    override val ABOUT_SOURCES_TITLE = "Data sources"
    override val ABOUT_SOURCES_INTRO = "The values shown in this app come from open data."
    override val ABOUT_SOURCES = listOf(
        "**Ciqual**: [Anses, Ciqual French food composition table](https://ciqual.anses.fr), 2025.",
        "**McCance and Widdowson**: the [Composition of Foods Integrated Dataset](https://www.gov.uk/government/publications/composition-of-foods-integrated-dataset-cofid) (2021) " +
            "contains public sector information licensed under the [Open Government Licence v3.0](https://www.nationalarchives.gov.uk/doc/open-government-licence/version/3/).",
        "**USDA**: U.S. Department of Agriculture, Agricultural Research Service, [FoodData Central](https://fdc.nal.usda.gov), " +
            "and the USDA table of cooking yields. Public domain.",
        "**Open Food Facts**: packaged products, brands and barcodes. Contains information from " +
            "[Open Food Facts](https://world.openfoodfacts.org), which is made available here under the [Open Database License](https://opendatacommons.org/licenses/odbl/1-0/) " +
            "(ODbL). Product photos: Open Food Facts, under the " +
            "[Creative Commons Attribution-ShareAlike 3.0](https://creativecommons.org/licenses/by-sa/3.0/) licence (CC BY-SA).",
        "**EFSA**: dietary reference values behind the daily targets, from the European Food Safety " +
            "Authority (EFSA), [DRV Finder](https://multimedia.efsa.europa.eu/drvs/index.htm).",
    )
    override val ABOUT_SOURCES_NO_ENDORSEMENT = "None of these sources endorses Pocket Nutrition."
    override val ABOUT_LICENCE_TITLE = "Licence"
    override val ABOUT_LICENCE_BODY =
        "This app is free software, released under the [Mozilla Public License 2.0](https://www.mozilla.org/MPL/2.0/). " +
            "You may view, modify and redistribute its source code."
    override val ABOUT_SOURCE_LINK = "View the source code"
    override val ABOUT_LICENCE_SERVERS =
        "The servers it talks to are free software too, under the " +
            "[GNU Affero General Public License v3 or later](https://www.gnu.org/licenses/agpl-3.0.html): their source " +
            "code is at [github.com/pocket-nutrition](https://github.com/pocket-nutrition), and you can run your own."
    override val ABOUT_THIRD_PARTY_TITLE = "Third-party components"
    override val ABOUT_THIRD_PARTY_INTRO =
        "This app includes the components below. Their notices are reproduced as their licences ask."
    override fun aboutThirdParty(names: List<String>, including: String?, partOf: String?, licence: String) =
        joinNames(names, " and ") + (including?.let { " (including $it)" } ?: "") + (partOf?.let { " (in $it)" } ?: "") +
            " — $licence"
    override val ABOUT_APACHE_TEXT_LINK = "Read the Apache License 2.0"
    override val ABOUT_LAZYSODIUM_SOURCE =
        "**Lazysodium** is released under the [Mozilla Public License 2.0](https://www.mozilla.org/MPL/2.0/): its source " +
            "code is at [github.com/terl/lazysodium-android](https://github.com/terl/lazysodium-android)."
    override val ABOUT_WORDLIST_CREDIT =
        "**EFF Long Wordlist**: © Electronic Frontier Foundation, [eff.org/dice](https://www.eff.org/dice), under the " +
            "[Creative Commons Attribution 3.0 United States](https://creativecommons.org/licenses/by/3.0/us/) licence. It suggests passphrases; " +
            "the dice numbers are left out."
    override val ABOUT_NOTICES_TITLE = "Notices"
    override val ABOUT_CLOSE = "Close"

    override val SETTINGS_TITLE = "Settings"

    override val ABOUT_LANGUAGE_TITLE = "Language"
    override val ABOUT_LANGUAGE_AUTO = "Automatic"
    override val ABOUT_LANGUAGE_FR = "Français"
    override val ABOUT_LANGUAGE_EN = "English"

    override val VAULT_TITLE = "Cloud vault"
    override val SERVERS_TITLE = "Servers"
    override val SERVERS_SUMMARY_OFFICIAL = "You’re using Pocket Nutrition’s official servers."
    override val SERVERS_SUMMARY_CUSTOM = "You’re using at least one custom server."
    override val SERVERS_SUMMARY_WHAT =
        "They power food search, photo and voice recognition, and the encrypted backup of your journal."
    override val SERVERS_NUTRITION_TITLE = "Nutrition data"
    override val SERVERS_NUTRITION_SUBTITLE = "Food search and nutritional values"
    override val SERVERS_NUTRITION_BODY =
        "Used to search for foods, read barcodes and work out the nutritional values of your meals. This server " +
            "never receives your photos or your voice."
    override val SERVERS_RECOGNITION_TITLE = "Photo and voice recognition"
    override val SERVERS_RECOGNITION_SUBTITLE = "Analyzes the foods in your photos or in an audio recording"
    override val SERVERS_VAULT_SUBTITLE = "Encrypted copy of your journal, across your devices"
    override val SERVERS_STATUS_OFFICIAL = "Official"
    override val SERVERS_STATUS_CUSTOM = "Custom"
    override val SERVERS_STATUS_VAULT_OFF = "Off"
    override val SERVERS_STATUS_VAULT_ON = "On"
    override val SERVERS_STATUS_VAULT_LOCKED = "Locked"
    override val SERVERS_ACTIVATE_VAULT = "Turn on the vault"
    override val SERVERS_HOW_TITLE = "How it works"
    override val SERVERS_HOW_STEP1 =
        "Your meal photos and audio recordings are sent to the recognition server, which analyzes the foods in them."
    override val SERVERS_HOW_STEP2 =
        "They stay on the phone until the result has been received (7 days at most), then they are deleted."
    override val SERVERS_HOW_STEP3 =
        "The result is placed in your vault, encrypted so that only your devices can read it."
    override val SERVERS_OTHER_SERVER = "Use another server"
    override val SERVERS_OTHER_SERVER_HINT = "Address and API key of another server"
    override val SERVERS_OTHER_SERVER_HINT_NUTRITION = "Address of another server"
    override val SERVERS_OWN_SERVER_TRUST_HINT =
        "Only use a server you trust: your photos and recordings are sent to it."
    override val SERVERS_ADDRESS_LABEL = "Server address"
    override val SERVERS_API_KEY_LABEL = "API key, if needed"
    override val SERVERS_KEY_KEEP_HINT = "Key saved — leave empty to keep it"
    override val SERVERS_SAVE = "Save"
    override val SERVERS_USE_ADDRESS = "Use this address"
    override val SERVERS_BACK_TO_OFFICIAL = "Back to official server"
    override val SERVERS_ADDRESS_INVALID = "Invalid address. Use a full https:// URL, for example https://example.org"
    override val SERVERS_ADDRESS_INVALID_NUTRITION = "Invalid address. Use a full URL, for example https://example.org"
    override val SERVERS_KEY_SAVE_FAILED = "Could not store the key securely on this device."
    override fun serversCardFrom(server: String) = "Provided by $server"

    override val SEARCH_PLACEHOLDER = "Search for a food…"
    override val SEARCH_NO_RESULTS = "No results"
    override val SEARCH_PRODUCT_BADGE = "Product"
    override val SEARCH_RECIPE_PREFIX = "Recipe: %s"
    override val SEARCH_RECIPE_COMPONENT_COUNT = "%d ingredients"
    override val SEARCH_SECTION_RECIPES = "Recipes"
    override val SEARCH_SECTION_INGREDIENTS = "Ingredients"
    override val SEARCH_SECTION_PRODUCTS = "Branded products"
    override val SEARCH_CANCEL = "Cancel"

    override val MEAL_EMPTY = "Search for a food above to get started"
    override val MEAL_QUANTITY = "Quantity"
    override val MEAL_COOKING = "Cooking"
    override val MEAL_REMOVE = "Remove"
    override val ROW_CONFIRM = "OK"
    override val ROW_CONFIRM_A11Y = "OK, close the food"
    override val ROW_EXPANDED = "Expanded"
    override val ROW_COLLAPSED = "Collapsed"
    override val PORTION_DECREASE_A11Y = "Decrease the quantity"
    override val PORTION_INCREASE_A11Y = "Increase the quantity"

    override fun mealSlotName(slot: MealSlot) = when (slot) {
        MealSlot.BREAKFAST -> "Breakfast"
        MealSlot.LUNCH -> "Lunch"
        MealSlot.DINNER -> "Dinner"
        MealSlot.SNACK -> "Snack"
    }
    override fun recentsTitle(slot: MealSlot) = when (slot) {
        MealSlot.BREAKFAST -> "Often at breakfast"
        MealSlot.LUNCH -> "Often at lunch"
        MealSlot.DINNER -> "Often at dinner"
        MealSlot.SNACK -> "Often as a snack"
    }
    override fun recentDetail(quantity: Double, portionUnit: String?, method: String) =
        recentQuantityText(quantity, portionUnit) + (if (method.isEmpty() || method == "raw") "" else " · ${cookingMethod(method).lowercase()}")
    override val SAVE_AS_DISH = "Save as dish"
    override val DISH_NAME_FIELD = "Dish name"
    override fun dishServings(count: Int) = "Makes $count portion${if (count == 1) "" else "s"}"
    override val DISH_SAVE = "Save"
    override fun dishPartsUnit(servings: Int) = if (servings > 1) "of $servings portions" else "×"
    override val FAVOURITE_ADD = "Add to favorites"
    override val FAVOURITE_REMOVE = "Remove from favorites"
    override val DELETE_DISH = "Delete dish"
    override fun quickAddRow(kcal: Int) = "Add $kcal kcal"
    override val QUICK_ADD_NOTE = "Entered manually"
    override val UNRECOGNISED_NOTE = "Data unavailable for this food."
    override fun unrecognisedLabel(label: String) = "$label · $UNRECOGNISED_NOTE"
    override val RESULTS_TOTAL_UNKNOWN = "— kcal"

    override val ADD_TILE_BARCODE = "Barcode"
    override val ADD_TILE_PHOTO = "Photo"
    override val ADD_TILE_DICTATE = "Dictate"
    override val ADD_VAULT_LINE = "Photo and dictation go through your vault."
    override val ADD_VAULT_ACTIVATE = "Turn on"
    override val ADD_LOCKED_A11Y = "Needs the vault"
    override val ADD_TAB_RECENTS = "Recent"
    override val ADD_TAB_FAVOURITES = "Favorites"
    override val ADD_TAB_DISHES = "My dishes"
    override val ADD_PILL_ALL = "All"
    override val ADD_PILL_DISHES = "My dishes"
    override val ADD_PILL_FOODS = "Foods"
    override val ADD_PILL_PRODUCTS = "Store-bought"
    override fun addSeeAllProducts(count: Int) = "See all $count products"
    override fun addPillA11y(filter: String, count: Int) = "$filter, $count result${if (count == 1) "" else "s"}"
    override val ADD_SECTION_ON_PHONE = "On this phone"
    override val ADD_SECTION_CATALOGUE = "Catalog"
    override val ADD_YOUR_PORTION = "your portion"
    override fun addA11y(name: String) = "Add $name"
    override fun addedA11y(name: String) = "$name added"
    override val ADD_FAVOURITES_EMPTY = "Tap \u2605 on a food to find it here."
    override val ADD_MENU_QUICK_ADD = "Quick add"
    override val ADD_QUICK_ADD_FIELD = "Energy (kcal)"
    override val ADD_CLEAR_SEARCH_A11Y = "Clear the search"
    override val MEAL_MENU_A11Y = "Meal options"
    override val ADD_CLOSE = "Close"
    override val ADD_DONE = "Done"
    override val ADD_LAST_ADDED = "Last added"
    override val DISH_DISCARD_TITLE = "Discard this dish?"
    override val DISH_DISCARD_BODY = "The foods you added will not be saved."
    override val DISH_DISCARD_CONFIRM = "Discard"
    override val DISH_DISCARD_KEEP = "Keep editing"
    override fun addTraySummary(slot: MealSlot, count: Int) = "${mealSlotName(slot)} · ${addTrayFoods(count)}"
    override fun addTrayFoods(count: Int) = "$count food${if (count == 1) "" else "s"}"
    override val ADD_TRAY_EXPAND_A11Y = "Show the meal"
    override val ADD_TRAY_COLLAPSE = "Collapse"
    override val ADD_MEAL_TOTAL = "Meal total"
    override fun recentsYesterday(slot: MealSlot) = when (slot) {
        MealSlot.BREAKFAST -> "Yesterday at breakfast"
        MealSlot.LUNCH -> "Yesterday at lunch"
        MealSlot.DINNER -> "Yesterday at dinner"
        MealSlot.SNACK -> "Yesterday as a snack"
    }
    override fun trayTitle(slot: MealSlot) = when (slot) {
        MealSlot.BREAKFAST -> "My breakfast"
        MealSlot.LUNCH -> "My lunch"
        MealSlot.DINNER -> "My dinner"
        MealSlot.SNACK -> "My snack"
    }

    override fun cookingMethod(id: String) = when (id) {
        "raw" -> "Raw"
        "boiled" -> "Boiled"
        "steamed" -> "Steamed"
        "grilled" -> "Grilled"
        "roasted" -> "Roasted"
        "fried" -> "Fried"
        else -> "cooked (generic)"
    }

    override val NUTRIENT_ENERGY = "Energy"
    override val NUTRIENT_PROTEIN_ABBR = "P"
    override val NUTRIENT_CARBS_ABBR = "C"
    override val NUTRIENT_FAT_ABBR = "F"

    override val RESULTS_TOTAL = "Meal total"

    override val SCAN_BUTTON_A11Y = "Scan a barcode"
    override val SCAN_EXPLAIN_TITLE = "Scan a product"
    override val SCAN_EXPLAIN_BODY =
        "Pocket Nutrition needs camera access to scan a product's barcode and look up its " +
            "nutritional values. No photo is saved."
    override val SCAN_EXPLAIN_CONTINUE = "Continue"
    override val SCAN_EXPLAIN_CANCEL = "Not now"
    override val SCAN_SETTINGS_TITLE = "Allow camera access"
    override val SCAN_SETTINGS_BODY = "Camera access was denied. Open Settings to allow it."
    override val SCAN_SETTINGS_OPEN = "Open settings"
    override val SCAN_SETTINGS_CANCEL = "Cancel"
    override val SCAN_LOOKING_UP = "Looking up product…"
    override val SCAN_NOT_FOUND_TITLE = "Product not found"
    override val SCAN_NOT_FOUND =
        "This barcode is not in our database yet. Search for its ingredients by name; you can then save " +
            "the meal as a dish to reuse it."
    override val SCAN_REPORT = "Report this product"
    override val SCAN_REPORT_SENT = "Thanks, reported"
    override val SCAN_CLOSE = "Close"
    override val SCAN_ERROR_TITLE = "Scan failed"
    override val SCAN_UNAVAILABLE_TITLE = "Scan unavailable"
    override val SCAN_UNAVAILABLE = "Barcode scanning is not available on this device."

    override val FEEDBACK_TITLE = "Report an inaccuracy"
    override val FEEDBACK_INTRO = "Choose a category, then the specific error."
    override val FEEDBACK_REFERENCE_WEIGHT = "Reference weight"
    override val FEEDBACK_DISPLAY_UNIT = "Display unit"
    override val FEEDBACK_UNITS = "Units"
    override val FEEDBACK_COMMENT = "Comment (optional)"
    override val FEEDBACK_ADD = "Add"
    override val FEEDBACK_REMOVE_CORRECTION = "Remove this correction"
    override val FEEDBACK_SUBMIT = "Submit the report"
    override val FEEDBACK_SUBMITTING = "Sending…"
    override val FEEDBACK_SUCCESS = "Thanks, your report has been sent to the team."
    override val FEEDBACK_FAILURE = "Could not send right now. Try again later."
    override val FEEDBACK_CLOSE = "Close"
    override val FEEDBACK_REPORT = "Report"
    override val FEEDBACK_REPORT_A11Y = "Report an inaccuracy"

    override fun yieldHint(display: String, heavier: Boolean) =
        "This food weighs ${display}x ${if (heavier) "heavier" else "lighter"} once cooked"

    override val RECOGNITION_NOTICE_TITLE = "Photo and voice recognition"
    override val RECOGNITION_CLOSED_BODY =
        "Photo and voice recognition is not open yet. You can use your own server in Settings\u00A0› Servers\u00A0› Photo " +
            "and voice recognition."
    override val RECOGNITION_SERVER_ABOUT_TITLE = "About this server"
    override val RECOGNITION_SERVER_PRIVACY_POLICY = "Privacy policy"
    override fun recognitionServerVersion(version: String) = "Version $version"
    override fun serverNoticeFrom(server: String) = "Message from $server"
    override val SERVER_NOTICE_READ_MORE = "Read more"
    override val SERVER_NOTICE_SHOW_LESS = "Show less"
    override val SERVER_NOTICE_DISMISS = "Got it"
    override val SERVER_NOTICE_LEARN_MORE = "Learn more"
    override val OPEN_LINK_TITLE = "Open a web page?"
    override fun openLinkBody(server: String) = "This link comes from the server $server and opens in your browser:"
    override val OPEN_LINK_CANCEL = "Cancel"
    override val OPEN_LINK_OPEN = "Open"
    override val SERVERS_SAVED = "Saved."
    override val VOICE_KEY_INVALID = "Invalid key: visible ASCII characters only, no spaces or line breaks."
    override val VOICE_DELETE_TITLE = "Delete this capture?"
    override fun voiceDeleteBody(hasAudio: Boolean, ready: Boolean) = when {
        ready -> "The result will be removed from this phone. This cannot be undone."
        hasAudio -> "The recording may not have been analysed yet: it will be removed from this phone. This cannot be undone."
        else -> "This cannot be undone."
    }
    override val VOICE_DELETE_CONFIRM = "Delete"
    override val VOICE_CANCEL = "Cancel"
    override val VOICE_SEND_NOW = "Send now"
    override val VOICE_RESEND = "Send again"
    override val VOICE_OPEN = "Open"
    override val VOICE_PENDING = "Waiting to send"
    override fun voiceProcessing(lastStatus: String?) = when (lastStatus) {
        "transcribing" -> "Transcribing…"
        "extracting" -> "Finding foods…"
        else -> "Will be processed soon"
    }
    override fun voiceReady(itemCount: Int) = "Ready — $itemCount item${if (itemCount == 1) "" else "s"}"
    override fun voiceIssue(issue: EntryIssue, serverMessage: String?, audioKept: Boolean) = when (issue) {
        EntryIssue.OFFLINE -> "Waiting to send — offline"
        EntryIssue.SERVER_ERROR -> "Waiting to send — the server is not responding properly"
        EntryIssue.UNAUTHORIZED -> "API key refused"
        EntryIssue.TOO_LARGE -> "Recording too large for the server"
        EntryIssue.UNSUPPORTED -> "Audio format refused by the server"
        EntryIssue.REJECTED -> "Upload refused by the server — check the server address"
        EntryIssue.REDIRECTED -> "The server redirected the request — check the server address"
        EntryIssue.SECURE_CONNECTION -> "Secure connection failed — check the server address and certificate"
        EntryIssue.EXPIRED ->
            if (audioKept) "Expired — the recording is still on your phone"
            else "The recording is no longer available, so it cannot be sent again."
        EntryIssue.GONE ->
            if (audioKept) "Result not found on the server — the recording is still on your phone"
            else "The recording is no longer available, so it cannot be sent again."
        EntryIssue.FAILED ->
            (serverMessage ?: "Processing failed") + if (audioKept) " — the recording is still on your phone" else ""
        EntryIssue.AUDIO_LOST -> "The recording is no longer available, so it cannot be sent again."
        EntryIssue.VAULT_REQUIRED -> "Waiting — log in to the cloud vault in Settings to send it"
        EntryIssue.NOT_ALLOWED -> RECOGNITION_CLOSED_BODY
    }
    override val VOICE_ERR_TOO_SHORT = "Recording too short."
    override val VOICE_ERR_RECORDER = "Could not start recording."
    override val MIC_EXPLAIN_TITLE = "Microphone access"
    override val MIC_EXPLAIN_BODY =
        "Pocket Nutrition records a few seconds of your voice to describe a meal. The recording is sent to " +
            "your recognition server and stays on the phone until the result has been received " +
            "(7 days at most), then it is deleted."
    override val MIC_EXPLAIN_CONTINUE = "Continue"
    override val MIC_EXPLAIN_CANCEL = "Cancel"
    override val MIC_SETTINGS_TITLE = "Microphone is off"
    override val MIC_SETTINGS_BODY =
        "Microphone access is denied. Allow it in the app's settings to record a meal."
    override val MIC_SETTINGS_OPEN = "Open settings"
    override val MIC_SETTINGS_CANCEL = "Cancel"
    override val VOICE_REVIEW_TITLE = "Review"
    override val VOICE_TRANSCRIPT = "What was heard"
    override val PHOTO_START = "Photograph a meal"
    override val PHOTO_EXPLAINER_TITLE = "Meal photo"
    override val PHOTO_EXPLAINER_BODY =
        "Pocket Nutrition sends the photo of your meal to your recognition server, which finds the foods in " +
            "it. The photo is sent without its location or other metadata, and stays on the phone until the " +
            "result has been received (7 days at most), then it is deleted."
    override fun dictationPanelTitle(slot: String) = "Dictation · $slot"
    override val DICTATION_HINT = "Say the foods, the amounts and how they were cooked."
    override val DICTATION_HINT_LIMIT = "At 60 s, the recording stops and is sent."
    override fun dictationSeconds(seconds: Int) = "$seconds s"
    override fun dictationOfLimit(limit: Int) = "of $limit s"
    override fun dictationRemaining(seconds: Int) = "$seconds s left"
    // English: the singular at exactly 1.
    override fun dictationTimeA11y(seconds: Int, limit: Int) =
        if (seconds == 1) "$seconds second of $limit" else "$seconds seconds of $limit"
    override fun dictationRemainingA11y(seconds: Int) = "$seconds seconds left"
    override val DICTATION_SEND = "Stop and send"
    override val DICTATION_ERASE = "Erase"
    override val DICTATION_ERASE_A11Y = "Erase the dictation"
    override val DICTATION_ERASE_CONFIRM_TITLE = "Erase the dictation?"
    override val DICTATION_ERASE_CONFIRM_BODY = "What you have said so far will not be sent."
    override val DICTATION_ERASE_KEEP = "Keep recording"
    override val DICTATION_SENT = "Dictation sent"
    override val DICTATION_ERASED = "Dictation erased"
    override val DICTATION_ANALYZING = "Analysing your meal…"
    override val DICTATION_ANALYZING_DETAIL =
        "This may take a while. You can keep going or leave: the result will wait for you in your journal."
    override val DICTATION_SAVED_OFFLINE = "Saved. It will be sent as soon as you are back online."
    override val DICTATION_FAILED = "Your meal could not be analysed."
    override val DICTATION_NOTHING = "Nothing could be added."
    override val DICTATION_REVIEW = "Review"
    override fun dictationSkipped(added: Int, names: String) = "Added $added. Could not add: $names."
    override val VOICE_DISMISS = "Dismiss"
    override fun journalCaptureTitle(isPhoto: Boolean, stage: CaptureRowStage, time: String): String {
        val kind = if (isPhoto) "Photo" else "Dictation"
        return when (stage) {
            CaptureRowStage.ANALYSING -> "$kind being analysed\u00A0·\u00A0$time"
            CaptureRowStage.ANALYSED -> "$kind analysed\u00A0·\u00A0$time"
            CaptureRowStage.FAILED -> "$kind not analysed\u00A0·\u00A0$time"
        }
    }
    override val PHOTO_TAKE = "Take a photo"
    override val PHOTO_CHOOSE = "Choose from library"
    override val PHOTO_DESCRIPTION = "What was seen"
    override val PHOTO_ERR_SAVE = "The photo could not be saved."
    override val PHOTO_ERR_CAMERA = "No camera app is available."
    override val PHOTO_CAMERA_DENIED_TITLE = "Camera access is off"
    override val PHOTO_CAMERA_DENIED_BODY =
        "Allow camera access for Pocket Nutrition in the app's settings to photograph a meal. You can still " +
            "choose a photo from your library."
    override val VOICE_SKIP_ITEM = "Skip this item"
    override val VOICE_ADD_TO_MEAL = "Add to meal"
    override val VOICE_NO_ITEMS = "No food recognised."
    override val VOICE_NO_CANDIDATES = "No food suggested"
    override val VOICE_BACK = "Back"
    override val VOICE_IMPORTING = "Looking up foods…"
    override val VOICE_SKIPPED_HEADING = "Skipped items"
    override fun voiceSkipped(rawText: String, reason: SkipReason) = "\u201c$rawText\u201d: " + when (reason) {
        SkipReason.NO_CANDIDATE -> "no food suggested"
        SkipReason.NOT_FOUND -> "food not found in the catalogue"
        SkipReason.NOT_BUILDABLE -> "not enough data (weight or cooking method unknown)"
    }
    override val VOICE_CONTINUE = "Continue"
    override val VOICE_NOTHING_ADDED = "Nothing could be added."

    override fun error(message: String) = "Error: $message"
    override fun apiError(failure: ApiException) = when (failure) {
        ApiException.Offline -> "no internet connection"
        ApiException.TimedOut -> "the server is not responding"
        ApiException.Unreachable -> "the server cannot be reached"
        is ApiException.BadStatus -> "the server returned status ${failure.code}"
        ApiException.Malformed -> "unreadable response from the server"
    }
    override val RETRY = "Retry"
}
