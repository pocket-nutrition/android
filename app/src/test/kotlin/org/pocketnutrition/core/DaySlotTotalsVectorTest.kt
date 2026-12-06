// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Journal's day and slot figures against the `day-slot-totals`, `grouped-number` and `kcal-text` suites, as on iOS. */
class DaySlotTotalsVectorTest {

    private fun cases(name: String): List<VectorCorpus.Case> {
        val suite = VectorCorpus.load(name)
        assertEquals("$name case count disagrees with index.json", VectorCorpus.index().suites[name], suite.cases.size)
        assertTrue("the $name suite is empty", suite.cases.isNotEmpty())
        return suite.cases
    }

    private fun slot(id: String): MealSlot = requireNotNull(MealSlot.fromId(id)) { "unknown slot '$id'" }

    private fun sums(o: JsonObject) = Sums(
        meals = o.getValue("meals").jsonPrimitive.int,
        energyKcal = o.getValue("energyKcal").jsonPrimitive.int,
        proteinG = o.getValue("proteinG").jsonPrimitive.int,
        carbohydratesG = o.getValue("carbohydratesG").jsonPrimitive.int,
        fatG = o.getValue("fatG").jsonPrimitive.int,
    )

    @Test
    fun `day-slot-totals`() {
        val mismatches = cases("day-slot-totals").mapNotNull { case ->
            val meals = case.input.getValue("meals").jsonArray.map { m ->
                val o = m.jsonObject
                SlotMeal(
                    slot = slot(o.getValue("slot").jsonPrimitive.content),
                    energyKcal = o.getValue("energyKcal").jsonPrimitive.double,
                    proteinG = o.getValue("proteinG").jsonPrimitive.double,
                    carbohydratesG = o.getValue("carbohydratesG").jsonPrimitive.double,
                    fatG = o.getValue("fatG").jsonPrimitive.double,
                )
            }
            val expected = case.expected.jsonObject
            val want = DaySums(
                slots = expected.getValue("slots").jsonArray.map { s ->
                    SlotSums(slot(s.jsonObject.getValue("slot").jsonPrimitive.content), sums(s.jsonObject))
                },
                day = sums(expected.getValue("day").jsonObject),
            )
            val got = daySums(meals)
            if (got == want) null else "day-slot-totals/${case.id}: got $got, expected $want — ${case.why}"
        }
        assertEquals("day-slot-totals vectors that do not hold", emptyList<String>(), mismatches)
    }

    @Test
    fun `grouped-number`() {
        val mismatches = cases("grouped-number").mapNotNull { case ->
            val got = formatGroupedNumber(
                case.input.getValue("value").jsonPrimitive.double,
                case.input.getValue("lang").jsonPrimitive.content,
            )
            val want = case.expected.jsonPrimitive.content
            if (got == want) null else "grouped-number/${case.id}: got '$got', expected '$want' — ${case.why}"
        }
        assertEquals("grouped-number vectors that do not hold", emptyList<String>(), mismatches)
    }

    @Test
    fun `kcal-text`() {
        val mismatches = cases("kcal-text").mapNotNull { case ->
            val got = formatKcal(
                case.input.getValue("value").jsonPrimitive.int,
                case.input.getValue("lang").jsonPrimitive.content,
            )
            val want = case.expected.jsonPrimitive.content
            if (got == want) null else "kcal-text/${case.id}: got '$got', expected '$want' — ${case.why}"
        }
        assertEquals("kcal-text vectors that do not hold", emptyList<String>(), mismatches)
    }
}
