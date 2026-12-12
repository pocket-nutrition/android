// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.pocketnutrition.api.ApiException
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.recentQuantityText
import org.pocketnutrition.recognition.EntryIssue
import org.pocketnutrition.recognition.SkipReason

/** French copy. See [AppStrings] for where every entry comes from and what it means. */
object FrStrings : AppStrings {

    override val BRAND = "Pocket Nutrition"

    override val TAB_TODAY = "Aujourd’hui"
    override val TAB_JOURNAL = "Journal"
    override val TAB_DISHES = "Mes plats"
    override val TAB_SETTINGS = "Paramètres"
    override val TODAY_TITLE = "Aujourd’hui"
    override val TODAY_ADD = "Ajouter"
    override val DISHES_EMPTY_TITLE = "Aucun plat pour l’instant"
    override val DISHES_TITLE = "Mes plats"
    override val DISHES_FILTER_PLACEHOLDER = "Chercher dans mes plats"
    override fun dishesIngredients(count: Int) = "$count ingrédient${if (count > 1) "s" else ""}"
    override val DISHES_PER_PORTION = "la portion"
    override val DISHES_KCAL_PER_PORTION = "kcal la portion"
    override val DISHES_NEW = "Nouveau plat"
    override val DISHES_EMPTY_ACTION = "Composer un plat"
    override val DISHES_RENAME_A11Y = "Renommer le plat"
    override val DISHES_SERVINGS_LABEL = "Pour"
    override fun dishesServings(count: Int) = "$count portion${if (count > 1) "s" else ""}"
    override val DISHES_INGREDIENTS_HEADER = "Ingrédients"
    override val DISHES_ADD_INGREDIENT = "Ajouter un ingrédient"
    override val DISHES_CHOOSE_OTHER_MEAL = "Choisir un autre repas"
    override val DISHES_DUPLICATE = "Dupliquer"
    override fun dishesDuplicateName(name: String) = "$name (copie)"
    override val DISHES_DELETE = "Supprimer"
    override fun dishesDeleteConfirm(name: String) = "Supprimer «\u00A0$name\u00A0»\u00A0?"
    override val DISHES_DELETE_BODY = "Le plat est retiré de ce téléphone. Les repas déjà notés ne changent pas."
    override val ADD_SAVE_DISH = "Enregistrer le plat"
    override val DISHES_TO_CHECK = "À vérifier"

    override val DISH_FILE_MENU_A11Y = "Options de mes plats"
    override val DISH_MENU_A11Y = "Options du plat"
    override val DISH_FILE_EXPORT = "Exporter mes plats"
    override val DISH_FILE_IMPORT = "Importer des plats"
    override val DISH_FILE_NAME_TEMPLATE = "Mes plats {date}.pndishes"
    override fun dishFileSummaryDishes(count: Int) = "$count plat${if (count > 1) "s" else ""}"
    override fun dishFileSummaryFavourites(count: Int) = "$count favori${if (count > 1) "s" else ""}"
    override val DISH_FILE_ALREADY_HERE = "Déjà dans vos plats"
    override val DISH_FILE_RECALCULATED = "Les calories seront recalculées à l’import."
    override fun dishFileImportAction(count: Int) = "Importer $count plat${if (count > 1) "s" else ""}"
    override val DISH_FILE_CANCEL = "Annuler"
    override fun dishFileImported(count: Int) = if (count > 1) "$count plats importés" else "$count plat importé"
    override val DISH_FILE_ERROR_NEWER =
        "Ce fichier vient d’une version plus récente de l’application. Mettez-la à jour pour l’importer."
    override val DISH_FILE_ERROR_INVALID = "Ce fichier n’est pas un fichier de plats lisible."
    override val DISH_FILE_ERROR_EMPTY = "Ce fichier ne contient aucun plat."
    override val DISH_FILE_LABEL_FALLBACK = "Aliment introuvable dans le catalogue, retrouvé par son nom\u00A0: à vérifier."

    override fun mealSlotAddTo(slot: MealSlot) = when (slot) {
        MealSlot.BREAKFAST -> "Ajouter au petit-déjeuner"
        MealSlot.LUNCH -> "Ajouter au déjeuner"
        MealSlot.SNACK -> "Ajouter en en-cas"
        MealSlot.DINNER -> "Ajouter au dîner"
    }
    override fun mealSlotOptions(slot: MealSlot) = when (slot) {
        MealSlot.BREAKFAST -> "Options du petit-déjeuner"
        MealSlot.LUNCH -> "Options du déjeuner"
        MealSlot.SNACK -> "Options de l’en-cas"
        MealSlot.DINNER -> "Options du dîner"
    }
    override fun mealSlotDelete(slot: MealSlot) = when (slot) {
        MealSlot.BREAKFAST -> "Supprimer le petit-déjeuner"
        MealSlot.LUNCH -> "Supprimer le déjeuner"
        MealSlot.SNACK -> "Supprimer l’en-cas"
        MealSlot.DINNER -> "Supprimer le dîner"
    }
    override fun mealSlotDeleteConfirm(slot: MealSlot) = when (slot) {
        MealSlot.BREAKFAST -> "Supprimer le petit-déjeuner\u00A0?"
        MealSlot.LUNCH -> "Supprimer le déjeuner\u00A0?"
        MealSlot.SNACK -> "Supprimer l’en-cas\u00A0?"
        MealSlot.DINNER -> "Supprimer le dîner\u00A0?"
    }
    override val SLOT_MENU_DELETE_BODY = "Tous les aliments notés à ce repas seront retirés du journal."
    override val SLOT_MENU_DELETE_ACTION = "Supprimer"
    override val SLOT_MENU_CANCEL = "Annuler"
    override val JOURNAL_DAY_CALENDAR_A11Y = "Choisir une date"
    override fun journalDayLoggedA11y(date: String) = "$date, repas notés"
    override fun journalDayMacroSummary(protein: String, carbs: String, fat: String) =
        "P\u00A0$protein\u00A0g · G\u00A0$carbs\u00A0g · L\u00A0$fat\u00A0g"
    override fun journalSlotPickerA11y(slot: MealSlot) = "Repas\u00A0: ${mealSlotName(slot)}"
    override val JOURNAL_SLOT_PICKER_HINT = "Changer de repas"
    override val TODAY_NOT_LOGGED_YET = "Pas encore noté"
    override val SLOT_FOOD_EDIT_A11Y = "Modifier"
    override val SLOT_FOOD_DELETE = "Supprimer l’aliment"
    override fun slotFoodDeleted(food: String) = "«\u00A0$food\u00A0» supprimé"
    override val SLOT_FOOD_UNDO = "Annuler"
    override val SLOT_FOOD_COMPUTING = "calcul…"
    override val SLOT_FOOD_SAVED = "enregistré"
    override val SLOT_SAME_AS_YESTERDAY = "J’ai mangé la même chose qu’hier"
    override val SLOT_SAME_AS_YESTERDAY_LUNCH = "Comme hier midi"
    override val SLOT_SAME_AS_LAST_NIGHT = "Comme hier soir"
    // French: the singular at 0 and 1.
    override fun slotFoodsAdded(count: Int) = if (count > 1) "$count aliments ajoutés" else "$count aliment ajouté"
    override val SLOT_FOOD_TO_COMPUTE = "à calculer"
    override fun slotFoodRetryOffline(seconds: Int) = "Hors ligne · nouvel essai dans $seconds\u00A0s"
    override fun slotFoodRetryUnreachable(seconds: Int) = "Serveur injoignable · nouvel essai dans $seconds\u00A0s"
    override val SLOT_FOOD_RETRY_OFFLINE_A11Y = "Hors ligne, nouvel essai dans moins de 30 secondes"
    override val SLOT_FOOD_RETRY_UNREACHABLE_A11Y = "Serveur injoignable, nouvel essai dans moins de 30 secondes"
    override fun slotFoodAdded(food: String) = "«\u00A0$food\u00A0» ajouté"
    override fun slotTrayComputing(count: Int) = "+ $count en calcul…"
    override fun slotTrayToCompute(count: Int) = "+ $count à calculer"
    override fun todayHeaderRemaining(kcal: String, consumed: String, target: String) =
        "$kcal\u00A0kcal restantes · $consumed / $target"
    override fun todayHeaderBeyond(kcal: String, consumed: String, target: String) =
        "$kcal\u00A0kcal au-delà · $consumed / $target"
    override fun todayHeaderConsumed(kcal: String) = "$kcal\u00A0kcal aujourd’hui"
    override val TODAY_MEALS_HEADER = "Repas du jour"
    override val TODAY_SUMMARY_HEADER = "Bilan du jour"
    override val DAY_CARD_RING_REMAINING = "restantes"
    override val DAY_CARD_RING_BEYOND = "au-delà"
    override fun dayCardRingA11yRemaining(kcal: String, target: String) = "$kcal kcal restantes sur $target"
    override fun dayCardRingA11yBeyond(kcal: String, target: String) = "$kcal kcal au-delà de l’objectif de $target"
    override val DAY_CARD_CONSUMED = "Consommé"
    override val DAY_CARD_CONSUMED_TODAY = "Consommé aujourd’hui"
    override val DAY_CARD_OPEN_DETAIL_A11Y = "Ouvrir le détail du jour"
    override val NUTRIENTS_SHOWN_TITLE = "Nutriments affichés"
    override val NUTRIENTS_SHOWN_SUBTITLE = "Les calories restent toujours en haut de la carte."
    override val NUTRIENTS_SHOWN_RESET = "Par défaut"
    override fun nutrientsShownChosen(count: Int) =
        if (count <= 1) "Sur l’accueil · $count choisi" else "Sur l’accueil · $count choisis"
    override val NUTRIENTS_SHOWN_CAP_BAND = "Au-delà de six\u00A0: dans le Détail du jour"
    override val NUTRIENTS_SHOWN_OTHERS = "Autres nutriments"
    override fun nutrientsShownReorderA11y(nutrient: String) = "Déplacer $nutrient"
    override val SATURATED_FAT_SHORT = "AG saturés"

    override val JOURNAL_TITLE = "Mon journal"
    override val JOURNAL_EMPTY = "Aucun repas enregistré pour le moment"
    override val JOURNAL_ADD = "Ajouter un repas"
    override val JOURNAL_DELETE = "Supprimer"
    override val JOURNAL_DELETE_TITLE = "Supprimer ce repas\u00A0?"
    override val JOURNAL_DELETE_BODY = "Cette action est définitive."
    override val JOURNAL_PRIVACY =
        "Vos repas sont enregistrés sur cet appareil. Avec un compte coffre-fort, une copie chiffrée y est aussi " +
            "conservée."
    override val JOURNAL_WAYS_TITLE = "Quatre façons d’ajouter un repas"
    override val JOURNAL_WAY_SEARCH = "Rechercher"
    override val JOURNAL_WAY_SEARCH_DETAIL = "Tapez un aliment, ou plusieurs d’un coup."
    override val JOURNAL_WAY_VOICE = "Dicter"
    override val JOURNAL_WAY_VOICE_DETAIL = "Dites ce que vous avez mangé\u00A0; cela passe par votre coffre-fort."
    override val JOURNAL_WAY_PHOTO = "Photographier"
    override val JOURNAL_WAY_PHOTO_DETAIL = "Prenez votre assiette en photo\u00A0; cela passe aussi par votre coffre-fort."
    override val JOURNAL_WAY_BARCODE = "Scanner un code-barres"
    override val JOURNAL_WAY_BARCODE_DETAIL = "Visez le code d’un produit emballé."

    override val MEASURED_BEFORE_LONG = "Avant cuisson"
    override val MEASURED_AFTER_LONG = "Après cuisson"
    override val WEIGHED_LABEL = "Pesé\u00A0:"
    override val CHANGE_COOKING = "Changer la cuisson et l’état de pesée"
    override fun weighedInline(whenPart: String) = "(pesé $whenPart cuisson)"
    override fun measuredWhen(state: String) = if (state == "cooked") "après" else "avant"

    override val ABOUT_TITLE = "À propos"
    override fun aboutVersion(version: String) = "Version $version"
    override fun feedbackCurrent(value: String) = "actuel\u00A0: $value"
    override val ABOUT_PRIVACY_TITLE = "Confidentialité"
    override val ABOUT_PRIVACY_SUMMARY =
        "Votre journal est enregistré sur cet appareil. Un compte coffre-fort dans le cloud est facultatif " +
            "(un identifiant, sans e-mail)\u00A0: il conserve une copie chiffrée de votre journal et il est " +
            "nécessaire à la saisie vocale et par photo. Aucune publicité, aucun traceur."
    override val ABOUT_PRIVACY_NETWORK =
        "Une recherche envoie le texte saisi. Une analyse envoie les aliments, les quantités et les " +
            "cuissons. Aucun identifiant n’accompagne ces requêtes."
    override val ABOUT_PRIVACY_VAULT =
        "Un enregistrement vocal ou une photo de repas est envoyé pour analyse. Une photo est envoyée " +
            "sans sa localisation ni ses autres métadonnées. Le serveur de reconnaissance ne conserve " +
            "l’enregistrement ou la photo que jusqu’à son traitement, 48 heures au plus. Ce téléphone en " +
            "garde une copie jusqu’à la réception du résultat, 7 jours au plus après l’envoi. Le " +
            "résultat est déposé dans votre propre coffre-fort, chiffré pour que seuls vos appareils " +
            "puissent le lire. Il en va de même pour la copie chiffrée de votre journal, que le serveur " +
            "du coffre-fort ne peut pas lire. Votre phrase secrète ne quitte jamais ce téléphone."
    override val ABOUT_PRIVACY_LINK = "Lire la politique de confidentialité"
    override val ABOUT_CONTACT_TITLE = "Nous écrire"
    override val ABOUT_CONTACT_BODY = "Une question, ou quelque chose qui ne marche pas comme prévu\u00A0? Écrivez-nous."
    override val ABOUT_CONTACT_COPIED = "Aucune application de messagerie ne s’est ouverte\u00A0: l’adresse est copiée."
    override val ABOUT_SOURCES_TITLE = "Sources des données"
    override val ABOUT_SOURCES_INTRO = "Les valeurs affichées dans cette application viennent de données ouvertes."
    override val ABOUT_SOURCES = listOf(
        "**Ciqual**\u00A0: [Anses, Table de composition nutritionnelle des aliments Ciqual](https://ciqual.anses.fr), 2025.",
        "**McCance et Widdowson**\u00A0: le [Composition of Foods Integrated Dataset](https://www.gov.uk/government/publications/composition-of-foods-integrated-dataset-cofid) (2021) " +
            "contient des informations du secteur public sous licence [Open Government Licence v3.0](https://www.nationalarchives.gov.uk/doc/open-government-licence/version/3/).",
        "**USDA**\u00A0: U.S. Department of Agriculture, Agricultural Research Service, [FoodData Central](https://fdc.nal.usda.gov), " +
            "et la table des rendements de cuisson de l’USDA. Domaine public.",
        "**Open Food Facts**\u00A0: produits emballés, marques et codes-barres. Contient des informations " +
            "d’[Open Food Facts](https://world.openfoodfacts.org), mises à disposition ici sous licence [Open Database License](https://opendatacommons.org/licenses/odbl/1-0/) " +
            "(ODbL). Photos des produits\u00A0: Open Food Facts, sous licence " +
            "[Creative Commons Attribution-ShareAlike 3.0](https://creativecommons.org/licenses/by-sa/3.0/) (CC BY-SA).",
        "**EFSA**\u00A0: valeurs nutritionnelles de référence à l’origine des objectifs du jour, de l’Autorité " +
            "européenne de sécurité des aliments (EFSA), [DRV Finder](https://multimedia.efsa.europa.eu/drvs/index.htm).",
    )
    override val ABOUT_SOURCES_NO_ENDORSEMENT = "Aucune de ces sources ne cautionne Pocket Nutrition."
    override val ABOUT_LICENCE_TITLE = "Licence"
    override val ABOUT_LICENCE_BODY =
        "Cette application est un logiciel libre, publié sous licence [Mozilla Public License 2.0](https://www.mozilla.org/MPL/2.0/). " +
            "Vous pouvez en consulter, en modifier et en redistribuer le code source."
    override val ABOUT_SOURCE_LINK = "Voir le code source"
    override val ABOUT_LICENCE_SERVERS =
        "Les serveurs auxquels elle se connecte sont eux aussi des logiciels libres, sous licence " +
            "[GNU Affero General Public License v3 ou ultérieure](https://www.gnu.org/licenses/agpl-3.0.html)\u00A0: " +
            "leur code source est sur [github.com/pocket-nutrition](https://github.com/pocket-nutrition), et vous " +
            "pouvez faire tourner les vôtres."
    override val ABOUT_THIRD_PARTY_TITLE = "Composants tiers"
    override val ABOUT_THIRD_PARTY_INTRO =
        "Cette application inclut les composants ci-dessous. Leurs mentions sont reproduites comme leurs " +
            "licences le demandent."
    override fun aboutThirdParty(names: List<String>, including: String?, partOf: String?, licence: String) =
        joinNames(names, " et ") + (including?.let { " (dont $it)" } ?: "") + (partOf?.let { " (dans $it)" } ?: "") +
            " — $licence"
    override val ABOUT_APACHE_TEXT_LINK = "Lire l’Apache License 2.0"
    override val ABOUT_LAZYSODIUM_SOURCE =
        "**Lazysodium** est publié sous licence [Mozilla Public License 2.0](https://www.mozilla.org/MPL/2.0/)\u00A0: son code " +
            "source est sur [github.com/terl/lazysodium-android](https://github.com/terl/lazysodium-android)."
    override val ABOUT_WORDLIST_CREDIT =
        "**EFF Long Wordlist**\u00A0: © Electronic Frontier Foundation, [eff.org/dice](https://www.eff.org/dice), sous licence " +
            "[Creative Commons Attribution 3.0 United States](https://creativecommons.org/licenses/by/3.0/us/). Elle sert à proposer des phrases " +
            "secrètes\u00A0; les numéros de dés n’y figurent pas."
    override val ABOUT_NOTICES_TITLE = "Mentions"
    override val ABOUT_CLOSE = "Fermer"

    override val SETTINGS_TITLE = "Paramètres"

    override val ABOUT_LANGUAGE_TITLE = "Langue"
    override val ABOUT_LANGUAGE_AUTO = "Automatique"
    override val ABOUT_LANGUAGE_FR = "Français"
    override val ABOUT_LANGUAGE_EN = "English"

    override val VAULT_TITLE = "Coffre-fort"
    override val SERVERS_TITLE = "Serveurs"
    override val SERVERS_SUMMARY_OFFICIAL = "Vous utilisez actuellement les serveurs officiels de Pocket Nutrition."
    override val SERVERS_SUMMARY_CUSTOM = "Vous utilisez au moins un serveur personnalisé."
    override val SERVERS_SUMMARY_WHAT =
        "Ils permettent la recherche d’aliments, la reconnaissance photo et voix et la sauvegarde chiffrée de " +
            "votre journal."
    override val SERVERS_NUTRITION_TITLE = "Données nutritionnelles"
    override val SERVERS_NUTRITION_SUBTITLE = "Recherche d’aliments et valeurs nutritionnelles"
    override val SERVERS_NUTRITION_BODY =
        "Sert à rechercher les aliments, lire les codes-barres et calculer les valeurs nutritionnelles de vos " +
            "repas. Ce serveur ne reçoit ni vos photos ni votre voix."
    override val SERVERS_RECOGNITION_TITLE = "Reconnaissance photo et voix"
    override val SERVERS_RECOGNITION_SUBTITLE = "Analyse les aliments de vos photos ou d’un enregistrement audio"
    override val SERVERS_VAULT_SUBTITLE = "Copie chiffrée de votre journal, entre vos appareils"
    override val SERVERS_STATUS_OFFICIAL = "Officiel"
    override val SERVERS_STATUS_CUSTOM = "Personnalisé"
    override val SERVERS_STATUS_VAULT_OFF = "Non activé"
    override val SERVERS_STATUS_VAULT_ON = "Activé"
    override val SERVERS_STATUS_VAULT_LOCKED = "Verrouillé"
    override val SERVERS_ACTIVATE_VAULT = "Activer le coffre-fort"
    override val SERVERS_HOW_TITLE = "Comment ça marche"
    override val SERVERS_HOW_STEP1 =
        "Vos photos de repas et enregistrements audio sont envoyés au serveur de reconnaissance, qui en analyse " +
            "les aliments."
    override val SERVERS_HOW_STEP2 =
        "Ils restent sur le téléphone jusqu’à la réception du résultat (7 jours au maximum), puis ils sont supprimés."
    override val SERVERS_HOW_STEP3 =
        "Le résultat est déposé dans votre coffre-fort, chiffré pour que seuls vos appareils puissent le lire."
    override val SERVERS_OTHER_SERVER = "Utiliser un autre serveur"
    override val SERVERS_OTHER_SERVER_HINT = "Adresse et clé d’API d’un autre serveur"
    override val SERVERS_OTHER_SERVER_HINT_NUTRITION = "Adresse d’un autre serveur"
    override val SERVERS_OWN_SERVER_TRUST_HINT =
        "N’indiquez qu’un serveur de confiance\u00A0: vos photos et enregistrements y sont envoyés."
    override val SERVERS_ADDRESS_LABEL = "Adresse du serveur"
    override val SERVERS_API_KEY_LABEL = "Clé d’API, si nécessaire"
    override val SERVERS_KEY_KEEP_HINT = "Clé enregistrée — laissez vide pour la garder"
    override val SERVERS_SAVE = "Enregistrer"
    override val SERVERS_USE_ADDRESS = "Utiliser cette adresse"
    override val SERVERS_BACK_TO_OFFICIAL = "Revenir au serveur officiel"
    override val SERVERS_ADDRESS_INVALID =
        "Adresse invalide. Utilisez une URL https:// complète, par exemple https://exemple.org"
    override val SERVERS_ADDRESS_INVALID_NUTRITION =
        "Adresse invalide. Utilisez une URL complète, par exemple https://exemple.org"
    override val SERVERS_KEY_SAVE_FAILED = "Impossible de stocker la clé de façon sécurisée sur cet appareil."
    override fun serversCardFrom(server: String) = "Présenté par $server"

    override val SEARCH_PLACEHOLDER = "Rechercher un aliment…"
    override val SEARCH_NO_RESULTS = "Aucun résultat"
    override val SEARCH_PRODUCT_BADGE = "Produit"
    override val SEARCH_RECIPE_PREFIX = "Recette\u00A0: %s"
    override val SEARCH_RECIPE_COMPONENT_COUNT = "%d ingrédients"
    override val SEARCH_SECTION_RECIPES = "Recettes"
    override val SEARCH_SECTION_INGREDIENTS = "Ingrédients"
    override val SEARCH_SECTION_PRODUCTS = "Produits de marque"
    override val SEARCH_CANCEL = "Annuler"

    override val MEAL_EMPTY = "Recherchez un aliment ci-dessus pour commencer"
    override val MEAL_QUANTITY = "Quantité"
    override val MEAL_COOKING = "Cuisson"
    override val MEAL_REMOVE = "Retirer"
    override val ROW_CONFIRM = "OK"
    override val ROW_CONFIRM_A11Y = "OK, refermer l’aliment"
    override val ROW_EXPANDED = "Déplié"
    override val ROW_COLLAPSED = "Replié"
    override val PORTION_DECREASE_A11Y = "Diminuer la quantité"
    override val PORTION_INCREASE_A11Y = "Augmenter la quantité"

    override fun mealSlotName(slot: MealSlot) = when (slot) {
        MealSlot.BREAKFAST -> "Petit-déjeuner"
        MealSlot.LUNCH -> "Déjeuner"
        MealSlot.DINNER -> "Dîner"
        MealSlot.SNACK -> "En-cas"
    }
    override fun recentsTitle(slot: MealSlot) = when (slot) {
        MealSlot.BREAKFAST -> "Souvent au petit-déjeuner"
        MealSlot.LUNCH -> "Souvent au déjeuner"
        MealSlot.DINNER -> "Souvent au dîner"
        MealSlot.SNACK -> "Souvent en en-cas"
    }
    override fun recentDetail(quantity: Double, portionUnit: String?, method: String) =
        recentQuantityText(quantity, portionUnit) + (if (method.isEmpty() || method == "raw") "" else " · ${cookingMethod(method).lowercase()}")
    override val SAVE_AS_DISH = "Enregistrer comme plat"
    override val DISH_NAME_FIELD = "Nom du plat"
    override fun dishServings(count: Int) = "Pour $count portion${if (count > 1) "s" else ""}"
    override val DISH_SAVE = "Enregistrer"
    override fun dishPartsUnit(servings: Int) = if (servings > 1) "sur $servings portions" else "×"
    override val FAVOURITE_ADD = "Ajouter aux favoris"
    override val FAVOURITE_REMOVE = "Retirer des favoris"
    override val DELETE_DISH = "Supprimer le plat"
    override fun quickAddRow(kcal: Int) = "Ajouter $kcal kcal"
    override val QUICK_ADD_NOTE = "Saisi manuellement"
    override val UNRECOGNISED_NOTE = "Données indisponibles pour cet aliment."
    override fun unrecognisedLabel(label: String) = "$label · $UNRECOGNISED_NOTE"
    override val RESULTS_TOTAL_UNKNOWN = "— kcal"

    override val ADD_TILE_BARCODE = "Code-barres"
    override val ADD_TILE_PHOTO = "Photo"
    override val ADD_TILE_DICTATE = "Dicter"
    override val ADD_VAULT_LINE = "Photo et dictée passent par votre coffre-fort."
    override val ADD_VAULT_ACTIVATE = "Activer"
    override val ADD_LOCKED_A11Y = "Nécessite le coffre-fort"
    override val ADD_TAB_RECENTS = "Récents"
    override val ADD_TAB_FAVOURITES = "Favoris"
    override val ADD_TAB_DISHES = "Mes plats"
    override val ADD_PILL_ALL = "Tout"
    override val ADD_PILL_DISHES = "Mes plats"
    override val ADD_PILL_FOODS = "Aliments"
    override val ADD_PILL_PRODUCTS = "Vendu en magasin"
    override fun addSeeAllProducts(count: Int) = "Voir les $count produits"
    override fun addPillA11y(filter: String, count: Int) = "$filter, $count résultat${if (count > 1) "s" else ""}"
    override val ADD_SECTION_ON_PHONE = "Sur ce téléphone"
    override val ADD_SECTION_CATALOGUE = "Catalogue"
    override val ADD_YOUR_PORTION = "votre portion"
    override fun addA11y(name: String) = "Ajouter $name"
    override fun addedA11y(name: String) = "$name ajouté"
    override val ADD_FAVOURITES_EMPTY = "Touchez \u2605 sur un aliment pour le retrouver ici."
    override val ADD_MENU_QUICK_ADD = "Saisie rapide"
    override val ADD_QUICK_ADD_FIELD = "Énergie (kcal)"
    override val ADD_CLEAR_SEARCH_A11Y = "Effacer la recherche"
    override val MEAL_MENU_A11Y = "Options du repas"
    override val ADD_CLOSE = "Fermer"
    override val ADD_DONE = "Terminé"
    override val ADD_LAST_ADDED = "Dernier ajout"
    override val DISH_DISCARD_TITLE = "Abandonner ce plat\u00A0?"
    override val DISH_DISCARD_BODY = "Les aliments ajoutés ne seront pas enregistrés."
    override val DISH_DISCARD_CONFIRM = "Abandonner"
    override val DISH_DISCARD_KEEP = "Continuer"
    override fun addTraySummary(slot: MealSlot, count: Int) = "${mealSlotName(slot)} · ${addTrayFoods(count)}"
    override fun addTrayFoods(count: Int) = "$count aliment${if (count > 1) "s" else ""}"
    override val ADD_TRAY_EXPAND_A11Y = "Afficher le repas"
    override val ADD_TRAY_COLLAPSE = "Réduire"
    override val ADD_MEAL_TOTAL = "Total du repas"
    override fun recentsYesterday(slot: MealSlot) = when (slot) {
        MealSlot.BREAKFAST -> "Hier au petit-déjeuner"
        MealSlot.LUNCH -> "Hier au déjeuner"
        MealSlot.DINNER -> "Hier au dîner"
        MealSlot.SNACK -> "Hier en en-cas"
    }
    override fun trayTitle(slot: MealSlot) = when (slot) {
        MealSlot.BREAKFAST -> "Mon petit-déjeuner"
        MealSlot.LUNCH -> "Mon déjeuner"
        MealSlot.DINNER -> "Mon dîner"
        MealSlot.SNACK -> "Mon en-cas"
    }

    override fun cookingMethod(id: String) = when (id) {
        "raw" -> "Cru"
        "boiled" -> "Bouilli"
        "steamed" -> "Vapeur"
        "grilled" -> "Grillé"
        "roasted" -> "Rôti"
        "fried" -> "Frit"
        else -> "cuit (générique)"
    }

    override val NUTRIENT_ENERGY = "Énergie"
    override val NUTRIENT_PROTEIN_ABBR = "P"
    override val NUTRIENT_CARBS_ABBR = "G"
    override val NUTRIENT_FAT_ABBR = "L"

    override val RESULTS_TOTAL = "Total du repas"

    override val SCAN_BUTTON_A11Y = "Scanner un code-barres"
    override val SCAN_EXPLAIN_TITLE = "Scanner un produit"
    override val SCAN_EXPLAIN_BODY =
        "Pocket Nutrition a besoin d’accéder à l’appareil photo pour scanner le code-barres d’un " +
            "produit et retrouver ses valeurs nutritionnelles. Aucune photo n’est enregistrée."
    override val SCAN_EXPLAIN_CONTINUE = "Continuer"
    override val SCAN_EXPLAIN_CANCEL = "Pas maintenant"
    override val SCAN_SETTINGS_TITLE = "Autoriser l’appareil photo"
    override val SCAN_SETTINGS_BODY =
        "L’accès à l’appareil photo a été refusé. Ouvrez les paramètres pour l’autoriser."
    override val SCAN_SETTINGS_OPEN = "Ouvrir les paramètres"
    override val SCAN_SETTINGS_CANCEL = "Annuler"
    override val SCAN_LOOKING_UP = "Recherche du produit…"
    override val SCAN_NOT_FOUND_TITLE = "Produit introuvable"
    override val SCAN_NOT_FOUND =
        "Ce code-barres n’est pas encore dans notre base. Recherchez ses ingrédients par nom\u00A0; vous pourrez " +
            "ensuite enregistrer le repas comme plat pour le réutiliser."
    override val SCAN_REPORT = "Signaler ce produit"
    override val SCAN_REPORT_SENT = "Merci, signalé"
    override val SCAN_CLOSE = "Fermer"
    override val SCAN_ERROR_TITLE = "Échec du scan"
    override val SCAN_UNAVAILABLE_TITLE = "Scan indisponible"
    override val SCAN_UNAVAILABLE = "Le scan de code-barres n’est pas disponible sur cet appareil."

    override val FEEDBACK_TITLE = "Signaler une imprécision"
    override val FEEDBACK_INTRO = "Choisissez une catégorie, puis l’erreur concernée."
    override val FEEDBACK_REFERENCE_WEIGHT = "Poids de référence"
    override val FEEDBACK_DISPLAY_UNIT = "Unité d’affichage"
    override val FEEDBACK_UNITS = "Unités"
    override val FEEDBACK_COMMENT = "Commentaire (optionnel)"
    override val FEEDBACK_ADD = "Ajouter"
    override val FEEDBACK_REMOVE_CORRECTION = "Retirer cette correction"
    override val FEEDBACK_SUBMIT = "Envoyer le signalement"
    override val FEEDBACK_SUBMITTING = "Envoi…"
    override val FEEDBACK_SUCCESS = "Merci, votre signalement a été transmis à l’équipe."
    override val FEEDBACK_FAILURE = "Envoi impossible pour le moment. Réessayez plus tard."
    override val FEEDBACK_CLOSE = "Fermer"
    override val FEEDBACK_REPORT = "Signaler"
    override val FEEDBACK_REPORT_A11Y = "Signaler une imprécision"

    override fun yieldHint(display: String, heavier: Boolean) =
        "Cet aliment pèse ${display}x ${if (heavier) "plus" else "moins"} lourd une fois cuit"

    override val RECOGNITION_NOTICE_TITLE = "Reconnaissance photo et voix"
    override val RECOGNITION_CLOSED_BODY =
        "La reconnaissance photo et voix n’est pas encore ouverte. Vous pouvez utiliser votre propre serveur " +
            "dans Paramètres\u00A0› Serveurs\u00A0› Reconnaissance photo et voix."
    override val RECOGNITION_SERVER_ABOUT_TITLE = "À propos de ce serveur"
    override val RECOGNITION_SERVER_PRIVACY_POLICY = "Politique de confidentialité"
    override fun recognitionServerVersion(version: String) = "Version $version"
    override fun serverNoticeFrom(server: String) = "Message de $server"
    override val SERVER_NOTICE_READ_MORE = "Lire la suite"
    override val SERVER_NOTICE_SHOW_LESS = "Réduire"
    override val SERVER_NOTICE_DISMISS = "J’ai compris"
    override val SERVER_NOTICE_LEARN_MORE = "En savoir plus"
    override val OPEN_LINK_TITLE = "Ouvrir une page web\u00A0?"
    override fun openLinkBody(server: String) = "Ce lien vient du serveur $server et s’ouvre dans votre navigateur\u00A0:"
    override val OPEN_LINK_CANCEL = "Annuler"
    override val OPEN_LINK_OPEN = "Ouvrir"
    override val SERVERS_SAVED = "Enregistré."
    override val VOICE_KEY_INVALID = "Clé invalide\u00A0: caractères ASCII visibles uniquement, sans espace ni retour à la ligne."
    override val VOICE_DELETE_TITLE = "Supprimer cette saisie\u00A0?"
    override fun voiceDeleteBody(hasAudio: Boolean, ready: Boolean) = when {
        ready -> "Le résultat sera supprimé de ce téléphone. Cette action est définitive."
        hasAudio -> "L’enregistrement n’a peut-être pas encore été analysé\u00A0: il sera supprimé de ce téléphone. Cette action est définitive."
        else -> "Cette action est définitive."
    }
    override val VOICE_DELETE_CONFIRM = "Supprimer"
    override val VOICE_CANCEL = "Annuler"
    override val VOICE_SEND_NOW = "Envoyer maintenant"
    override val VOICE_RESEND = "Renvoyer"
    override val VOICE_OPEN = "Ouvrir"
    override val VOICE_PENDING = "En attente d’envoi"
    override fun voiceProcessing(lastStatus: String?) = when (lastStatus) {
        "transcribing" -> "Transcription…"
        "extracting" -> "Analyse des aliments…"
        else -> "Sera traité prochainement"
    }
    override fun voiceReady(itemCount: Int) = "Prêt — $itemCount élément${if (itemCount > 1) "s" else ""}"
    override fun voiceIssue(issue: EntryIssue, serverMessage: String?, audioKept: Boolean) = when (issue) {
        EntryIssue.OFFLINE -> "En attente d’envoi — hors ligne"
        EntryIssue.SERVER_ERROR -> "En attente d’envoi — le serveur ne répond pas correctement"
        EntryIssue.UNAUTHORIZED -> "Clé d’API refusée"
        EntryIssue.TOO_LARGE -> "Enregistrement trop volumineux pour le serveur"
        EntryIssue.UNSUPPORTED -> "Format audio refusé par le serveur"
        EntryIssue.REJECTED -> "Envoi refusé par le serveur — vérifiez l’adresse du serveur"
        EntryIssue.REDIRECTED -> "Le serveur redirige la requête — vérifiez l’adresse du serveur"
        EntryIssue.SECURE_CONNECTION -> "Connexion sécurisée impossible — vérifiez l’adresse et le certificat du serveur"
        EntryIssue.EXPIRED ->
            if (audioKept) "Expiré — l’enregistrement est toujours sur votre téléphone"
            else "L’enregistrement n’est plus disponible\u00A0: il ne peut pas être renvoyé."
        EntryIssue.GONE ->
            if (audioKept) "Résultat introuvable sur le serveur — l’enregistrement est toujours sur votre téléphone"
            else "L’enregistrement n’est plus disponible\u00A0: il ne peut pas être renvoyé."
        EntryIssue.FAILED ->
            (serverMessage ?: "Échec du traitement") +
                if (audioKept) " — l’enregistrement est toujours sur votre téléphone" else ""
        EntryIssue.AUDIO_LOST -> "L’enregistrement n’est plus disponible\u00A0: il ne peut pas être renvoyé."
        EntryIssue.VAULT_REQUIRED -> "En attente — connectez-vous au coffre-fort dans les paramètres pour l’envoyer"
        EntryIssue.NOT_ALLOWED -> RECOGNITION_CLOSED_BODY
    }
    override val VOICE_ERR_TOO_SHORT = "Enregistrement trop court."
    override val VOICE_ERR_RECORDER = "Impossible de démarrer l’enregistrement."
    override val MIC_EXPLAIN_TITLE = "Accès au micro"
    override val MIC_EXPLAIN_BODY =
        "Pocket Nutrition enregistre quelques secondes de votre voix pour décrire un repas. L’enregistrement " +
            "est envoyé à votre serveur de reconnaissance et reste sur le téléphone jusqu’à la " +
            "réception du résultat (7 jours au maximum), puis il est supprimé."
    override val MIC_EXPLAIN_CONTINUE = "Continuer"
    override val MIC_EXPLAIN_CANCEL = "Annuler"
    override val MIC_SETTINGS_TITLE = "Micro désactivé"
    override val MIC_SETTINGS_BODY =
        "L’accès au micro est refusé. Autorisez-le dans les paramètres de l’application pour enregistrer un repas."
    override val MIC_SETTINGS_OPEN = "Ouvrir les paramètres"
    override val MIC_SETTINGS_CANCEL = "Annuler"
    override val VOICE_REVIEW_TITLE = "Vérification"
    override val VOICE_TRANSCRIPT = "Ce qui a été compris"
    override val PHOTO_START = "Photographier un repas"
    override val PHOTO_EXPLAINER_TITLE = "Photo de repas"
    override val PHOTO_EXPLAINER_BODY =
        "Pocket Nutrition envoie la photo de votre repas à votre serveur de reconnaissance, qui y retrouve " +
            "les aliments. La photo est envoyée sans sa localisation ni ses autres métadonnées, et reste sur " +
            "le téléphone jusqu’à la réception du résultat (7 jours au maximum), puis elle est supprimée."
    override fun dictationPanelTitle(slot: String) = "Dictée · $slot"
    override val DICTATION_HINT = "Dites les aliments, les quantités et la cuisson."
    override val DICTATION_HINT_LIMIT = "À 60\u00A0s, l’enregistrement s’arrête et s’envoie."
    override fun dictationSeconds(seconds: Int) = "$seconds\u00A0s"
    override fun dictationOfLimit(limit: Int) = "sur $limit\u00A0s"
    override fun dictationRemaining(seconds: Int) = "encore $seconds\u00A0s"
    // French: the singular at 0 and 1.
    override fun dictationTimeA11y(seconds: Int, limit: Int) =
        if (seconds > 1) "$seconds secondes sur $limit" else "$seconds seconde sur $limit"
    override fun dictationRemainingA11y(seconds: Int) = "Encore $seconds secondes"
    override val DICTATION_SEND = "Arrêter et envoyer"
    override val DICTATION_ERASE = "Effacer"
    override val DICTATION_ERASE_A11Y = "Effacer la dictée"
    override val DICTATION_ERASE_CONFIRM_TITLE = "Effacer la dictée\u00A0?"
    override val DICTATION_ERASE_CONFIRM_BODY = "Ce que vous avez dit jusqu’ici ne sera pas envoyé."
    override val DICTATION_ERASE_KEEP = "Continuer"
    override val DICTATION_SENT = "Dictée envoyée"
    override val DICTATION_ERASED = "Dictée effacée"
    override val DICTATION_ANALYZING = "Analyse de votre repas…"
    override val DICTATION_ANALYZING_DETAIL =
        "Cela prend un moment. Vous pouvez continuer ou quitter\u00A0: le résultat vous attendra dans votre journal."
    override val DICTATION_SAVED_OFFLINE = "Enregistré. L’envoi se fera dès que vous serez de nouveau en ligne."
    override val DICTATION_FAILED = "Votre repas n’a pas pu être analysé."
    override val DICTATION_NOTHING = "Rien n’a pu être ajouté."
    override val DICTATION_REVIEW = "Vérifier"
    override fun dictationSkipped(added: Int, names: String) =
        "$added ajouté${if (added == 1) "" else "s"}. Impossible d’ajouter\u00A0: $names."
    override val VOICE_DISMISS = "Masquer"
    override fun journalCaptureTitle(isPhoto: Boolean, stage: CaptureRowStage, time: String): String {
        val kind = if (isPhoto) "Photo" else "Dictée"
        return when (stage) {
            CaptureRowStage.ANALYSING -> "$kind en cours d’analyse\u00A0·\u00A0$time"
            CaptureRowStage.ANALYSED -> "$kind analysée\u00A0·\u00A0$time"
            CaptureRowStage.FAILED -> "$kind non analysée\u00A0·\u00A0$time"
        }
    }
    override val PHOTO_TAKE = "Prendre une photo"
    override val PHOTO_CHOOSE = "Choisir dans la photothèque"
    override val PHOTO_DESCRIPTION = "Ce qui a été vu"
    override val PHOTO_ERR_SAVE = "La photo n’a pas pu être enregistrée."
    override val PHOTO_ERR_CAMERA = "Aucune application appareil photo n’est disponible."
    override val PHOTO_CAMERA_DENIED_TITLE = "Accès à l’appareil photo désactivé"
    override val PHOTO_CAMERA_DENIED_BODY =
        "Autorisez l’appareil photo pour Pocket Nutrition dans les paramètres de l’application pour photographier " +
            "un repas. Vous pouvez toujours choisir une photo dans votre photothèque."
    override val VOICE_SKIP_ITEM = "Ignorer cet élément"
    override val VOICE_ADD_TO_MEAL = "Ajouter au repas"
    override val VOICE_NO_ITEMS = "Aucun aliment reconnu."
    override val VOICE_NO_CANDIDATES = "Aucun aliment proposé"
    override val VOICE_BACK = "Retour"
    override val VOICE_IMPORTING = "Recherche des aliments…"
    override val VOICE_SKIPPED_HEADING = "Éléments ignorés"
    override fun voiceSkipped(rawText: String, reason: SkipReason) = "«\u00A0$rawText\u00A0»\u00A0: " + when (reason) {
        SkipReason.NO_CANDIDATE -> "aucun aliment proposé"
        SkipReason.NOT_FOUND -> "aliment introuvable dans le catalogue"
        SkipReason.NOT_BUILDABLE -> "données insuffisantes (poids ou mode de cuisson inconnu)"
    }
    override val VOICE_CONTINUE = "Continuer"
    override val VOICE_NOTHING_ADDED = "Aucun élément n’a pu être ajouté."

    override fun error(message: String) = "Erreur\u00A0: $message"
    override fun apiError(failure: ApiException) = when (failure) {
        ApiException.Offline -> "pas de connexion internet"
        ApiException.TimedOut -> "le serveur ne répond pas"
        ApiException.Unreachable -> "le serveur est injoignable"
        is ApiException.BadStatus -> "le serveur a répondu ${failure.code}"
        ApiException.Malformed -> "réponse illisible du serveur"
    }
    override val RETRY = "Réessayer"
}
