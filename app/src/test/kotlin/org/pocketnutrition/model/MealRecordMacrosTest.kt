// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.core.MealSlot

/**
 * The vault meal record with per-food `macros`, against `meal-record/meal-record-macros.json`: the same file,
 * byte for byte, as iOS's `Tests/PocketNutritionCoreTests/Fixtures/meal-record-macros.json` and the web viewer's
 * `test/fixtures/meal-record-macros.json`, so every client reads and writes one format. Each record goes the app's whole way: decoded, made a [SavedMeal], made a record again, encoded.
 */
class MealRecordMacrosTest {

    private val fixture: JsonObject = Json.parseToJsonElement(
        checkNotNull(javaClass.classLoader?.getResource("meal-record/meal-record-macros.json")).readText(),
    ).jsonObject

    private val cases: List<JsonObject> = fixture.getValue("cases").jsonArray.map { it.jsonObject }

    private fun macros(m: Macros?): Map<String, Double?>? = m?.let {
        mapOf("energy_kcal" to it.energyKcal, "protein_g" to it.proteinG, "carbohydrates_g" to it.carbohydratesG, "fat_g" to it.fatG)
    }

    private fun expectedMacros(element: JsonElement): Map<String, Double>? =
        if (element is JsonNull) null else element.jsonObject.mapValues { it.value.jsonPrimitive.doubleOrNull!! }

    /** JSON equality with keys in any order and 150 equal to 150.0, which is how the two apps' encoders differ. */
    private fun same(a: JsonElement, b: JsonElement): Boolean = when {
        a is JsonObject && b is JsonObject -> a.keys == b.keys && a.all { (key, value) -> same(value, b.getValue(key)) }
        a is JsonArray && b is JsonArray -> a.size == b.size && a.indices.all { same(a[it], b[it]) }
        a is JsonPrimitive && b is JsonPrimitive -> when {
            a.isString || b.isString -> a.isString && b.isString && a.content == b.content
            a.booleanOrNull != null || b.booleanOrNull != null -> a.booleanOrNull == b.booleanOrNull
            else -> a.doubleOrNull != null && a.doubleOrNull == b.doubleOrNull
        }
        else -> a == b
    }

    @Test
    fun `the shared fixture covers v2 without and with per-food macros, a legacy v3, and a newer version`() {
        assertEquals(
            listOf("v2-without-macros", "v2-with-macros", "v3-legacy-read", "v4-is-left-alone"),
            cases.map { it.getValue("id").jsonPrimitive.content },
        )
    }

    @Test
    fun `each readable record opens with the expected per-food macros and is written back as v2`() {
        for (case in cases.filter { "error" !in it }) {
            val id = case.getValue("id").jsonPrimitive.content
            val recordId = case.getValue("recordId").jsonPrimitive.content
            val read = MealRecords.decode(case.getValue("record").toString(), recordId)
            assertTrue("$id: $read", read is RecordRead.Ok)
            val meal = checkNotNull((read as RecordRead.Ok).payload.toSavedMeal()) { id }
            assertEquals(id, case.getValue("itemMacros").jsonArray.map(::expectedMacros), meal.items.map { macros(it.macros) })

            val written = MealRecords.encode(meal.toRecord())
            assertTrue("$id: $written", same(Json.parseToJsonElement(written), case.getValue("rewritten")))
            val reread = MealRecords.decode(written, recordId) as RecordRead.Ok
            assertEquals(id, 2, reread.payload.version)
            assertEquals("$id: round trip", meal, reread.payload.toSavedMeal())
        }
    }

    @Test
    fun `a record from a newer version is refused, not rewritten`() {
        for (case in cases.filter { "error" in it }) {
            val version = case.getValue("errorVersion").jsonPrimitive.int
            assertEquals(
                RecordRead.UnsupportedVersion<MealRecordPayload>(version),
                MealRecords.decode(case.getValue("record").toString(), case.getValue("recordId").jsonPrimitive.content),
            )
        }
    }

    @Test
    fun `the local pending mark stays v2, is written only as true and survives the round trip`() {
        val meal = SavedMeal(
            id = MEAL_ID, savedAtEpochMs = 1_000L, updatedAtEpochMs = 2_000L, items = emptyList(), totals = Macros.Zero,
            slot = MealSlot.LUNCH, pending = true,
        )
        val written = MealRecords.encode(meal.toRecord())
        val json = Json.parseToJsonElement(written).jsonObject
        assertTrue(json.getValue("v").jsonPrimitive.int == 2 && json.getValue("pending").jsonPrimitive.booleanOrNull == true)
        val read = MealRecords.decode(written, MEAL_ID) as RecordRead.Ok
        assertTrue(checkNotNull(read.payload.toSavedMeal()).isPending)
        val plain = Json.parseToJsonElement(MealRecords.encode(meal.copy(pending = null).toRecord())).jsonObject
        assertFalse("pending" in plain)
    }

    @Test
    fun `a multi-food record from before one record per food stays editable and deletable`() {
        val case = cases.first { it.getValue("id").jsonPrimitive.content == "v2-with-macros" }
        val recordId = case.getValue("recordId").jsonPrimitive.content
        val read = MealRecords.decode(case.getValue("record").toString(), recordId) as RecordRead.Ok
        val meal = checkNotNull(read.payload.toSavedMeal())
        assertFalse(meal.isPending)
        val utc = ZoneOffset.UTC
        assertEquals(4, slotFoods(listOf(meal), MealSlot.LUNCH, utc).size)

        val rice = meal.items[1].copy(quantityG = 200.0)
        val edit = checkNotNull(editingFood(rice, meal, 2_000_000_000_000L, SPLIT_ID, utc))
        assertTrue(edit.isExact && edit.upserts.map { it.id } == listOf(meal.id, SPLIT_ID))
        assertEquals(3, edit.upserts[0].items.size)
        assertEquals(listOf(200.0), edit.upserts[1].items.map { it.quantityG })
        for (record in edit.upserts) {
            val reread = MealRecords.decode(MealRecords.encode(record.toRecord()), record.id) as RecordRead.Ok
            assertEquals(record, reread.payload.toSavedMeal())
        }

        val delete = checkNotNull(removingFood(meal.items[1].id, meal, 2_000_000_000_000L))
        assertTrue(delete.isExact && delete.upserts[0].items.size == 3)
        assertEquals(checkNotNull(meal.totals.energyKcal) - 235.50133361515145, checkNotNull(delete.upserts[0].totals.energyKcal), 1e-9)
    }

    private companion object {
        const val MEAL_ID = "5f0c1d3e-9999-4a4a-9b9b-00000000000a"
        const val SPLIT_ID = "5f0c1d3e-9999-4a4a-9b9b-00000000000b"
    }
}
