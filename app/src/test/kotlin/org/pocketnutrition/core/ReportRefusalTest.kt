// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import org.junit.Assert.assertEquals
import org.junit.Test
import org.pocketnutrition.vault.classifyVaultHttp

/** iOS `ReportRefusalTests` asserts the same cases. */
class ReportRefusalTest {

    @Test
    fun `the nutrition server's refusals`() {
        assertEquals(ReportRefusal.SignedOut, classifyReportRefusal(401, "account_required", null))
        assertEquals(ReportRefusal.SignedOut, classifyReportRefusal(401, "invalid_token", null))
        assertEquals(ReportRefusal.Blocked, classifyReportRefusal(403, "account_blocked", null))
        assertEquals(ReportRefusal.VaultNotTrusted, classifyReportRefusal(403, "vault_not_trusted", null))
        assertEquals(ReportRefusal.Unavailable, classifyReportRefusal(403, null, null))
        assertEquals(ReportRefusal.Quota(120), classifyReportRefusal(429, "quota_exceeded", "120"))
        assertEquals(ReportRefusal.Quota(null), classifyReportRefusal(429, null, "soon"))
        assertEquals(ReportRefusal.Unavailable, classifyReportRefusal(503, "vault_unavailable", null))
    }

    @Test
    fun `the vault's refusals to make a token`() {
        assertEquals(ReportRefusal.SignedOut, classifyTokenRefusal(classifyVaultHttp(401)))
        assertEquals(ReportRefusal.VaultTooOld, classifyTokenRefusal(classifyVaultHttp(404)))
        assertEquals(ReportRefusal.VaultTooOld, classifyTokenRefusal(classifyVaultHttp(503, "contributor_tokens_disabled")))
        assertEquals(ReportRefusal.Unavailable, classifyTokenRefusal(classifyVaultHttp(503)))
        assertEquals(ReportRefusal.Quota(30), classifyTokenRefusal(classifyVaultHttp(429, retryAfter = "30")))
    }

    @Test
    fun `the wait is rounded up, in minutes then in hours`() {
        assertEquals(ReportWait.Minutes(1), ReportWait.of(0))
        assertEquals(ReportWait.Minutes(2), ReportWait.of(61))
        assertEquals(ReportWait.Minutes(59), ReportWait.of(3_540))
        assertEquals(ReportWait.Hours(1), ReportWait.of(3_541))
        assertEquals(ReportWait.Hours(2), ReportWait.of(3_601))
        assertEquals(ReportWait.Hours(24), ReportWait.of(86_400))
    }
}
