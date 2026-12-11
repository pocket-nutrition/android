// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Cutting a folded message back to make room for "Lire la suite": a word at a time, never below zero. */
class ServerNoticeFoldTest {
    @Test
    fun `cuts back to the previous space`() {
        assertEquals(15, foldCutBefore("Pour l'instant, la", 18))
        assertEquals(4, foldCutBefore("Pour l'instant, la", 15))
    }

    @Test
    fun `trailing spaces before the cut do not count as a word`() {
        assertEquals(3, foldCutBefore("Pour l'instant", 5))
    }

    @Test
    fun `a word with no space before it loses one character`() {
        assertEquals(5, foldCutBefore("abcdefgh", 6))
    }

    @Test
    fun `line breaks are break points too`() {
        assertEquals(3, foldCutBefore("one\ntwo", 7))
    }

    @Test
    fun `never below zero`() {
        assertEquals(0, foldCutBefore("a", 1))
        assertEquals(0, foldCutBefore("abc", 0))
    }
}
