// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The meal builder's open row: one at a time, closed by "OK", by its header or by opening another. iOS: OpenRowTests. */
class OpenRowTest {

    @Test
    fun `a closed row opens on a header tap`() {
        assertEquals("rice", OpenRow.toggle(null, "rice"))
    }

    @Test
    fun `opening another row closes the open one`() {
        assertEquals("salmon", OpenRow.toggle(OpenRow.toggle(null, "rice"), "salmon"))
    }

    @Test
    fun `a header tap on the open row closes it`() {
        assertNull(OpenRow.toggle("rice", "rice"))
    }

    @Test
    fun `OK closes the open row`() {
        assertNull(OpenRow.confirm("rice"))
        assertNull(OpenRow.confirm(null))
    }

    @Test
    fun `OK keeps the values set in the row`() {
        val before = mapOf("rice" to 150.0, "salmon" to 130.0)
        val open = OpenRow.toggle(null, "rice")
        val edited = before + ("rice" to 75.0)
        assertNull(OpenRow.confirm(open))
        assertEquals(mapOf("rice" to 75.0, "salmon" to 130.0), edited)
    }

    @Test
    fun `removing the open row leaves nothing open, removing another keeps it open`() {
        assertNull(OpenRow.remove("rice", "rice"))
        assertEquals("rice", OpenRow.remove("rice", "salmon"))
        assertNull(OpenRow.remove(null, "salmon"))
    }
}
