// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.api

import org.pocketnutrition.core.IngredientSuggestion
import org.pocketnutrition.core.RecipeComponent
import org.pocketnutrition.core.LocalizedText
import org.pocketnutrition.core.ReportRefusedException
import org.pocketnutrition.core.ServingUnit
import org.pocketnutrition.core.classifyReportRefusal
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.pocketnutrition.core.nutrientTotals
import org.pocketnutrition.core.strings.AppTexts

// The two endpoints the app needs, and the shapes they exchange. Transcribed from the vendored
// contract/data/openapi.patched.json rather than from a live response, so a field the server stops
// sending fails to decode here instead of quietly becoming null somewhere in a composable.
//
// WHY HttpURLConnection AND NOT OkHttp OR KTOR
// This module has four dependencies and a version catalogue whose comment says every version is
// declared in one place. Adding an HTTP stack for two GET/POST calls against one host is not worth
// that; HttpURLConnection is in the platform, and kotlinx.serialization — already a dependency, and
// already annotated in the catalogue as "later the API responses" — does the decoding. Revisit when
// the app needs interceptors, connection reuse across screens, or streaming.

// IngredientSuggestion, RecipeComponent, AddItem and MealIngredient now live in the core package,
// because build-meal-ingredient, apply-method-change and unpack-recipe all take those shapes as input.
// They sat here while those three suites were unported, which read as a layering decision but was only
// ever an ordering one.

/** One item of a `POST /nutrition` request body. */
@Serializable
data class FoodItemRequest(
    val name: String?,
    val quantity: Double,
    val unit: String,
    val cookingMethod: String,
    val measuredState: String,
    val ingredientId: String?,
)

/**
 * One item of a `POST /nutrition` response.
 *
 * Carries all 25 nutrient fields of `NutritionalProfileResponse` so a saved meal keeps everything the
 * engine computed (see [nutrients]); the results screen still renders only the macros. A nutrient the
 * server has no figure for is null, never 0.
 */
@Serializable
data class NutritionalProfile(
    val name: String,
    val quantity: Double,
    val unit: String,
    val cookingMethod: String,
    val measuredState: String,
    val energyKcal: Double? = null,
    val proteinG: Double? = null,
    val fatG: Double? = null,
    val carbohydratesG: Double? = null,
    val fiberG: Double? = null,
    val sugarsG: Double? = null,
    val waterG: Double? = null,
    val calciumMg: Double? = null,
    val ironMg: Double? = null,
    val magnesiumMg: Double? = null,
    val sodiumMg: Double? = null,
    val vitaminCMg: Double? = null,
    val saturatedFatG: Double? = null,
    val monounsaturatedFatG: Double? = null,
    val polyunsaturatedFatG: Double? = null,
    val cholesterolMg: Double? = null,
    val potassiumMg: Double? = null,
    val phosphorusMg: Double? = null,
    val zincMg: Double? = null,
    val vitaminAUg: Double? = null,
    val vitaminDUg: Double? = null,
    val vitaminB6Mg: Double? = null,
    val vitaminB12Ug: Double? = null,
    val niacinMg: Double? = null,
    val alcoholG: Double? = null,
    /**
     * False when the server could not compute this item (source "unavailable"): every one
     * of its nutrients is unknown, whatever the macros say (zeros before contract 3.0.0), so it adds nothing to
     * a total and makes it a minimum. Defaults to true for a server that predates the field.
     */
    val available: Boolean = true,
    /**
     * Client-side only, never in a server response: a quick-add row (an energy figure the person typed).
     * Every nutrient but energy is unknown.
     */
    val isQuickAdd: Boolean = false,
) {
    /** Every known nutrient of this item, keyed by API field name; unknown ones are absent. */
    fun nutrients(): Map<String, Double> {
        if (!available) return emptyMap()
        return nutrientTotals(
            mapOf(
                "energyKcal" to energyKcal, "proteinG" to proteinG, "fatG" to fatG,
                "carbohydratesG" to carbohydratesG, "fiberG" to fiberG, "waterG" to waterG,
                "sugarsG" to sugarsG, "calciumMg" to calciumMg, "ironMg" to ironMg,
                "magnesiumMg" to magnesiumMg, "sodiumMg" to sodiumMg, "vitaminCMg" to vitaminCMg,
                "saturatedFatG" to saturatedFatG, "monounsaturatedFatG" to monounsaturatedFatG,
                "polyunsaturatedFatG" to polyunsaturatedFatG, "cholesterolMg" to cholesterolMg,
                "potassiumMg" to potassiumMg, "phosphorusMg" to phosphorusMg, "zincMg" to zincMg,
                "vitaminAUg" to vitaminAUg, "vitaminDUg" to vitaminDUg, "vitaminB6Mg" to vitaminB6Mg,
                "vitaminB12Ug" to vitaminB12Ug, "niacinMg" to niacinMg, "alcoholG" to alcoholG,
            ),
        )
    }

    companion object {
        /** The synthetic answer for a quick-add row: energy only, never sent to the server. */
        fun quickAdd(label: String, kcal: Double) = NutritionalProfile(
            name = label, quantity = kcal, unit = "kcal", cookingMethod = "", measuredState = "",
            energyKcal = kcal, isQuickAdd = true,
        )
    }
}

@Serializable
private data class ReportErrorBody(val error: String? = null)

/** One correction inside a `POST /feedback` request body. */
@Serializable
data class FeedbackCorrection(
    val category: String,
    val code: String,
    val value: String? = null,
    val unit: String? = null,
)

/**
 * A `POST /feedback` request body: the ingredient being reported, its corrections and/or a free
 * comment, and the cooking context the report was made from.
 *
 * [ingredientId] is the food on screen, and the server stores the report on it: the name alone can mean
 * another food ("raisin" is grapes in French, raisins in English). It is null only when
 * there is no such food, as for a barcode the catalogue does not hold. [name] is what the user saw.
 *
 * [cookingMethod], [measuredState] and [source] are omitted rather than sent as empty strings when
 * unknown at the call site — a client-minted value is worse than an absent optional field, same
 * rule the sandbox's `postFeedback` follows.
 *
 * [sourceSurface] tells triage which client a report came from. It is always encoded
 * ([EncodeDefault]): the shared [json] instance omits default values, and a report without it is
 * stored under the server's fallback, which is not this app.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class FeedbackRequest(
    val name: String,
    val corrections: List<FeedbackCorrection>,
    val comment: String? = null,
    val cookingMethod: String? = null,
    val measuredState: String? = null,
    val source: String? = null,
    val ingredientId: String? = null,
    @EncodeDefault val sourceSurface: String = SOURCE_SURFACE,
) {
    companion object {
        /** One of the API's allowed surfaces (`FeedbackController.ALLOWED_SOURCE_SURFACES`). */
        const val SOURCE_SURFACE = "android"
    }
}

/** Reference macro-nutrient values per 100 g, inside a `GET /ingredients/{id}` response. */
@Serializable
data class ReferenceNutrition(
    val energyKcal: Double? = null,
    val proteinG: Double? = null,
    val fatG: Double? = null,
    val carbohydratesG: Double? = null,
    val fiberG: Double? = null,
)

/**
 * A `GET /ingredients/{id}` response: the knowledge-base detail behind one ingredient or product —
 * the current known values the feedback form shows beside a correction row. Only the fields the
 * feedback sheet reads are kept; see [ReferenceNutrition] for the same rule.
 *
 * [names] replaced the old fixed `nameFr`/`nameEn` fields in contract 2.0.0 — a generic
 * `List<LocalizedText>` rather than a field pair, so a third language never needs another field
 * added here. Resolve a specific language with `pickLocalized(names, preferring = ...)`.
 */
@Serializable
data class IngredientDetail(
    val ingredientId: String,
    val names: List<LocalizedText> = emptyList(),
    val aliases: List<LocalizedText> = emptyList(),
    val foodGroup: String? = null,
    val referenceWeightG: Double? = null,
    val displayUnit: String? = null,
    val servingUnits: List<ServingUnit> = emptyList(),
    val canEatRaw: Boolean? = null,
    val canEatCooked: Boolean? = null,
    val typicalState: String? = null,
    val referenceNutrition: ReferenceNutrition? = null,
    // Since contract 4.1.0: what a search result carries, with the same defaults.
    val servingG: Double? = null,
    val portionMeasuredState: String? = null,
    val yieldFactors: Map<String, Double>? = null,
    val servingMode: String? = null,
    val brand: String? = null,
    val productType: String? = null,
    val imageUrl: String? = null,
    val recipeComponents: List<RecipeComponent>? = null,
)

/**
 * Failures a caller can act on differently, rather than one opaque exception.
 *
 * None of them carries user-facing wording. The copy deck puts a message in front of the user after
 * `errors.prefix` ("Erreur : {message}" / "Error: {message}"), so that message has to be in the
 * language of the screen: `AppTexts.failureText` words each case, and the text here is for logs only.
 */
sealed class ApiException(message: String) : Exception(message) {
    object Offline : ApiException("offline")
    object TimedOut : ApiException("timed out")
    /** The host refused the connection or could not be connected to: the phone is online, the server is not. */
    object Unreachable : ApiException("unreachable")
    class BadStatus(val code: Int) : ApiException("status $code")
    object Malformed : ApiException("malformed response")
}

/**
 * What a barcode lookup found: the product, and whether the catalogue holds nutrient values for it.
 * Without values the product can still be added, and its row says so.
 */
data class BarcodeProduct(val suggestion: IngredientSuggestion, val hasValues: Boolean)

@Serializable
private data class BarcodeAvailability(val nutrition: Nutrition? = null) {
    @Serializable
    data class Nutrition(val available: Boolean = true)
}

/** Client for the public Pocket Nutrition API. */
object PocketNutritionApi {

    /**
     * The official Pocket Nutrition API, used unless a contributor points the app at their own
     * server via [ApiSettings] (Paramètres › Serveurs › Données nutritionnelles). No build flavour: the
     * override is entirely a runtime setting in the shipped app, which is what makes a separate
     * staging-pointed build unnecessary.
     */
    const val DEFAULT_BASE_URL = "https://api.pocketnutrition.org"

    /**
     * What every request actually goes to. Read fresh at each call site rather than cached — a change
     * made from `AboutScreen` must take effect on the very next request, not after the app relaunches.
     */
    private val baseUrl: String
        get() = ApiSettings.baseUrl

    /** A phone on a weak connection should get a retryable error, not a hang. */
    private const val TIMEOUT_MS = 15_000

    /**
     * How many ingredient phrases the server split the query into. Documented by the contract overlay
     * because springdoc omits response headers, which is why no generated client exposes it.
     */
    private const val SEGMENT_COUNT_HEADER = "X-Segment-Count"

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * A search response, rows and segment count together.
     *
     * The count travels with the rows because it **cannot be derived from them**, and it cannot be
     * derived from the query either: the server segments with greedy longest-match probes against the
     * search index, so `pomme de terre` is one term while `riz poulet pomme` is three. A client counting
     * spaces would offer a multi-select for a single potato.
     *
     * `segmentCount` defaults to 1 when the header is absent or unparseable. That default is
     * load-bearing rather than defensive: an older deployment, or a proxy that strips the header, must
     * degrade to single-add behaviour rather than to a multi-select nobody can confirm. Same
     * tolerant-reader rule the contract already states for enum values, applied to a header.
     */
    data class SearchResponse(val rows: List<IngredientSuggestion>, val segmentCount: Int)

    /**
     * `GET /ingredients/search`. A blank query returns an empty result without calling the server: the
     * field fires as the user types, and `q` is required by the spec.
     *
     * `lang` is an explicit parameter, read by the caller from [org.pocketnutrition.api.LanguageSettings]
     * before this suspend function is entered, rather than read here — this function runs its network
     * call on [Dispatchers.IO] via [requestWithHeaders], and passing a plain `String` in avoids any
     * question about reading mutable settings state from a background thread.
     */
    suspend fun search(query: String, lang: String, limit: Int = 12): SearchResponse {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return SearchResponse(emptyList(), segmentCount = 1)
        val encoded = java.net.URLEncoder.encode(trimmed, "UTF-8")
        val url = "$baseUrl/ingredients/search?q=$encoded&lang=$lang&limit=$limit"
        val raw = requestWithHeaders("GET", url, body = null, wantedHeaders = setOf(SEGMENT_COUNT_HEADER))
        return SearchResponse(
            rows = decodeSearchRows(raw.body),
            segmentCount = raw.headers[SEGMENT_COUNT_HEADER]?.toIntOrNull()?.takeIf { it > 0 } ?: 1,
        )
    }

    /**
     * `POST /nutrition`. The whole meal goes in one body, which is what the endpoint takes and what
     * keeps a multi-item meal to a single round trip.
     */
    suspend fun analyse(items: List<FoodItemRequest>): List<NutritionalProfile> {
        val body = json.encodeToString(items)
        return decodeNutritionProfiles(request("POST", "$baseUrl/nutrition", body))
    }

    /** A `200` body of `GET /ingredients/search`; see [decodeOrMalformed]. */
    internal fun decodeSearchRows(payload: String): List<IngredientSuggestion> =
        decodeOrMalformed { json.decodeFromString(payload) }

    /** A `200` body of `POST /nutrition`; see [decodeOrMalformed]. */
    internal fun decodeNutritionProfiles(payload: String): List<NutritionalProfile> =
        decodeOrMalformed { json.decodeFromString(payload) }

    /**
     * Runs a decode and maps an unreadable body to [ApiException.Malformed].
     *
     * The decode must happen inside this mapping, not after [request] returns: a 2xx body that is not
     * ours (a captive portal, a proxy page, a server change) would otherwise escape as a raw
     * [SerializationException], and its English library message would reach the error banner.
     * `IllegalArgumentException` is caught too because kotlinx reports a missing required field or a
     * type mismatch through that supertype in some versions.
     */
    private inline fun <T> decodeOrMalformed(decode: () -> T): T =
        try {
            decode()
        } catch (e: SerializationException) {
            throw ApiException.Malformed
        } catch (e: IllegalArgumentException) {
            throw ApiException.Malformed
        }

    /**
     * `POST /feedback`. The response body is an untyped bag (`additionalProperties: string`) that
     * nothing here reads, so the call reports success or throws rather than decoding a value.
     *
     * [token] is the vault's one-hour token, never the device key. A refusal is a [ReportRefusedException].
     */
    suspend fun submitFeedback(feedback: FeedbackRequest, token: String, vaultUrl: String) =
        postReport("$baseUrl/feedback", encodeFeedback(feedback), token, vaultUrl)

    /** Kept apart from [request]: the refusal's `error` and `Retry-After` say what to tell the person. */
    internal suspend fun postReport(url: String, body: String, token: String, vaultUrl: String): Unit = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            // A redirect would carry the token elsewhere.
            instanceFollowRedirects = false
            doOutput = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("X-Vault-Url", vaultUrl)
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            if (status !in 200..299) {
                val refusal = connection.errorStream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
                throw ReportRefusedException(
                    classifyReportRefusal(status, reportErrorCode(refusal), connection.getHeaderField("Retry-After")),
                )
            }
        } catch (e: IOException) {
            throw transportFailure(e)
        } finally {
            connection.disconnect()
        }
    }

    /** `error` of a refusal's body, null when the body is not one (a proxy's page). */
    private fun reportErrorCode(body: String): String? =
        try {
            json.decodeFromString<ReportErrorBody>(body).error
        } catch (_: IllegalArgumentException) {
            null
        }

    /** The exact `POST /feedback` body, kept separate so a test can pin what goes on the wire. */
    internal fun encodeFeedback(feedback: FeedbackRequest): String = json.encodeToString(feedback)

    /**
     * `GET /ingredients/barcode/{ean13}`. `null` means the barcode is not in the Open Food Facts
     * catalogue — an expected, distinct outcome the spec documents on its own 404 response, not a
     * server error, which is why this does not throw [ApiException.BadStatus] for it.
     *
     * `HttpURLConnection.getInputStream()` throws `FileNotFoundException` for any 4xx/5xx status; the
     * body for those comes from `getErrorStream()` instead. Every other method in this object avoids
     * needing to know that, because none of them ever reads a body off a non-2xx response — this is
     * the first one that does, since the 404 body here carries the same shape as the 200 body (per the
     * contract) rather than being discarded.
     *
     * The product decodes straight into the existing [IngredientSuggestion]; see [decodeBarcodeProduct]
     * for the one thing read from the `nutrition` the response schema
     * (`IngredientSuggestionWithNutrition`) adds on top.
     */
    suspend fun lookupBarcode(ean13: String, lang: String): BarcodeProduct? = withContext(Dispatchers.IO) {
        val encoded = java.net.URLEncoder.encode(ean13, "UTF-8")
        val url = "$baseUrl/ingredients/barcode/$encoded?lang=$lang"
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        try {
            val status = connection.responseCode
            if (status != 404 && status !in 200..299) throw ApiException.BadStatus(status)
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val payload = stream.use { it.readBytes().toString(Charsets.UTF_8) }
            if (status == 404) null else decodeBarcodeProduct(payload)
        } catch (e: SerializationException) {
            throw ApiException.Malformed
        } catch (e: IOException) {
            throw transportFailure(e)
        } finally {
            connection.disconnect()
        }
    }

    /**
     * A `200` body of `GET /ingredients/barcode/{ean13}`. Only `ingredientId`/`label` are required of
     * the product, everything else is nullable or defaulted. Of its `nutrition`, only `available` is
     * read: the server sets it to false for a product the catalogue knows by name but holds no values
     * for. A response without it counts as available, as [NutritionalProfile.available] does.
     */
    internal fun decodeBarcodeProduct(payload: String): BarcodeProduct = BarcodeProduct(
        suggestion = json.decodeFromString<IngredientSuggestion>(payload),
        hasValues = json.decodeFromString<BarcodeAvailability>(payload).nutrition?.available ?: true,
    )

    /**
     * `GET /ingredients/{id}`. `null` means the id is unknown to the server — an expected outcome
     * (the feedback sheet treats it as "no extra hints available", not an error), same reasoning
     * and same 404-carries-no-body shape as [lookupBarcode].
     */
    suspend fun ingredientDetail(id: String, lang: String? = null): IngredientDetail? = withContext(Dispatchers.IO) {
        val encoded = java.net.URLEncoder.encode(id, "UTF-8")
        val url = "$baseUrl/ingredients/$encoded" + lang?.let { "?lang=" + java.net.URLEncoder.encode(it, "UTF-8") }.orEmpty()
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        try {
            val status = connection.responseCode
            if (status != 404 && status !in 200..299) throw ApiException.BadStatus(status)
            if (status == 404) return@withContext null
            val payload = connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            json.decodeFromString<IngredientDetail>(payload)
        } catch (e: SerializationException) {
            throw ApiException.Malformed
        } catch (e: IOException) {
            throw transportFailure(e)
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun request(method: String, url: String, body: String?): String =
        requestWithHeaders(method, url, body).body

    /** A response body plus the headers a caller asked to keep. */
    private data class RawResponse(val body: String, val headers: Map<String, String>)

    /**
     * The same transport as [request], returning the headers listed in [wantedHeaders] alongside the body.
     *
     * Split out rather than making every caller deal with headers: only search needs one. The headers are
     * read **inside** the try, before the `finally` calls `disconnect()` — `getHeaderField` on a
     * disconnected connection returns null with no error, so reading them afterwards would silently
     * produce a client that always behaves as though the server sent nothing.
     */
    private suspend fun requestWithHeaders(
        method: String,
        url: String,
        body: String?,
        wantedHeaders: Set<String> = emptySet(),
    ): RawResponse =
        withContext(Dispatchers.IO) {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
            }
            try {
                if (body != null) {
                    connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
                val status = connection.responseCode
                if (status !in 200..299) throw ApiException.BadStatus(status)
                val headers = wantedHeaders.mapNotNull { name ->
                    connection.getHeaderField(name)?.let { name to it }
                }.toMap()
                val payload = connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
                RawResponse(payload, headers)
            } catch (e: SerializationException) {
                throw ApiException.Malformed
            } catch (e: IOException) {
                // Mapped rather than rethrown: these are the cases a user can act on, and they are
                // the ones that reach the error banner.
                throw transportFailure(e)
            } finally {
                connection.disconnect()
            }
        }
}
