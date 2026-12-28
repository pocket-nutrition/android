// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Asserts [resolveYield] against the `resolve-yield` suite of the shared corpus. Exact
 * equality, as for `yield-factor`: the function selects a Knowledge value, it does no arithmetic.
 */
class ResolveYieldVectorTest {

    @Test
    fun `every resolve-yield vector holds`() {
        val suite = VectorCorpus.load("resolve-yield")

        assertEquals(
            "resolve-yield suite case count disagrees with index.json",
            VectorCorpus.index().suites["resolve-yield"],
            suite.cases.size,
        )

        val mismatches = suite.cases.mapNotNull { case ->
            val factors = requireNotNull(case.input["yieldFactors"]).jsonObject
                .mapValues { (_, element) -> element.jsonPrimitive.double }
            val method = requireNotNull(case.input["method"]).jsonPrimitive.content
            val expected = if (case.expected == JsonNull) {
                null
            } else {
                val obj = case.expected.jsonObject
                ResolvedYield(
                    factor = requireNotNull(obj["factor"]).jsonPrimitive.double,
                    estimated = requireNotNull(obj["estimated"]).jsonPrimitive.boolean,
                )
            }
            val actual = resolveYield(factors, method)
            if (actual == expected) {
                null
            } else {
                "resolve-yield/${case.id}: ($factors, \"$method\") -> $actual, expected $expected — ${case.why}"
            }
        }
        assertEquals("resolve-yield vectors that do not hold", emptyList<String>(), mismatches)
    }
}
