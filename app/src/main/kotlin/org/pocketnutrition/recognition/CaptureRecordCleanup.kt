// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Capture records in the vault. Each photo or voice capture's result is delivered as a
// `capture` record; once its foods are in the journal it has no use left, and no history of captures is
// kept. The phone deletes those records with an ordinary tombstone, on the journal's sync. Same rule and
// same tests on iOS (`CaptureRecordCleanup.swift`), which counts in seconds where this file counts in ms.

/** One live `capture` record, as the vault's sync feed last listed it. */
@Serializable
data class CaptureRecordSeen(
    val revision: Int,
    /** Re-saved under the user key: a phone has collected its result, which now lives on that phone. */
    @SerialName("is_collected") val isCollected: Boolean,
    /** The server's last write to the record (epoch ms); null when the server does not say. */
    @SerialName("updated_at_ms") val updatedAtMs: Long?,
)

/**
 * The capture records whose result this phone still waits to import: an entry on its way (`PROCESSING`) or
 * with its result in hand (`READY`). Never deleted, whatever their age.
 */
fun captureRecordIdsAwaitingImport(entries: List<Entry>): Set<String> =
    entries.filter { it.state == EntryState.PROCESSING || it.state == EntryState.READY }.mapNotNull { it.vaultRecordId }.toSet()

/**
 * The capture records to delete now, sorted.
 *
 * A record awaiting import here is always kept. Any other goes when its capture was imported, deleted or
 * dismissed on this phone ([discarded]), when a phone has collected it, or when it is older than the local
 * capture window ([RETENTION_MS], after which no phone keeps a result to import). A record still sealed,
 * unknown here and younger than that is kept: another phone may be about to collect it.
 */
fun captureRecordsToDelete(
    seen: Map<String, CaptureRecordSeen>,
    awaitingImport: Set<String>,
    discarded: Set<String>,
    nowMs: Long,
    windowMs: Long = RETENTION_MS,
): List<String> = seen.filter { (id, record) ->
    when {
        id in awaitingImport -> false
        id in discarded || record.isCollected -> true
        else -> record.updatedAtMs?.let { nowMs - it > windowMs } == true
    }
}.keys.sorted()

/**
 * What the phone remembers between two cleanups for one vault account: its own place in the sync feed (from
 * the start, so records written before this version are found too), the live capture records, and the
 * captures discarded here whose record is still to be deleted. Survives offline: a discard waits here until
 * a sync delivers it.
 */
@Serializable
data class CaptureCleanupState(
    @SerialName("account_id") val accountId: String,
    val cursor: Long = 0,
    val seen: Map<String, CaptureRecordSeen> = emptyMap(),
    /** Record id to the time its capture was discarded here (epoch ms). */
    val discarded: Map<String, Long> = emptyMap(),
) {
    /** The capture behind this record was imported, deleted or dismissed here. */
    fun discard(recordId: String, nowMs: Long): CaptureCleanupState =
        if (recordId in discarded) this else copy(discarded = discarded + (recordId to nowMs))

    /** One `capture` record from the sync feed. A tombstone ends everything known about it. */
    fun absorb(id: String, deleted: Boolean, record: CaptureRecordSeen): CaptureCleanupState =
        if (deleted) copy(seen = seen - id, discarded = discarded - id) else copy(seen = seen + (id to record))

    /**
     * A discard whose record never showed up is forgotten after the window: a late delivery is then old enough
     * to go by age alone.
     */
    fun pruneDiscarded(nowMs: Long, windowMs: Long = RETENTION_MS): CaptureCleanupState =
        copy(discarded = discarded.filter { (id, at) -> id in seen || nowMs - at <= windowMs })
}

private val VAULT_TIMESTAMP = Regex("""(\d{4}-\d{2}-\d{2})[Tt](\d{2}:\d{2}:\d{2})(?:\.\d*)?(Z|z|([+-])(\d{2}):(\d{2}))""")

/**
 * Epoch ms from the vault's ISO 8601 timestamps (`2026-12-05T22:41:46.123456Z`, or with `+00:00`), null if it
 * is not one. Fractions are ignored (whole seconds, as on iOS): the window is days long.
 */
fun vaultTimestampMs(text: String): Long? {
    val match = VAULT_TIMESTAMP.matchEntire(text) ?: return null
    val (date, time, _, sign, hours, minutes) = match.destructured
    val offsetSeconds = if (sign.isEmpty()) 0 else (if (sign == "+") 1 else -1) * (hours.toInt() * 3600 + minutes.toInt() * 60)
    val local = try {
        LocalDateTime.parse("${date}T$time")
    } catch (e: DateTimeException) {
        return null
    }
    return (local.toEpochSecond(ZoneOffset.UTC) - offsetSeconds) * 1000
}
