// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Same cases as iOS CaptureRecordCleanupTests, in ms where iOS counts seconds.

private const val WINDOW = RETENTION_MS
private const val NOW = 10_000_000_000L

private fun sealed(at: Long? = NOW) = CaptureRecordSeen(revision = 1, isCollected = false, updatedAtMs = at)

private fun collected(at: Long? = NOW) = CaptureRecordSeen(revision = 2, isCollected = true, updatedAtMs = at)

private fun entry(localId: String, state: EntryState, record: String?) =
    Entry(localId = localId, createdAtEpochMs = NOW, state = state, vaultRecordId = record)

private fun toDelete(
    seen: Map<String, CaptureRecordSeen>,
    awaiting: Set<String> = emptySet(),
    discarded: Set<String> = emptySet(),
) = captureRecordsToDelete(seen, awaiting, discarded, NOW, WINDOW)

class CaptureRecordCleanupTest {

    @Test
    fun `the window is the local capture window, 7 days`() {
        assertEquals(7L * 24 * 3600 * 1000, WINDOW)
    }

    @Test
    fun `a collected record nobody here waits for is deleted`() {
        assertEquals(listOf("r1"), toDelete(mapOf("r1" to collected())))
    }

    @Test
    fun `a record whose result is still to be imported is kept, collected or not`() {
        assertTrue(toDelete(mapOf("r1" to collected(), "r2" to sealed()), awaiting = setOf("r1", "r2")).isEmpty())
    }

    @Test
    fun `a record awaiting import is kept even past the window, and even if discarded`() {
        val old = NOW - WINDOW - 1
        assertTrue(
            toDelete(mapOf("r1" to collected(old), "r2" to sealed(old)), awaiting = setOf("r1", "r2"), discarded = setOf("r1")).isEmpty(),
        )
    }

    @Test
    fun `a sealed record unknown here and younger than the window is kept`() {
        assertTrue(toDelete(mapOf("r1" to sealed(NOW - WINDOW))).isEmpty())
    }

    @Test
    fun `a sealed record older than the window is deleted`() {
        assertEquals(listOf("r1"), toDelete(mapOf("r1" to sealed(NOW - WINDOW - 1))))
    }

    @Test
    fun `a sealed record with no timestamp is kept`() {
        assertTrue(toDelete(mapOf("r1" to sealed(null))).isEmpty())
    }

    @Test
    fun `a record whose capture was discarded here is deleted, even still sealed and fresh`() {
        assertEquals(listOf("r1"), toDelete(mapOf("r1" to sealed()), discarded = setOf("r1")))
    }

    @Test
    fun `the ids come out sorted`() {
        assertEquals(listOf("a", "b", "c"), toDelete(mapOf("c" to collected(), "a" to collected(), "b" to sealed()), discarded = setOf("b")))
    }

    @Test
    fun `processing and ready entries await import, the others and entries with no record do not`() {
        val entries = listOf(
            entry("1", EntryState.PROCESSING, "r-processing"),
            entry("2", EntryState.READY, "r-ready"),
            entry("3", EntryState.NEEDS_RETRY, "r-retry"),
            entry("4", EntryState.UNRECOVERABLE, "r-ended"),
            entry("5", EntryState.PENDING_UPLOAD, "r-pending"),
            entry("6", EntryState.READY, null),
        )
        assertEquals(setOf("r-processing", "r-ready"), captureRecordIdsAwaitingImport(entries))
    }

    // ── State ────────────────────────────────────────────────────────────────

    @Test
    fun `a live record is remembered with its latest revision`() {
        val state = CaptureCleanupState("acc")
            .absorb("r1", deleted = false, record = sealed())
            .absorb("r1", deleted = false, record = collected())
        assertEquals(mapOf("r1" to collected()), state.seen)
    }

    @Test
    fun `a tombstone forgets the record and its discard`() {
        val state = CaptureCleanupState("acc", seen = mapOf("r1" to sealed()), discarded = mapOf("r1" to NOW))
            .absorb("r1", deleted = true, record = CaptureRecordSeen(2, false, NOW))
        assertTrue(state.seen.isEmpty())
        assertTrue(state.discarded.isEmpty())
    }

    @Test
    fun `a discard keeps its first time`() {
        val state = CaptureCleanupState("acc").discard("r1", NOW).discard("r1", NOW + 50)
        assertEquals(mapOf("r1" to NOW), state.discarded)
    }

    @Test
    fun `a discard whose record never showed up is forgotten after the window, not before`() {
        val state = CaptureCleanupState(
            "acc",
            seen = mapOf("seen-old" to sealed()),
            discarded = mapOf("unseen-old" to NOW - WINDOW - 1, "unseen-edge" to NOW - WINDOW, "seen-old" to NOW - WINDOW - 1),
        ).pruneDiscarded(NOW, WINDOW)
        assertEquals(mapOf("unseen-edge" to NOW - WINDOW, "seen-old" to NOW - WINDOW - 1), state.discarded)
    }

    // ── Vault timestamps ─────────────────────────────────────────────────────

    @Test
    fun `UTC with microseconds, Z`() {
        assertEquals(1_796_510_506_000L, vaultTimestampMs("2026-12-05T22:41:46.123456Z"))
    }

    @Test
    fun `UTC with an explicit offset, and without fractions`() {
        assertEquals(1_796_510_506_000L, vaultTimestampMs("2026-12-05T22:41:46+00:00"))
        assertEquals(1_796_510_506_000L, vaultTimestampMs("2026-12-05T23:41:46.5+01:00"))
        assertEquals(1_796_510_506_000L, vaultTimestampMs("2026-12-05T22:41:46Z"))
    }

    @Test
    fun `anything else is null`() {
        assertNull(vaultTimestampMs(""))
        assertNull(vaultTimestampMs("2026-12-05"))
        assertNull(vaultTimestampMs("2026-12-05T22:41:46"))
        assertNull(vaultTimestampMs("yesterday at noon, roughly"))
    }
}
