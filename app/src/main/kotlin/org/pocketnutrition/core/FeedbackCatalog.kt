// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import org.pocketnutrition.api.IngredientDetail

/** One option in a `select` input: the code sent to the server and its French label. */
data class FeedbackOption(val code: String, val fr: String)

/** The typed value an error needs. */
sealed interface FeedbackInput {
    data class Number(val suffix: String? = null) : FeedbackInput
    data class NumberUnit(val units: List<String>) : FeedbackInput
    data class Select(val options: List<FeedbackOption>) : FeedbackInput
    data class Text(val placeholder: String? = null) : FeedbackInput
}

/**
 * One error a category can report.
 *
 * [code] MUST match the API allowlist (`FeedbackController ALLOWED_CATEGORIES` / `ALLOWED_CODES`)
 * — see [FEEDBACK_CATEGORIES]. [hint] names the [MealIngredient] value shown beside the row so the
 * reporter can see what they are correcting; resolved by [feedbackCurrentValue].
 */
data class FeedbackErrorDef(
    val code: String,
    val fr: String,
    val input: FeedbackInput,
    val hint: String? = null,
)

/** One category of the guided-correction form, and the errors it groups. */
data class FeedbackCategory(val code: String, val fr: String, val errors: List<FeedbackErrorDef>)

// Closed vocabularies mirrored from contract/data/strings/fr.json's feedback.catalog.optionLists —
// do not extend any of these client-side, the server allowlist will reject an invented code anyway.

private val FOOD_GROUP_OPTIONS = listOf(
    FeedbackOption("meat", "viande"),
    FeedbackOption("fish", "poisson"),
    FeedbackOption("shellfish", "fruits de mer"),
    FeedbackOption("vegetable", "légume"),
    FeedbackOption("cereal", "céréale"),
    FeedbackOption("dairy", "produit laitier"),
    FeedbackOption("beverage", "boisson"),
    FeedbackOption("egg", "œuf"),
    FeedbackOption("fat", "matière grasse"),
    FeedbackOption("fruit", "fruit"),
    FeedbackOption("legume", "légumineuse"),
    FeedbackOption("nut_seed", "fruit à coque / graine"),
    FeedbackOption("spice_herb", "épice / herbe"),
    FeedbackOption("sweetener", "édulcorant"),
    FeedbackOption("baked_good", "produit de boulangerie"),
    FeedbackOption("sauce", "sauce"),
    FeedbackOption("processed_meat", "charcuterie"),
    FeedbackOption("prepared_dish", "plat préparé"),
    FeedbackOption("seaweed", "algue"),
    FeedbackOption("alcohol", "alcool"),
    FeedbackOption("other", "autre"),
)

private val SERVING_UNIT_OPTIONS = listOf(
    FeedbackOption("pinch", "pincée"),
    FeedbackOption("teaspoon", "cuillère à café"),
    FeedbackOption("tablespoon", "cuillère à soupe"),
    FeedbackOption("cup", "tasse"),
    FeedbackOption("handful", "poignée"),
    FeedbackOption("small_handful", "petite poignée"),
    FeedbackOption("glass", "verre"),
)

/**
 * Lowercase, French forms, used in the feedback form only — distinct from
 * `org.pocketnutrition.ui.Strings.active.cookingMethod`'s capitalised, language-aware picker labels.
 * This feedback-hint list stays French-only regardless of the active app language, matching
 * [feedbackCurrentValue]'s other hardcoded French strings.
 */
private val COOKING_METHOD_OPTIONS = listOf(
    FeedbackOption("raw", "cru"),
    FeedbackOption("boiled", "bouilli"),
    FeedbackOption("steamed", "vapeur"),
    FeedbackOption("grilled", "grillé"),
    FeedbackOption("roasted", "rôti"),
    FeedbackOption("fried", "frit"),
    FeedbackOption("cooked", "cuit (générique)"),
)

private val SERVING_MODE_OPTIONS = listOf(
    FeedbackOption("item", "à l’unité"),
    FeedbackOption("weight", "au poids"),
    FeedbackOption("volume", "au volume"),
    FeedbackOption("measure", "à la mesure"),
)

private val DISPLAY_UNIT_OPTIONS = listOf(
    FeedbackOption("g", "grammes (g)"),
    FeedbackOption("ml", "millilitres (ml)"),
)

private val RAW_COOKED_OPTIONS = listOf(
    FeedbackOption("raw", "cru"),
    FeedbackOption("cooked", "cuit"),
    FeedbackOption("both", "les deux"),
)

/**
 * The guided-correction taxonomy shown in the feedback sheet: 5 categories, each with a set of
 * common errors and the input each one needs.
 *
 * Transcribed verbatim from `contract/data/strings/fr.json`'s `feedback.catalog` — CODES ARE NOT
 * COPY: every `code` here must match the server's allowlist, or a submission built from it is
 * rejected with 400. Order is UI order.
 */
val FEEDBACK_CATEGORIES: List<FeedbackCategory> = listOf(
    FeedbackCategory(
        code = "nutrition",
        fr = "Valeurs nutritionnelles",
        errors = listOf(
            FeedbackErrorDef("energy", "Énergie", FeedbackInput.Number("kcal"), hint = "energy"),
            FeedbackErrorDef("protein", "Protéines", FeedbackInput.Number("g"), hint = "protein"),
            FeedbackErrorDef("fat", "Lipides", FeedbackInput.Number("g"), hint = "fat"),
            FeedbackErrorDef("carbs", "Glucides", FeedbackInput.Number("g"), hint = "carbs"),
            FeedbackErrorDef("fiber", "Fibres", FeedbackInput.Number("g"), hint = "fiber"),
            FeedbackErrorDef(
                "other_nutrient",
                "Autre nutriment",
                FeedbackInput.Text("ex\u00A0: vitamine C ~ 12 mg"),
            ),
        ),
    ),
    FeedbackCategory(
        code = "identity",
        fr = "Identité",
        errors = listOf(
            FeedbackErrorDef(
                "name_fr",
                "Nom (français)",
                FeedbackInput.Text("nom correct en français"),
                hint = "name_fr",
            ),
            FeedbackErrorDef(
                "name_en",
                "Nom (anglais)",
                FeedbackInput.Text("correct English name"),
                hint = "name_en",
            ),
            FeedbackErrorDef(
                "food_group",
                "Groupe alimentaire",
                FeedbackInput.Select(FOOD_GROUP_OPTIONS),
                hint = "food_group",
            ),
            FeedbackErrorDef(
                "aliases",
                "Noms alternatifs / synonymes",
                FeedbackInput.Text("ex\u00A0: poivre, poivre moulu"),
            ),
            FeedbackErrorDef(
                "wrong_ingredient",
                "Mauvais ingrédient reconnu",
                FeedbackInput.Text("le bon ingrédient serait…"),
            ),
        ),
    ),
    FeedbackCategory(
        code = "measures",
        fr = "Mesures & portions",
        errors = listOf(
            FeedbackErrorDef(
                code = "reference_weight",
                fr = "Poids de référence",
                input = FeedbackInput.NumberUnit(listOf("g", "ml")),
                hint = "reference_weight",
            ),
            FeedbackErrorDef(
                code = "serving_unit",
                fr = "Unité de mesure manquante (ex\u00A0: pincée)",
                input = FeedbackInput.Select(SERVING_UNIT_OPTIONS),
                hint = "serving_units",
            ),
            FeedbackErrorDef(
                code = "display_unit",
                fr = "Unité d’affichage",
                input = FeedbackInput.Select(DISPLAY_UNIT_OPTIONS),
                hint = "display_unit",
            ),
            FeedbackErrorDef("serving_mode", "Mode de portion", FeedbackInput.Select(SERVING_MODE_OPTIONS)),
            FeedbackErrorDef("density", "Densité", FeedbackInput.Number("g/ml")),
        ),
    ),
    FeedbackCategory(
        code = "cooking",
        fr = "Cuisson",
        errors = listOf(
            FeedbackErrorDef("yield", "Rendement après cuisson", FeedbackInput.Number("%")),
            FeedbackErrorDef(
                code = "cooking_method",
                fr = "Méthode de cuisson manquante",
                input = FeedbackInput.Select(COOKING_METHOD_OPTIONS),
                hint = "cooking_method",
            ),
            FeedbackErrorDef(
                code = "raw_cooked",
                fr = "Se mange cru / cuit",
                input = FeedbackInput.Select(RAW_COOKED_OPTIONS),
                hint = "raw_cooked",
            ),
        ),
    ),
    FeedbackCategory(
        code = "other",
        fr = "Autre / nouvelle information",
        errors = listOf(
            FeedbackErrorDef(
                "free",
                "Autre remarque",
                FeedbackInput.Text("décrivez le problème ou la nouvelle information"),
            ),
        ),
    ),
)

/**
 * The ingredient's current value for an error's [FeedbackErrorDef.hint], shown beside the error row
 * so the reporter can see what they would be correcting. Mirrors the sandbox's `currentValue()`.
 *
 * The first five hints resolve from [item] alone — data the row already holds from
 * `/ingredients/search`, so they render instantly and never depend on [detail]. The nutrition/identity
 * hints below need the fuller `GET /ingredients/{id}` payload the row never fetched on its own, so
 * they resolve from [detail] instead and are simply absent (not an error) until it loads — [detail]
 * defaults to `null` for exactly that "not fetched yet" case. These hint codes are a client-only
 * rendering aid: unlike the first five, they are not declared in the shared `fr.json` catalog's `hint`
 * field, because nothing here is ever sent to the server — only `category`/`code`/`value`/`unit` are.
 */
fun feedbackCurrentValue(hint: String?, item: MealIngredient, detail: IngredientDetail? = null): String? =
    when (hint) {
        "reference_weight" -> "${Math.round(item.basePortionG)} g"
        "display_unit" -> item.displayUnit
        "serving_units" ->
            if (item.servingUnits.isEmpty()) "aucune" else item.servingUnits.joinToString(", ") { pickLocalized(it.labels, "fr") ?: it.unit }
        "raw_cooked" -> item.canEatRaw?.let { if (it) "cru possible" else "cuisson requise" }
        "cooking_method" -> item.cookingMethod
        "energy" -> detail?.referenceNutrition?.energyKcal?.let { "${Math.round(it)} kcal" }
        "protein" -> detail?.referenceNutrition?.proteinG?.let { "${Math.round(it)} g" }
        "fat" -> detail?.referenceNutrition?.fatG?.let { "${Math.round(it)} g" }
        "carbs" -> detail?.referenceNutrition?.carbohydratesG?.let { "${Math.round(it)} g" }
        "fiber" -> detail?.referenceNutrition?.fiberG?.let { "${Math.round(it)} g" }
        // A strict lookup, not `pickLocalized`: this hint asks specifically "what French/English
        // name does Knowledge have", and `pickLocalized`'s fallback would show the other language's
        // name mislabelled — the opposite of what the hint is asking.
        "name_fr" -> detail?.names?.firstOrNull { it.lang == "fr" }?.text
        "name_en" -> detail?.names?.firstOrNull { it.lang == "en" }?.text
        "food_group" -> detail?.foodGroup
        else -> null
    }

/**
 * The deck's `en` and `placeholderEn` for every French label and placeholder of the catalog, keyed by
 * the French text. Codes are what the server receives; these only change what is shown.
 */
val FEEDBACK_ENGLISH: Map<String, String> = mapOf(
    "Valeurs nutritionnelles" to "Nutrition values",
    "Énergie" to "Energy",
    "Protéines" to "Protein",
    "Lipides" to "Fat",
    "Glucides" to "Carbohydrates",
    "Fibres" to "Fibre",
    "Autre nutriment" to "Other nutrient",
    "ex\u00A0: vitamine C ~ 12 mg" to "e.g. vitamin C ~ 12 mg",
    "Identité" to "Identity",
    "Nom (français)" to "Name (French)",
    "nom correct en français" to "correct French name",
    "Nom (anglais)" to "Name (English)",
    "correct English name" to "correct English name",
    "Groupe alimentaire" to "Food group",
    "Noms alternatifs / synonymes" to "Other names / synonyms",
    "ex\u00A0: poivre, poivre moulu" to "e.g. pepper, ground pepper",
    "Mauvais ingrédient reconnu" to "Wrong food recognised",
    "le bon ingrédient serait…" to "the right food would be…",
    "Mesures & portions" to "Measures & portions",
    "Poids de référence" to "Reference weight",
    "Unité de mesure manquante (ex\u00A0: pincée)" to "Missing measure (e.g. pinch)",
    "Unité d’affichage" to "Display unit",
    "Mode de portion" to "Portion mode",
    "Densité" to "Density",
    "Cuisson" to "Cooking",
    "Rendement après cuisson" to "Weight after cooking",
    "Méthode de cuisson manquante" to "Missing cooking method",
    "Se mange cru / cuit" to "Eaten raw / cooked",
    "Autre / nouvelle information" to "Other / new information",
    "Autre remarque" to "Other remark",
    "décrivez le problème ou la nouvelle information" to "describe the problem or the new information",
    "pincée" to "pinch",
    "cuillère à café" to "teaspoon",
    "cuillère à soupe" to "tablespoon",
    "tasse" to "cup",
    "poignée" to "handful",
    "petite poignée" to "small handful",
    "verre" to "glass",
    "viande" to "meat",
    "poisson" to "fish",
    "fruits de mer" to "shellfish",
    "légume" to "vegetable",
    "céréale" to "cereal",
    "produit laitier" to "dairy",
    "boisson" to "drink",
    "œuf" to "egg",
    "matière grasse" to "fat",
    "fruit" to "fruit",
    "légumineuse" to "legume",
    "fruit à coque / graine" to "nut / seed",
    "épice / herbe" to "spice / herb",
    "édulcorant" to "sweetener",
    "produit de boulangerie" to "baked good",
    "sauce" to "sauce",
    "charcuterie" to "cured meat",
    "plat préparé" to "prepared dish",
    "algue" to "seaweed",
    "alcool" to "alcohol",
    "autre" to "other",
    "cru" to "raw",
    "bouilli" to "boiled",
    "vapeur" to "steamed",
    "grillé" to "grilled",
    "rôti" to "roasted",
    "frit" to "fried",
    "cuit (générique)" to "cooked (generic)",
    "à l’unité" to "by the piece",
    "au poids" to "by weight",
    "au volume" to "by volume",
    "à la mesure" to "by the measure",
    "grammes (g)" to "grams (g)",
    "millilitres (ml)" to "millilitres (ml)",
    "cuit" to "cooked",
    "les deux" to "both",
)

/** A catalog label or placeholder in the given language ("en" or "fr"). */
fun feedbackText(french: String, language: String): String =
    if (language == "en") FEEDBACK_ENGLISH[french] ?: french else french
