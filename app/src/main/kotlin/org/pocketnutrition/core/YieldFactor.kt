// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

/** A cooking method's cooked/raw weight ratio, and whether Knowledge measured it for that method. */
data class ResolvedYield(
    val factor: Double,
    /** True when the factor was borrowed from another method rather than measured for this one. */
    val estimated: Boolean,
)

/** Same kind of cooking, closest first: water-based or dry heat. Pinned by the `resolve-yield` suite. */
private val NEAREST_METHODS: Map<String, List<String>> = mapOf(
    "boiled" to listOf("steamed"),
    "steamed" to listOf("boiled"),
    "grilled" to listOf("roasted", "fried"),
    "roasted" to listOf("grilled", "fried"),
    "fried" to listOf("grilled", "roasted"),
)

/**
 * Resolves a cooking method's yield from what Knowledge provides, and only from that.
 *
 * The order is load-bearing:
 *
 * 1. `raw` means no conversion, answered before any lookup, even when the food carries yields.
 * 2. The method's own key is measured. The server files a generic `cooked` yield under the food's
 *    default method too, so rice's 2.23 answers `boiled` here.
 * 3. The nearest method of the same kind (steamed for boiled, roasted for grilled…) is borrowed,
 *    marked estimated: rice weighed after steaming is not raw rice.
 * 4. The generic `cooked` key is the last estimate.
 * 5. Nothing: null. A missing yield is a gap to report through the feedback channel and fix in
 *    Knowledge, and the row then offers no "weighed after cooking" choice.
 *
 * Mirrors `resolve_yield` in the ml router and is pinned by the `resolve-yield` suite of the shared
 * behavioural corpus — see ResolveYieldVectorTest.
 */
fun resolveYield(yieldFactors: Map<String, Double>, method: String): ResolvedYield? {
    if (method == "raw") return ResolvedYield(1.0, estimated = false)
    yieldFactors[method]?.takeIf { it > 0 }?.let { return ResolvedYield(it, estimated = false) }
    for (nearest in NEAREST_METHODS[method].orEmpty()) {
        yieldFactors[nearest]?.takeIf { it > 0 }?.let { return ResolvedYield(it, estimated = true) }
    }
    yieldFactors["cooked"]?.takeIf { it > 0 }?.let {
        return ResolvedYield(it, estimated = method != "cooked")
    }
    return null
}

/**
 * The factor weight conversions multiply by: [resolveYield]'s, or 1 (no conversion) when Knowledge has
 * no yield. Pinned by the `yield-factor` suite of the shared corpus — see YieldFactorVectorTest.
 */
fun resolveYieldFactor(yieldFactors: Map<String, Double>, method: String): Double =
    resolveYield(yieldFactors, method)?.factor ?: 1.0
