// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.vault

import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.pocketnutrition.recognition.CaptureCleanupState
import org.pocketnutrition.recognition.CaptureRecordSeen
import org.pocketnutrition.recognition.captureRecordsToDelete
import org.pocketnutrition.recognition.vaultTimestampMs

/**
 * What one cleanup pass did, as a delta for the caller's current state (a capture may be discarded while the
 * network calls run). iOS `CaptureCleanupResult`.
 */
data class CaptureCleanupResult(
    /** The state as the pass left it, built from the snapshot it was given. */
    val state: CaptureCleanupState,
    /** Capture records now deleted on the server (or already gone). */
    val deleted: Set<String> = emptySet(),
    val failure: VaultSyncFailure? = null,
)

/**
 * Deletes the `capture` records that have served their purpose, with ordinary tombstones
 * (iOS `VaultCaptureCleanup`).
 *
 * Reads the sync feed from its own cursor, which starts at 0 so records written before this version are found
 * too, and keeps track of the live capture records. Which ones go is [captureRecordsToDelete]'s rule. A record
 * written meanwhile (409) is left for the next pass, which pulls its new revision; offline, the pass stops and
 * what it knew is kept.
 */
class VaultCaptureCleanup(private val session: VaultStoredSession, private val server: VaultServer) {

    /** [state] must belong to this session's account. [awaitingImport] are the records this phone still waits to import. */
    suspend fun run(state: CaptureCleanupState, awaitingImport: Set<String>, nowMs: Long): CaptureCleanupResult {
        var current = state
        val deleted = mutableSetOf<String>()
        var failure: VaultSyncFailure? = null
        try {
            current = pull(current)
            val doomed = captureRecordsToDelete(current.seen, awaitingImport, current.discarded.keys, nowMs)
            for (id in doomed) {
                val known = current.seen[id] ?: continue
                try {
                    server.deleteRecord(session.apiKey, id, known.revision + 1)
                } catch (e: VaultException.Outcome) {
                    when (e.outcome) {
                        VaultHttpOutcome.RevisionConflict -> continue // written meanwhile: decided again next pass
                        VaultHttpOutcome.Other(NOT_FOUND) -> Unit // already gone
                        else -> throw e
                    }
                }
                current = current.copy(seen = current.seen - id, discarded = current.discarded - id)
                deleted += id
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: VaultException) {
            failure = e.syncFailure()
        }
        return CaptureCleanupResult(current.pruneDiscarded(nowMs), deleted, failure)
    }

    private suspend fun pull(state: CaptureCleanupState): CaptureCleanupState {
        var current = state
        while (true) {
            val page = server.sync(session.apiKey, current.cursor)
            page.records.filter { it.type == VaultProtocol.CAPTURE_RECORD_TYPE }.forEach { record ->
                current = current.absorb(
                    record.id,
                    record.deleted,
                    CaptureRecordSeen(
                        revision = record.revision,
                        isCollected = record.keyId == VaultProtocol.USER_KEY_ID,
                        updatedAtMs = record.updatedAt?.let(::vaultTimestampMs),
                    ),
                )
            }
            val before = current.cursor
            current = current.copy(cursor = maxOf(current.cursor, page.cursor))
            if (!page.hasMore || current.cursor <= before) return current
        }
    }

    private companion object {
        const val NOT_FOUND = 404
    }
}

/**
 * This state (the CURRENT one) with a pass folded in: the pass's view of the feed, plus the discards made
 * here while it ran ([snapshot] is the state the pass started from).
 */
fun CaptureCleanupState.merging(result: CaptureCleanupResult, snapshot: CaptureCleanupState): CaptureCleanupState {
    val addedMeanwhile = discarded.filterKeys { it !in snapshot.discarded && it !in result.deleted }
    return result.state.copy(discarded = result.state.discarded + addedMeanwhile)
}

class CaptureCleanupStateFile(file: File) : VaultStateFile<CaptureCleanupState>(file, CaptureCleanupState.serializer())

/**
 * Keeps the capture-record cleanup's state for the linked account and runs a pass after each journal sync
 * ([VaultSyncFollower]). Its state is its own file, bound to the account and forgotten on unlink, like the
 * journal's sync state.
 *
 * Runs on the journal coordinator's scope (the main thread): the entries and the state are read there, the
 * network calls on a background dispatcher.
 */
class CaptureRecordCleaner(
    private val stateFile: CaptureCleanupStateFile,
    private val loadSession: () -> VaultStoredSession?,
    /**
     * The capture records this phone still waits to import, or null when its captures are not reliably loaded:
     * an empty list would then make every record look unawaited, so the pass is skipped.
     */
    private val awaitingImport: () -> Set<String>?,
    private val nowMs: () -> Long = System::currentTimeMillis,
) : VaultSyncFollower {

    private var state: CaptureCleanupState? = stateFile.load()

    /** The capture behind [recordId] was imported, deleted or dismissed here: its record goes at the next sync. */
    fun discard(recordId: String) {
        val session = loadSession() ?: return
        store(boundState(session.accountId).discard(recordId, nowMs()))
    }

    override suspend fun afterSync(session: VaultStoredSession, server: VaultServer) {
        val awaiting = awaitingImport() ?: return
        val snapshot = boundState(session.accountId)
        if (state != snapshot) store(snapshot)
        val result = withContext(Dispatchers.Default) { VaultCaptureCleanup(session, server).run(snapshot, awaiting, nowMs()) }
        // Unlinked, or another account linked, while the calls ran: nothing of this pass applies any more.
        val current = state?.takeIf { it.accountId == snapshot.accountId } ?: return
        store(current.merging(result, snapshot))
    }

    override fun unlinked() {
        state = null
        stateFile.clear()
    }

    /** The state for this account: the saved one, or an empty one for a new or different account. */
    private fun boundState(accountId: String): CaptureCleanupState =
        state?.takeIf { it.accountId == accountId } ?: CaptureCleanupState(accountId)

    private fun store(next: CaptureCleanupState) {
        state = next
        stateFile.save(next)
    }
}
