// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import java.time.LocalDate

/**
 * The day a day-scoped screen shows once the calendar has moved on. A screen that showed the
 * day that was today ([previousToday]) follows to the new today ([now]); a day the person picked by hand
 * stays as they left it. The process outlives the evening, and the Journal's day is saved across process
 * death, so without this a screen opened yesterday still shows yesterday the next morning. iOS applies the
 * same rule (`FollowingToday.swift`).
 */
fun followingToday(selected: LocalDate, previousToday: LocalDate, now: LocalDate): LocalDate = when {
    now == previousToday -> selected
    selected == previousToday -> now
    else -> selected
}
