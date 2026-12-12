// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.pocketnutrition.api.ApiException
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.recognition.EntryIssue
import org.pocketnutrition.recognition.SkipReason

/**
 * Copy for the app, in whichever language is currently active.
 *
 * WHERE THESE COME FROM
 * Every requirement here is transcribed **verbatim** from `contract/data/strings/fr.json`'s `fr` and
 * `en` values — the copy deck all three clients share — and carries the contract key it came from. A
 * few entries are marked "client-authored": no sandbox equivalent exists to transcribe from, so both
 * languages were written directly in this file, candidates for upstreaming into the deck's `app`
 * scope in a future `CONTRACTS_VERSION` bump — the same path the whole `about.*` group once took.
 *
 * TWO IMPLEMENTATIONS, ONE INTERFACE, NOT TWO LOOSE OBJECTS
 * Before contract 2.0.0 this was a single `object Fr` of `const val`s — correct while there was only
 * one language. Splitting into [FrStrings]/[EnStrings] behind this interface keeps every property a
 * compile-time-checked member (a typo is still a build error, the property this design always had
 * over a runtime map lookup) while adding something the old object could not: the compiler now
 * *enforces* that [EnStrings] has every member [FrStrings] has. Call sites read `Strings.active.X`,
 * which re-resolves to the active language on every read — see [Strings] below. Member names keep
 * their original SCREAMING_SNAKE_CASE casing rather than being renamed to camelCase: they are no
 * longer `const val` (an interface member can't be), but renaming ~90 call sites for casing alone,
 * on top of the `Fr.` -> `Strings.active.` rename every one of them already needs, was not worth it.
 */
interface AppStrings {

    val BRAND: String

    // ── Tabs ─────────────────────────────────────────────────────────────────
    // contract: tabs.* (2.10.0). The navigation bar's four labels, which TalkBack also reads. The last
    // one is the deck's `platforms.android` value, "Paramètres"; iOS keeps "Réglages".
    val TAB_TODAY: String
    val TAB_JOURNAL: String
    val TAB_DISHES: String
    val TAB_SETTINGS: String
    /** contract: today.title — the Aujourd'hui tab's title. */
    val TODAY_TITLE: String
    /** contract: today.add — the extended FAB on Aujourd'hui and Journal. */
    val TODAY_ADD: String
    /** contract: dishes.emptyTitle — Mes plats with no dish saved yet. */
    val DISHES_EMPTY_TITLE: String

    // ── Mes plats ────────────────────────────────────────────────────────────
    // contract: dishes.* (2.10.0), addScreen.saveDish. The Mes plats tab of the meal-logging rework (topic 4,
    // step 6): the list, the detail editor and dish mode in the add screen. Same names and words as iOS
    // `Strings.swift` "Mes plats".
    val DISHES_TITLE: String
    val DISHES_FILTER_PLACEHOLDER: String
    /** contract: dishes.ingredients — "5 ingrédients", the second line of a dish row. */
    fun dishesIngredients(count: Int): String
    /** contract: dishes.perPortion — "la portion", under a row's kcal. */
    val DISHES_PER_PORTION: String
    /** contract: dishes.kcalPerPortion — "kcal la portion", after the detail's figure. */
    val DISHES_KCAL_PER_PORTION: String
    /** contract: dishes.new — the extended FAB on Mes plats, and dish mode's title for a new dish. */
    val DISHES_NEW: String
    val DISHES_EMPTY_ACTION: String
    val DISHES_RENAME_A11Y: String
    val DISHES_SERVINGS_LABEL: String
    /** contract: dishes.servings — the servings stepper's value, "1 portion". */
    fun dishesServings(count: Int): String
    val DISHES_INGREDIENTS_HEADER: String
    val DISHES_ADD_INGREDIENT: String
    val DISHES_CHOOSE_OTHER_MEAL: String
    val DISHES_DUPLICATE: String
    fun dishesDuplicateName(name: String): String
    val DISHES_DELETE: String
    fun dishesDeleteConfirm(name: String): String
    val DISHES_DELETE_BODY: String
    /** contract: addScreen.saveDish — the tray's button in dish mode. */
    val ADD_SAVE_DISH: String
    /** contract: dishes.toCheck — the badge on a dish food imported by its label only. */
    val DISHES_TO_CHECK: String

    // ── Shared dish file ─────────────────────────────────────────────────────
    // contract: dishFile.* (2.10.0), meal-logging step 7. The Mes plats ⋮ menu, the import sheet and its
    // refusals. Same names and words as iOS `Strings.swift` "Shared dish file".
    /** Client-authored: the Mes plats ⋮ button, "Options de mes plats", as on iOS. */
    val DISH_FILE_MENU_A11Y: String
    /** Client-authored: the dish screen's ⋮, "Options du plat" (it read "Options du repas"), as on iOS. */
    val DISH_MENU_A11Y: String
    val DISH_FILE_EXPORT: String
    /** Also the import sheet's title and the refusal dialog's. */
    val DISH_FILE_IMPORT: String
    /** contract: dishFile.fileName — "Mes plats {date}.pndishes", {date} as YYYY-MM-DD. */
    val DISH_FILE_NAME_TEMPLATE: String
    fun dishFileSummaryDishes(count: Int): String
    fun dishFileSummaryFavourites(count: Int): String
    val DISH_FILE_ALREADY_HERE: String
    val DISH_FILE_RECALCULATED: String
    fun dishFileImportAction(count: Int): String
    val DISH_FILE_CANCEL: String
    fun dishFileImported(count: Int): String
    val DISH_FILE_ERROR_NEWER: String
    val DISH_FILE_ERROR_INVALID: String
    val DISH_FILE_ERROR_EMPTY: String
    val DISH_FILE_LABEL_FALLBACK: String

    // ── Journal, one day at a time ───────────────────────────────────────────
    // contract: journalDay.*, mealSlots.*, slotMenu.* (2.10.0), today.notLoggedYet. The Journal tab of the
    // meal-logging rework (topic 2), as on iOS. Each slot phrase is written out per slot, since the French
    // article changes with the slot.

    /** contract: mealSlots.addTo — the slot header's "+". */
    fun mealSlotAddTo(slot: MealSlot): String
    /** contract: mealSlots.options — the slot menu button (⋮). */
    fun mealSlotOptions(slot: MealSlot): String
    /** contract: mealSlots.delete — the slot menu's destructive item. */
    fun mealSlotDelete(slot: MealSlot): String
    /** contract: mealSlots.deleteConfirm — the title of its confirmation. */
    fun mealSlotDeleteConfirm(slot: MealSlot): String
    /** contract: slotMenu.deleteBody / deleteAction / cancel. */
    val SLOT_MENU_DELETE_BODY: String
    val SLOT_MENU_DELETE_ACTION: String
    val SLOT_MENU_CANCEL: String
    /** contract: journalDay.calendarA11y — the calendar button beside the week strip. */
    val JOURNAL_DAY_CALENDAR_A11Y: String
    /** contract: journalDay.loggedDayA11y — a week-strip day with a dot; [date] in the long date format. */
    fun journalDayLoggedA11y(date: String): String
    /** contract: journalDay.macroSummary — whole grams, already formatted. */
    fun journalDayMacroSummary(protein: String, carbs: String, fat: String): String
    /** contract: journalDay.slotPickerA11y / slotPickerHint — the "Déjeuner ⌄" control heading the add screen. */
    fun journalSlotPickerA11y(slot: MealSlot): String
    val JOURNAL_SLOT_PICKER_HINT: String
    /** contract: today.notLoggedYet — an empty slot: never "0 kcal". */
    val TODAY_NOT_LOGGED_YET: String

    // contract: slotFoods.* (2.12.0). A slot on Aujourd'hui and in the Journal is one list of
    // foods: a food's sheet, its swipe delete with "Annuler", and what an empty slot offers from yesterday.

    /** contract: slotFoods.editA11y — TalkBack action on a food row: opens its sheet. */
    val SLOT_FOOD_EDIT_A11Y: String
    /** contract: slotFoods.deleteFood — the food sheet's destructive text button. */
    val SLOT_FOOD_DELETE: String
    /** contract: slotFoods.deleted — the undo snackbar after a food is deleted. */
    fun slotFoodDeleted(food: String): String
    /** contract: slotFoods.undo — the snackbars' action. */
    val SLOT_FOOD_UNDO: String
    /** contract: slotFoods.computing — after the sheet's P/G/L line while the server answers. */
    val SLOT_FOOD_COMPUTING: String
    /** contract: slotFoods.saved — the same place once the answer is written. */
    val SLOT_FOOD_SAVED: String
    /** contract: slotFoods.sameAsYesterday — an empty Petit-déjeuner or En-cas on Aujourd'hui. */
    val SLOT_SAME_AS_YESTERDAY: String
    /**
     * contract: slotFoods.sameAsYesterdayLunch / sameAsLastNight (2.19.0) — the two lines of an empty Déjeuner or
     * Dîner on Aujourd'hui, copying yesterday's Déjeuner or yesterday's Dîner.
     */
    val SLOT_SAME_AS_YESTERDAY_LUNCH: String
    val SLOT_SAME_AS_LAST_NIGHT: String
    /**
     * contract: slotFoods.added.one / many — the undo snackbar after that copy and after a dish is added from its
     * detail; on the add screen, the strip's first line when several foods were added at once.
     */
    fun slotFoodsAdded(count: Int): String

    // contract: slotFoods.* (2.13.0). Every food is saved at once as its own record; one whose
    // figures are still to come from POST /nutrition says so.

    /** contract: slotFoods.toCompute — a food saved offline: in place of its kcal, after a cloud icon. */
    val SLOT_FOOD_TO_COMPUTE: String

    // contract: slotFoods.retry* (2.17.0). The one line under a slot holding a food to compute, in its
    // sheet and in the add screen's strip: why it waits and when the next attempt comes, with "Réessayer".

    /** contract: slotFoods.retryOffline — the last request found no connection; [seconds] counts down from 30. */
    fun slotFoodRetryOffline(seconds: Int): String
    /** contract: slotFoods.retryUnreachable — online, but the server did not answer. */
    fun slotFoodRetryUnreachable(seconds: Int): String
    /** contract: slotFoods.retryOfflineA11y — TalkBack's static label of [slotFoodRetryOffline]. */
    val SLOT_FOOD_RETRY_OFFLINE_A11Y: String
    /** contract: slotFoods.retryUnreachableA11y — TalkBack's static label of [slotFoodRetryUnreachable]. */
    val SLOT_FOOD_RETRY_UNREACHABLE_A11Y: String
    /**
     * contract: slotFoods.addedFood — the undo snackbar after one food is added outside the add screen (a dish of
     * one food from its detail); the add screen shows its strip instead.
     */
    fun slotFoodAdded(food: String): String
    /** contract: slotFoods.trayComputing — after the add screen's slot total, foods the server is computing. */
    fun slotTrayComputing(count: Int): String
    /** contract: slotFoods.trayToCompute — the same place, foods saved offline. */
    fun slotTrayToCompute(count: Int): String

    // contract: today.*, dayCard.* (2.10.0). Aujourd'hui in topic 1d's order: the date, one line with the day's
    // key figure, the four slot rows, then "Bilan du jour". Every number in these is already formatted with
    // formatGroupedNumber; the nutrient line texts and "Voir les N autres" come whole from core (nutrientLine,
    // cardLines), which the vectors pin. As iOS.

    /** contract: today.headerRemaining — "885 kcal restantes · 1 215 / 2 100". */
    fun todayHeaderRemaining(kcal: String, consumed: String, target: String): String
    /** contract: today.headerBeyond — "120 kcal au-delà · 2 220 / 2 100". */
    fun todayHeaderBeyond(kcal: String, consumed: String, target: String): String
    /** contract: today.headerConsumed — "1 215 kcal aujourd’hui", targets off. */
    fun todayHeaderConsumed(kcal: String): String
    /** contract: today.mealsHeader / summaryHeader — the two section labels. */
    val TODAY_MEALS_HEADER: String
    val TODAY_SUMMARY_HEADER: String
    /** contract: dayCard.ringRemaining / ringBeyond — the word under the ring's figure. */
    val DAY_CARD_RING_REMAINING: String
    val DAY_CARD_RING_BEYOND: String
    /** contract: dayCard.ringA11yRemaining / ringA11yBeyond. */
    fun dayCardRingA11yRemaining(kcal: String, target: String): String
    fun dayCardRingA11yBeyond(kcal: String, target: String): String
    /** contract: dayCard.consumed / consumedToday. */
    val DAY_CARD_CONSUMED: String
    val DAY_CARD_CONSUMED_TODAY: String
    /** contract: dayCard.openDetailA11y — the card, which opens Détail du jour. */
    val DAY_CARD_OPEN_DETAIL_A11Y: String

    // ── Nutriments affichés ──────────────────────────────────────────────────
    // contract: nutrientsShown.* (2.10.0). Paramètres → Nutriments affichés (topic 1b, decision 11): tick and
    // reorder the nutrients the day card shows. With daily targets on, this list is the targets' watch list.
    /** contract: nutrientsShown.title — the screen title and the Paramètres row that opens it. */
    val NUTRIENTS_SHOWN_TITLE: String
    /** contract: nutrientsShown.subtitle — kcal is not in the list. */
    val NUTRIENTS_SHOWN_SUBTITLE: String
    /** contract: nutrientsShown.reset — back to the three macros. */
    val NUTRIENTS_SHOWN_RESET: String
    /** contract: nutrientsShown.sectionChosen — fr `one` at 0 and 1, en `one` at exactly 1. */
    fun nutrientsShownChosen(count: Int): String
    /** contract: nutrientsShown.capBand — after the sixth ticked row. */
    val NUTRIENTS_SHOWN_CAP_BAND: String
    /** contract: nutrientsShown.others — the unticked list. */
    val NUTRIENTS_SHOWN_OTHERS: String
    /** contract: nutrientsShown.reorderA11y — what TalkBack calls a ticked row's pair of arrows. */
    fun nutrientsShownReorderA11y(nutrient: String): String
    /** contract: nutrients.saturatedFatShort — on the day card's lines and in Nutriments affichés. */
    val SATURATED_FAT_SHORT: String
    /**
     * A food row's second line: "130 g · rôti". Client-composed from the quantity, its unit and
     * [cookingMethod], lower-cased; raw or no method shows the weight alone. As iOS `journalFoodDetail`.
     */
    fun journalFoodDetail(quantity: Int, unit: String, method: String): String =
        "$quantity $unit" + if (method.isEmpty() || method == "raw") "" else " · ${cookingMethod(method).lowercase()}"

    // ── Journal ──────────────────────────────────────────────────────────────
    val JOURNAL_TITLE: String
    val JOURNAL_EMPTY: String
    val JOURNAL_ADD: String
    val JOURNAL_DELETE: String
    /** Client-authored: asked before a saved meal is removed, which cannot be undone. */
    val JOURNAL_DELETE_TITLE: String
    val JOURNAL_DELETE_BODY: String
    val JOURNAL_PRIVACY: String
    /** Client-authored: the empty journal's four ways to log a meal, as on iOS (`journalWay*`). */
    val JOURNAL_WAYS_TITLE: String
    val JOURNAL_WAY_SEARCH: String
    val JOURNAL_WAY_SEARCH_DETAIL: String
    val JOURNAL_WAY_VOICE: String
    val JOURNAL_WAY_VOICE_DETAIL: String
    val JOURNAL_WAY_PHOTO: String
    val JOURNAL_WAY_PHOTO_DETAIL: String
    val JOURNAL_WAY_BARCODE: String
    val JOURNAL_WAY_BARCODE_DETAIL: String

    // ── Measured state and the cooking pill ──────────────────────────────────
    val MEASURED_BEFORE_LONG: String
    val MEASURED_AFTER_LONG: String
    val WEIGHED_LABEL: String
    val CHANGE_COOKING: String
    fun weighedInline(whenPart: String): String
    fun measuredWhen(state: String): String
    fun feedbackCurrent(value: String): String

    // ── About ────────────────────────────────────────────────────────────────
    val ABOUT_TITLE: String
    fun aboutVersion(version: String): String
    val ABOUT_PRIVACY_TITLE: String
    /**
     * Client-authored, ahead of the deck: `about.privacySummary` there still reads "No account", which
     * stopped being true with the cloud vault. Same wording as iOS, plus photo capture.
     */
    val ABOUT_PRIVACY_SUMMARY: String
    val ABOUT_PRIVACY_NETWORK: String
    /**
     * Client-authored: what leaves the phone once a vault account exists (voice recordings, meal photos,
     * the encrypted journal copy) and how long a capture is kept. A summary of the hosted policy's
     * "Voice and Photo Capture and the Cloud Vault" section; it must not say more than that section does.
     */
    val ABOUT_PRIVACY_VAULT: String
    val ABOUT_PRIVACY_LINK: String
    /**
     * Client-authored: the card that gives the support address, after Privacy. The address
     * itself is not copy and lives in [AboutScreen]. Same words as iOS's `aboutContact*`.
     */
    val ABOUT_CONTACT_TITLE: String
    val ABOUT_CONTACT_BODY: String
    /** Shown under the address when no mail app took the link and the address went to the clipboard. */
    val ABOUT_CONTACT_COPIED: String
    // From here to ABOUT_WORDLIST_CREDIT, client-authored in iOS's words (`aboutSourcesIntro`, `aboutSources`,
    // `aboutSourcesNoEndorsement`, `aboutLicenceServers`, `aboutThirdPartyIntro`, `aboutWordlistCredit`),
    // so both apps say the same. Entries holding `**bold**` or `[label](url)` are read by [parseRichText]:
    // a licence that asks for a link to its text gets one where it is named.
    val ABOUT_SOURCES_TITLE: String
    val ABOUT_SOURCES_INTRO: String
    /** One credit per source, each worded as its licence asks (ODbL notice, OGL statement, CC BY-SA link). */
    val ABOUT_SOURCES: List<String>
    val ABOUT_SOURCES_NO_ENDORSEMENT: String
    val ABOUT_LICENCE_TITLE: String
    val ABOUT_LICENCE_BODY: String
    val ABOUT_SOURCE_LINK: String
    /** The servers' licence, in the owner's settled wording: AGPL v3 or later (AGPL-3.0-or-later). */
    val ABOUT_LICENCE_SERVERS: String
    val ABOUT_THIRD_PARTY_TITLE: String
    val ABOUT_THIRD_PARTY_INTRO: String
    /**
     * Client-authored: one line of the third-party list. The names and the licence are proper nouns and
     * arrive as they are; only the words joining them belong to a language ("X, Y et Z (dont W) — licence",
     * or "X (dans Y) — licence" for a library built into another).
     */
    fun aboutThirdParty(names: List<String>, including: String?, partOf: String?, licence: String): String
    /** Client-authored: opens the bundled text of the Apache License 2.0, which §4(a) asks to give. */
    val ABOUT_APACHE_TEXT_LINK: String
    /** Client-authored: MPL-2.0 §3.2 asks to say where Lazysodium's source is. */
    val ABOUT_LAZYSODIUM_SOURCE: String
    val ABOUT_WORDLIST_CREDIT: String
    /** Client-authored: heading over the notices reproduced as the components' licences ask. */
    val ABOUT_NOTICES_TITLE: String
    val ABOUT_CLOSE: String

    // ── Settings ─────────────────────────────────────────────────────────────
    // The Paramètres tab's title (the tab label is TAB_SETTINGS); About's row there reuses ABOUT_TITLE.
    val SETTINGS_TITLE: String

    // ── Language switcher (Settings screen) ──────────────────────────────────
    // Key namespace still says "about" — it predates the Settings screen split and renaming it
    // would be a contract change of its own — but the strings now render on the Settings screen.
    val ABOUT_LANGUAGE_TITLE: String
    val ABOUT_LANGUAGE_AUTO: String
    val ABOUT_LANGUAGE_FR: String
    val ABOUT_LANGUAGE_EN: String

    // ── Servers (Settings screen) ────────────────────────────────────────────
    // contract: servers.* (2.26.0). The Paramètres tab's "Serveurs" card and its sub-menu: the nutrition data,
    // vault and photo and voice recognition rows, and the two server screens. keySaveFailed is the deck's
    // platforms.android value. Same names and words as iOS.
    /** contract: vault.title (2.26.0) — the vault screen, its settings card and its row in the Servers list. */
    val VAULT_TITLE: String
    val SERVERS_TITLE: String
    val SERVERS_SUMMARY_OFFICIAL: String
    val SERVERS_SUMMARY_CUSTOM: String
    val SERVERS_SUMMARY_WHAT: String
    val SERVERS_NUTRITION_TITLE: String
    val SERVERS_NUTRITION_SUBTITLE: String
    val SERVERS_NUTRITION_BODY: String
    val SERVERS_RECOGNITION_TITLE: String
    val SERVERS_RECOGNITION_SUBTITLE: String
    val SERVERS_VAULT_SUBTITLE: String
    val SERVERS_STATUS_OFFICIAL: String
    val SERVERS_STATUS_CUSTOM: String
    val SERVERS_STATUS_VAULT_OFF: String
    val SERVERS_STATUS_VAULT_ON: String
    val SERVERS_STATUS_VAULT_LOCKED: String
    val SERVERS_ACTIVATE_VAULT: String
    val SERVERS_HOW_TITLE: String
    val SERVERS_HOW_STEP1: String
    val SERVERS_HOW_STEP2: String
    val SERVERS_HOW_STEP3: String
    val SERVERS_OTHER_SERVER: String
    val SERVERS_OTHER_SERVER_HINT: String
    val SERVERS_OTHER_SERVER_HINT_NUTRITION: String
    val SERVERS_OWN_SERVER_TRUST_HINT: String
    val SERVERS_ADDRESS_LABEL: String
    val SERVERS_API_KEY_LABEL: String
    val SERVERS_KEY_KEEP_HINT: String
    val SERVERS_SAVE: String
    val SERVERS_USE_ADDRESS: String
    val SERVERS_BACK_TO_OFFICIAL: String
    val SERVERS_ADDRESS_INVALID: String
    val SERVERS_ADDRESS_INVALID_NUTRITION: String
    // servers.keyRequiredForNewHost is not used since contract 2.26.1: a save to another host drops the stored key.
    val SERVERS_KEY_SAVE_FAILED: String
    /** contract: servers.cardFrom — {server} is the host of the recognition address, never a name it gives itself. */
    fun serversCardFrom(server: String): String

    // ── Search ───────────────────────────────────────────────────────────────
    val SEARCH_PLACEHOLDER: String
    val SEARCH_NO_RESULTS: String
    val SEARCH_PRODUCT_BADGE: String
    val SEARCH_RECIPE_PREFIX: String
    val SEARCH_RECIPE_COMPONENT_COUNT: String
    val SEARCH_SECTION_RECIPES: String
    val SEARCH_SECTION_INGREDIENTS: String
    val SEARCH_SECTION_PRODUCTS: String
    val SEARCH_CANCEL: String

    // ── Meal builder ─────────────────────────────────────────────────────────
    val MEAL_EMPTY: String
    val MEAL_QUANTITY: String
    val MEAL_COOKING: String
    val MEAL_REMOVE: String
    /** The open meal row's "OK": closes the row (and the keyboard) and keeps its values. iOS: rowConfirm. */
    val ROW_CONFIRM: String
    /** What a screen reader says for that "OK"; starts with the visible word. iOS: rowConfirmA11y. */
    val ROW_CONFIRM_A11Y: String
    /** State description of a meal row's header, open or closed. iOS: rowExpanded, rowCollapsed. */
    val ROW_EXPANDED: String
    val ROW_COLLAPSED: String
    /** Client-authored: what a screen reader says for the − and + beside a row's weight. */
    val PORTION_DECREASE_A11Y: String
    val PORTION_INCREASE_A11Y: String

    // ── Meal slots, dishes, recents, quick add ───────────────────────────────
    // Client-authored, verbatim from the iOS app (EnStrings/FrStrings.swift); not yet in the deck.
    fun mealSlotName(slot: MealSlot): String
    fun recentsTitle(slot: MealSlot): String
    /** "200 mL · bouilli": the quantity in the food's own unit (its portion's), then its cooking unless raw. */
    fun recentDetail(quantity: Double, portionUnit: String?, method: String): String
    val SAVE_AS_DISH: String
    val DISH_NAME_FIELD: String
    fun dishServings(count: Int): String
    val DISH_SAVE: String
    fun dishPartsUnit(servings: Int): String
    /** contract: addScreen.favouriteAdd / favouriteRemove — the ★, empty and filled. Replace "Épingler". */
    val FAVOURITE_ADD: String
    val FAVOURITE_REMOVE: String
    val DELETE_DISH: String
    fun quickAddRow(kcal: Int): String
    val QUICK_ADD_NOTE: String
    /** Copy deck `results.unavailable`: an item the server could not compute; its nutrients are unknown, not 0. */
    val UNRECOGNISED_NOTE: String
    /** Client-authored: a not-recognised item's label in the journal. */
    fun unrecognisedLabel(label: String): String
    /** Client-authored: the meal total's figure when no item could be computed — unknown, never 0. */
    val RESULTS_TOTAL_UNKNOWN: String

    // ── Add screen ───────────────────────────────────────────────────────────
    // contract: addScreen.*, mealSlots.yesterday / trayTitle (2.10.0). The add screen of the meal-logging
    // rework (topic 3, step 5): tiles, tabs while the field is empty, pills while typing, ★ and "+" on each
    // result, and the meal tray. Same names and words as iOS `Strings.swift` "Add screen".
    val ADD_TILE_BARCODE: String
    val ADD_TILE_PHOTO: String
    val ADD_TILE_DICTATE: String
    /** contract: addScreen.vaultLine / vaultActivate — under the tiles while no vault is linked. */
    val ADD_VAULT_LINE: String
    val ADD_VAULT_ACTIVATE: String
    /** contract: addScreen.lockedA11y — what a screen reader adds to a locked tile. */
    val ADD_LOCKED_A11Y: String
    val ADD_TAB_RECENTS: String
    val ADD_TAB_FAVOURITES: String
    val ADD_TAB_DISHES: String
    val ADD_PILL_ALL: String
    val ADD_PILL_DISHES: String
    /** contract: addScreen.pillFoods — also the header of Tout's first section. */
    val ADD_PILL_FOODS: String
    /**
     * contract: addScreen.pillProducts (2.16.0: "Vendu en magasin", was "Produits") — also the header of Tout's
     * second section.
     */
    val ADD_PILL_PRODUCTS: String
    /** contract: addScreen.seeAllProducts (2.16.0) — the last row of Tout's products, before a chevron ›. */
    fun addSeeAllProducts(count: Int): String
    /** contract: addScreen.pillA11y — "Aliments, 8 résultats". */
    fun addPillA11y(filter: String, count: Int): String
    val ADD_SECTION_ON_PHONE: String
    val ADD_SECTION_CATALOGUE: String
    /** contract: addScreen.yourPortion — "125 g · votre portion" on a favourite. */
    val ADD_YOUR_PORTION: String
    /** contract: addScreen.addA11y / addedA11y — a result's "+", and its tick once added. */
    fun addA11y(name: String): String
    fun addedA11y(name: String): String
    /**
     * Client-authored: the Favoris tab before anything is starred. The star is written `\u2605`: it is a
     * word of the sentence, not an icon, and IconGlyphTest checks the literal glyph.
     */
    val ADD_FAVOURITES_EMPTY: String
    /** contract: addScreen.menuQuickAdd / quickAddField — the "⋮" menu's quick add, and its one field. */
    val ADD_MENU_QUICK_ADD: String
    val ADD_QUICK_ADD_FIELD: String
    /** Client-authored: the field's clear button, distinct from the header's close. */
    val ADD_CLEAR_SEARCH_A11Y: String
    /** Client-authored: the add screen's "⋮" menu (Saisie rapide, Enregistrer comme plat). */
    val MEAL_MENU_A11Y: String
    /** contract: addScreen.close — the back arrow's description: every add is saved at once, nothing to discard. */
    val ADD_CLOSE: String
    /**
     * contract: addScreen.done (2.15.0) — the filled button at the right of the collapsed tray. It
     * closes the add screen like [ADD_CLOSE]; not shown in dish mode, nor on the pulled-up tray.
     */
    val ADD_DONE: String
    /**
     * contract: addScreen.lastAdded (2.16.0) — what a screen reader calls the strip of the last add at the top of
     * the collapsed slot bar.
     */
    val ADD_LAST_ADDED: String
    /**
     * contract: addScreen.dishDiscardTitle / Body / Confirm / Keep — dish mode, when leaving would drop a new
     * dish holding foods or unsaved changes to a dish.
     */
    val DISH_DISCARD_TITLE: String
    val DISH_DISCARD_BODY: String
    val DISH_DISCARD_CONFIRM: String
    val DISH_DISCARD_KEEP: String
    /** contract: addScreen.traySummary — the collapsed tray's first line, "Déjeuner · 1 aliment". */
    fun addTraySummary(slot: MealSlot, count: Int): String
    /** contract: addScreen.trayFoods — under the pulled-up tray's title, "4 aliments". */
    fun addTrayFoods(count: Int): String
    val ADD_TRAY_EXPAND_A11Y: String
    val ADD_TRAY_COLLAPSE: String
    val ADD_MEAL_TOTAL: String
    /** contract: mealSlots.yesterday — the Récents tab's first section, "Hier au déjeuner". */
    fun recentsYesterday(slot: MealSlot): String
    /** contract: mealSlots.trayTitle — the pulled-up tray's title, "Mon déjeuner". */
    fun trayTitle(slot: MealSlot): String

    // ── Cooking methods ──────────────────────────────────────────────────────
    fun cookingMethod(id: String): String

    // ── Nutrients ────────────────────────────────────────────────────────────
    val NUTRIENT_ENERGY: String
    val NUTRIENT_PROTEIN_ABBR: String
    val NUTRIENT_CARBS_ABBR: String
    val NUTRIENT_FAT_ABBR: String

    // ── Results ──────────────────────────────────────────────────────────────
    val RESULTS_TOTAL: String

    // ── Scan (barcode) ───────────────────────────────────────────────────────
    val SCAN_BUTTON_A11Y: String
    val SCAN_EXPLAIN_TITLE: String
    val SCAN_EXPLAIN_BODY: String
    val SCAN_EXPLAIN_CONTINUE: String
    val SCAN_EXPLAIN_CANCEL: String
    val SCAN_SETTINGS_TITLE: String
    val SCAN_SETTINGS_BODY: String
    val SCAN_SETTINGS_OPEN: String
    val SCAN_SETTINGS_CANCEL: String
    /** Over the camera while `GET /ingredients/barcode/{ean13}` is in flight. */
    val SCAN_LOOKING_UP: String
    val SCAN_NOT_FOUND_TITLE: String
    val SCAN_NOT_FOUND: String
    val SCAN_REPORT: String
    val SCAN_REPORT_SENT: String
    val SCAN_CLOSE: String
    /** The lookup itself failed (no network, server error): the card's body is [error] and its reason. */
    val SCAN_ERROR_TITLE: String
    /** A phone or tablet with no camera at all: the camera feature is declared, not required. */
    val SCAN_UNAVAILABLE_TITLE: String
    val SCAN_UNAVAILABLE: String

    // ── Feedback ─────────────────────────────────────────────────────────────
    val FEEDBACK_TITLE: String
    val FEEDBACK_INTRO: String
    val FEEDBACK_REFERENCE_WEIGHT: String
    val FEEDBACK_DISPLAY_UNIT: String
    val FEEDBACK_UNITS: String
    val FEEDBACK_COMMENT: String
    val FEEDBACK_ADD: String
    val FEEDBACK_REMOVE_CORRECTION: String
    val FEEDBACK_SUBMIT: String
    val FEEDBACK_SUBMITTING: String
    val FEEDBACK_SUCCESS: String
    val FEEDBACK_FAILURE: String
    val FEEDBACK_CLOSE: String
    val FEEDBACK_REPORT: String
    /** contract: ingredientCard.reportAria — [FEEDBACK_REPORT]'s TalkBack label, where the button stands alone. */
    val FEEDBACK_REPORT_A11Y: String

    // ── Cooking method picker — yield hint ───────────────────────────────────
    // Client-authored, not yet in contract/data/strings/fr.json.
    fun yieldHint(display: String, heavier: Boolean): String

    // ── Voice capture ────────────────────────────────────────────────────────
    // Client-authored, not in contract/data/strings/fr.json: the recognition API is not part of the
    // pinned contract.
    /**
     * A capture row's title: what was captured and where its analysis stands, with the time it was taken
     * ("Dictée en cours d’analyse · 12:40"). The row is about the processing, not a meal.
     */
    fun journalCaptureTitle(isPhoto: Boolean, stage: CaptureRowStage, time: String): String
    val PHOTO_START: String
    /**
     * Shown before the first meal photo, as [MIC_EXPLAIN_BODY] is before the first recording: the photo
     * leaves the phone for the recognition server, and a library photo raises no system prompt that
     * would say so. Same words as iOS (`photoExplainerTitle`, `photoExplainerBody`).
     */
    val PHOTO_EXPLAINER_TITLE: String
    val PHOTO_EXPLAINER_BODY: String
    // The builder's capture banners and outcome line, in iOS's words (`dictationAnalyzing`,
    // `dictationAnalyzingDetail`, `dictationSavedOffline`, `dictationFailed`, `dictationNothing`,
    // `dictationReview`, `dictationSkipped`, `voiceDismiss`).
    val DICTATION_ANALYZING: String
    val DICTATION_ANALYZING_DETAIL: String
    val DICTATION_SAVED_OFFLINE: String
    val DICTATION_FAILED: String
    val DICTATION_NOTHING: String
    val DICTATION_REVIEW: String
    fun dictationSkipped(added: Int, names: String): String
    val VOICE_DISMISS: String
    /**
     * contract: recognitionNotice.title (2.22.0) — the title of [RECOGNITION_CLOSED_BODY]'s dialog. The rest of
     * recognitionNotice is deprecated since 2.25.0: the server now describes itself in its own card.
     */
    val RECOGNITION_NOTICE_TITLE: String
    /**
     * contract: recognitionClosed.body (2.24.0), platforms.android. The recognition server does not
     * take this account's captures: said in a dialog titled [RECOGNITION_NOTICE_TITLE] in place of recording or
     * photographing, and as the status line of a capture it refused at upload.
     */
    val RECOGNITION_CLOSED_BODY: String
    // contract: recognitionServer.aboutTitle, .privacyPolicy, .version (2.25.0). The "About this server" card
    // under the address; its other lines are the server's own words.
    val RECOGNITION_SERVER_ABOUT_TITLE: String
    val RECOGNITION_SERVER_PRIVACY_POLICY: String
    fun recognitionServerVersion(version: String): String
    // contract: serverNotice.* (2.25.0). The card under the capture tiles that shows a recognition server's
    // newest unseen message. {server} is always the host of the configured address, never a name the server
    // gives itself, so one server cannot pass for another.
    fun serverNoticeFrom(server: String): String
    val SERVER_NOTICE_READ_MORE: String
    val SERVER_NOTICE_SHOW_LESS: String
    val SERVER_NOTICE_DISMISS: String
    val SERVER_NOTICE_LEARN_MORE: String
    // contract: openLink.* (2.25.0). Asked before any address a server gave is opened in the browser.
    val OPEN_LINK_TITLE: String
    fun openLinkBody(server: String): String
    val OPEN_LINK_CANCEL: String
    val OPEN_LINK_OPEN: String
    /** Client-authored: the line under "Enregistrer" once another recognition server is saved, as iOS. Not in the deck. */
    val SERVERS_SAVED: String
    val VOICE_KEY_INVALID: String
    val VOICE_DELETE_TITLE: String
    fun voiceDeleteBody(hasAudio: Boolean, ready: Boolean): String
    val VOICE_DELETE_CONFIRM: String
    val VOICE_CANCEL: String
    val VOICE_SEND_NOW: String
    val VOICE_RESEND: String
    val VOICE_OPEN: String
    val VOICE_PENDING: String
    fun voiceProcessing(lastStatus: String?): String
    fun voiceReady(itemCount: Int): String
    fun voiceIssue(issue: EntryIssue, serverMessage: String?, audioKept: Boolean): String
    val VOICE_ERR_TOO_SHORT: String
    val VOICE_ERR_RECORDER: String
    val MIC_EXPLAIN_TITLE: String
    val MIC_EXPLAIN_BODY: String
    val MIC_EXPLAIN_CONTINUE: String
    val MIC_EXPLAIN_CANCEL: String
    val MIC_SETTINGS_TITLE: String
    val MIC_SETTINGS_BODY: String
    val MIC_SETTINGS_OPEN: String
    val MIC_SETTINGS_CANCEL: String
    val VOICE_REVIEW_TITLE: String
    val VOICE_TRANSCRIPT: String
    val PHOTO_TAKE: String
    val PHOTO_CHOOSE: String
    val PHOTO_DESCRIPTION: String
    val PHOTO_ERR_SAVE: String
    val PHOTO_ERR_CAMERA: String
    /**
     * The camera refused for meal photos: a dialog that opens the app's settings, as iOS's
     * `photoCameraDeniedTitle` / `photoCameraDeniedBody`, naming Android's place instead of iOS's.
     */
    val PHOTO_CAMERA_DENIED_TITLE: String
    val PHOTO_CAMERA_DENIED_BODY: String
    val VOICE_SKIP_ITEM: String
    val VOICE_ADD_TO_MEAL: String
    val VOICE_NO_ITEMS: String
    val VOICE_NO_CANDIDATES: String
    val VOICE_BACK: String
    val VOICE_IMPORTING: String
    val VOICE_SKIPPED_HEADING: String
    fun voiceSkipped(rawText: String, reason: SkipReason): String
    val VOICE_CONTINUE: String
    val VOICE_NOTHING_ADDED: String

    // contract: dictation.* (2.14.0). The dictation panel the "Dicter" tile opens (variant B): a modal
    // bottom sheet with the seconds out of 60, "Arrêter et envoyer" and "Effacer", then a 5 s "Dictée envoyée · Annuler".

    /** contract: dictation.panelTitle — the panel's title after the red dot; [slot] is the slot's name. */
    fun dictationPanelTitle(slot: String): String
    /** contract: dictation.hint — the line under the title before 50 s. */
    val DICTATION_HINT: String
    /** contract: dictation.hintLimit — replaces [DICTATION_HINT] from 50 s, in amber. */
    val DICTATION_HINT_LIMIT: String
    /** contract: dictation.seconds — the ring's large figure. */
    fun dictationSeconds(seconds: Int): String
    /** contract: dictation.ofLimit — under it before 50 s. */
    fun dictationOfLimit(limit: Int): String
    /** contract: dictation.remaining — replaces [dictationOfLimit] from 50 s, in amber. */
    fun dictationRemaining(seconds: Int): String
    /** contract: dictation.timeA11y.one / many — the ring's TalkBack state, read on demand. */
    fun dictationTimeA11y(seconds: Int, limit: Int): String
    /** contract: dictation.remainingA11y — announced once at 50 s. */
    fun dictationRemainingA11y(seconds: Int): String
    /** contract: dictation.send — the panel's wide primary button. */
    val DICTATION_SEND: String
    /** contract: dictation.erase — the text button under it, and the confirmation's destructive action. */
    val DICTATION_ERASE: String
    /** contract: dictation.eraseA11y — [DICTATION_ERASE]'s TalkBack label. */
    val DICTATION_ERASE_A11Y: String
    /** contract: dictation.eraseConfirmTitle / eraseConfirmBody / eraseKeep — asked from 10 s of recording. */
    val DICTATION_ERASE_CONFIRM_TITLE: String
    val DICTATION_ERASE_CONFIRM_BODY: String
    val DICTATION_ERASE_KEEP: String
    /** contract: dictation.sent — the snackbar after a stop, 5 s, with [SLOT_FOOD_UNDO]. */
    val DICTATION_SENT: String
    /** contract: dictation.erased — the snackbar after "Effacer", 3 s, no undo. */
    val DICTATION_ERASED: String

    // ── Errors ───────────────────────────────────────────────────────────────
    fun error(message: String): String
    /** Client-authored: why a request to the nutrition API failed, worded to follow [error]'s prefix. */
    fun apiError(failure: ApiException): String
    val RETRY: String
}

/** "A", "A and B", "A, B and C": [lastSeparator] is the language's " and ". */
internal fun joinNames(names: List<String>, lastSeparator: String): String = when (names.size) {
    0 -> ""
    1 -> names.single()
    else -> names.dropLast(1).joinToString(", ") + lastSeparator + names.last()
}

/**
 * What to show for a failed request, in this language: the message [AppStrings.error] then prefixes.
 * An [ApiException] is worded by [AppStrings.apiError]. Anything else keeps its own message, which no
 * copy exists for.
 */
fun AppStrings.failureText(failure: Throwable): String? =
    (failure as? ApiException)?.let(::apiError) ?: failure.message

/**
 * Resolves [AppStrings] to whatever [org.pocketnutrition.api.LanguageSettings] says is active right
 * now. Re-resolved on every read — like `LanguageSettings.effective` itself, this is never cached, so
 * a call site's very next read reflects a switch made a moment ago.
 */
object Strings {
    val active: AppStrings
        get() = if (org.pocketnutrition.api.LanguageSettings.effective == "en") EnStrings else FrStrings
}
