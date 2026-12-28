// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Aujourd'hui's key figure and the "Bilan du jour" lines against the `kcal-figure`, `salt-from-sodium`,
 * `nutrient-line` and `card-lines` suites, with the same cases as iOS `TodayCardVectorTests`.
 */
class TodayCardVectorTest {

    private fun cases(name: String): List<VectorCorpus.Case> {
        val suite = VectorCorpus.load(name)
        assertEquals("$name case count disagrees with index.json", VectorCorpus.index().suites[name], suite.cases.size)
        assertTrue("the $name suite is empty", suite.cases.isNotEmpty())
        return suite.cases
    }

    private fun JsonObject.doubleOrNull(key: String): Double? =
        get(key)?.takeIf { it !is JsonNull }?.jsonPrimitive?.doubleOrNull

    @Test
    fun `kcal-figure`() {
        val mismatches = cases("kcal-figure").mapNotNull { case ->
            val got = kcalFigure(
                consumedKcal = requireNotNull(case.input.doubleOrNull("consumedKcal")),
                targetKcal = case.input.doubleOrNull("targetKcal"),
            )
            val e = case.expected.jsonObject
            val want = KcalFigure(
                kind = KcalFigure.Kind.entries.first { it.id == e.getValue("kind").jsonPrimitive.content },
                kcal = e.getValue("kcal").jsonPrimitive.int,
                consumedKcal = e.getValue("consumedKcal").jsonPrimitive.int,
                targetKcal = e["targetKcal"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.intOrNull,
            )
            if (got == want) null else "kcal-figure/${case.id}: got $got, expected $want — ${case.why}"
        }
        assertEquals("kcal-figure vectors that do not hold", emptyList<String>(), mismatches)
    }

    @Test
    fun `salt-from-sodium`() {
        val mismatches = cases("salt-from-sodium").mapNotNull { case ->
            val got = saltFromSodium(case.input.doubleOrNull("sodiumMg"))
            val want = case.expected.takeIf { it !is JsonNull }?.jsonPrimitive?.doubleOrNull
            if (got == want) null else "salt-from-sodium/${case.id}: got $got, expected $want — ${case.why}"
        }
        assertEquals("salt-from-sodium vectors that do not hold", emptyList<String>(), mismatches)
    }

    @Test
    fun `nutrient-line`() {
        val mismatches = cases("nutrient-line").mapNotNull { case ->
            val target = case.input["target"]?.takeIf { it !is JsonNull }?.jsonObject?.let {
                LineTarget(it.doubleOrNull("min"), it.doubleOrNull("max"))
            }
            val got = nutrientLine(
                lang = case.input.getValue("lang").jsonPrimitive.content,
                nutrientKey = case.input.getValue("nutrientKey").jsonPrimitive.content,
                total = case.input.doubleOrNull("total"),
                target = target,
                minimum = case.input["minimum"]?.jsonPrimitive?.boolean ?: false,
            )
            val e = case.expected.jsonObject
            val want = NutrientLine(
                text = e.getValue("text").jsonPrimitive.content,
                bar = e.getValue("bar").jsonPrimitive.boolean,
                limit = e.getValue("limit").jsonPrimitive.boolean,
            )
            if (got == want) null else "nutrient-line/${case.id}: got $got, expected $want — ${case.why}"
        }
        assertEquals("nutrient-line vectors that do not hold", emptyList<String>(), mismatches)
    }

    @Test
    fun `card-lines`() {
        val mismatches = cases("card-lines").mapNotNull { case ->
            val got = cardLines(
                case.input.getValue("chosen").jsonArray.map { it.jsonPrimitive.content },
                case.input.getValue("lang").jsonPrimitive.content,
            )
            val e = case.expected.jsonObject
            val want = CardLines(
                layout = CardLines.Layout.entries.first { it.id == e.getValue("layout").jsonPrimitive.content },
                shown = e.getValue("shown").jsonArray.map { it.jsonPrimitive.content },
                hidden = e.getValue("hidden").jsonPrimitive.int,
                more = e["more"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content,
            )
            if (got == want) null else "card-lines/${case.id}: got $got, expected $want — ${case.why}"
        }
        assertEquals("card-lines vectors that do not hold", emptyList<String>(), mismatches)
    }

    @Test
    fun `the ring stays full past the target and is absent without one`() {
        assertEquals(1215.0 / 2100.0, requireNotNull(kcalFigure(1215.0, 2100.0).ringFraction), 0.0)
        assertEquals(1.0, requireNotNull(kcalFigure(2220.0, 2100.0).ringFraction), 0.0)
        assertEquals(0.0, requireNotNull(kcalFigure(0.0, 2100.0).ringFraction), 0.0)
        assertNull(kcalFigure(1215.0, null).ringFraction)
    }
}
