// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

/**
 * Which food row of the meal builder is open: at most one, by row id, or `null` when all are closed.
 *
 * The builder keeps only this id; the rows keep their own values, so closing a row (its "OK", its
 * header, or opening another row) never touches what was set in it. iOS's `OpenRow` is the same three
 * rules, tested with the same cases.
 */
object OpenRow {
    /** A tap on a row's header: opens it, closing whichever row was open, or closes it if it was the open one. */
    fun toggle(current: String?, tapped: String): String? = if (current == tapped) null else tapped

    /** The open row's "OK": every row is closed. */
    @Suppress("UNUSED_PARAMETER")
    fun confirm(current: String?): String? = null

    /**
     * A row was removed from the meal. If it was the open one, nothing is open any more; an id no row
     * carries would otherwise read as "a row is open" for good.
     */
    fun remove(current: String?, removed: String): String? = if (current == removed) null else current
}
