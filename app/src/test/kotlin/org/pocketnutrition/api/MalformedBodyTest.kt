// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** A 2xx body that is not ours must surface as [ApiException.Malformed], never as a library error. */
class MalformedBodyTest {

    private val portalPage = "<html><body>Please log in to the Wi-Fi</body></html>"

    @Test
    fun `an unreadable nutrition answer is Malformed`() {
        assertThrows(ApiException.Malformed::class.java) {
            PocketNutritionApi.decodeNutritionProfiles(portalPage)
        }
    }

    @Test
    fun `a nutrition answer of the wrong shape is Malformed`() {
        assertThrows(ApiException.Malformed::class.java) {
            PocketNutritionApi.decodeNutritionProfiles("""{"error":"moved"}""")
        }
    }

    @Test
    fun `an unreadable search answer is Malformed`() {
        assertThrows(ApiException.Malformed::class.java) {
            PocketNutritionApi.decodeSearchRows(portalPage)
        }
    }

    @Test
    fun `a readable search answer still decodes`() {
        val rows = PocketNutritionApi.decodeSearchRows(
            """[{"ingredientId":"rice","label":"Riz","lang":"fr"}]""",
        )

        assertEquals("rice", rows.single().ingredientId)
    }
}
