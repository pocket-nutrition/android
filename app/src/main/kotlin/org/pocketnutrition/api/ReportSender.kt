// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.api

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.pocketnutrition.core.ReportRefusal
import org.pocketnutrition.core.ReportRefusedException
import org.pocketnutrition.core.classifyTokenRefusal
import org.pocketnutrition.vault.VaultClient
import org.pocketnutrition.vault.VaultException
import org.pocketnutrition.vault.VaultSettings
import org.pocketnutrition.vault.VaultStoredSession

/**
 * Sends a report with the account this phone is linked to. As iOS `ReportSender`.
 *
 * The device key never leaves for the nutrition server: the vault trades it for a token that lasts an hour
 * and only says "this account may send reports", and that token is what the report carries. It is made
 * for the server in Settings: another one refuses it.
 */
class ReportSender(
    private val loadSession: () -> VaultStoredSession? = { VaultSettings.sessions.load() },
    private val makeToken: suspend (VaultStoredSession, audience: String) -> String = { session, audience ->
        VaultClient(session.serverUrl).createContributorToken(session.apiKey, audience).token
    },
    private val nutritionServer: () -> String = { ApiSettings.baseUrl },
    private val post: suspend (FeedbackRequest, token: String, vaultUrl: String) -> Unit = PocketNutritionApi::submitFeedback,
) {
    suspend fun hasAccount(): Boolean = withContext(Dispatchers.IO) { loadSession() } != null

    /** Throws a [ReportRefusedException], or a [CancellationException] when the screen went away. */
    suspend fun send(report: FeedbackRequest) {
        val session = withContext(Dispatchers.IO) { loadSession() } ?: throw ReportRefusedException(ReportRefusal.AccountNeeded)
        val audience = nutritionServerAudience(nutritionServer()) ?: throw ReportRefusedException(ReportRefusal.Unavailable)
        try {
            post(report, makeToken(session, audience), session.serverUrl)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (refused: ReportRefusedException) {
            throw refused
        } catch (refused: VaultException.Outcome) {
            throw ReportRefusedException(classifyTokenRefusal(refused.outcome))
        } catch (_: VaultException) {
            throw ReportRefusedException(ReportRefusal.Unavailable)
        } catch (_: ApiException) {
            throw ReportRefusedException(ReportRefusal.Unavailable)
        }
    }
}
