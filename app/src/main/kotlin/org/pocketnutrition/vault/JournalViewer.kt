// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.vault

import java.net.URI

/**
 * The web viewer of the journal (`vault-web`). It reads the official vault only: its page is built
 * for one vault address and its content security policy allows no other. So the apps point to it for an
 * account on the official vault, and to nothing for a self-hosted one, whose owner runs their own viewer at
 * an address the apps do not know. Same rule as iOS `journalViewerURL(vaultServerURL:)`.
 *
 * The viewer is for a computer: the app already shows the journal on the phone. So the vault screen names
 * its address as text and offers to send the link, rather than opening it in the phone's browser.
 */
const val OFFICIAL_JOURNAL_VIEWER_URL = "https://me.pocketnutrition.org"

/** The viewer for an account on [vaultServerUrl], or null when there is none. */
fun journalViewerUrl(vaultServerUrl: String): String? {
    val uri = runCatching { URI(vaultServerUrl.trim()) }.getOrNull() ?: return null
    val official = URI(VaultProtocol.DEFAULT_SERVER_URL)
    if (!uri.scheme.equals("https", ignoreCase = true)) return null
    if (!uri.host.equals(official.host, ignoreCase = true)) return null
    if (uri.port != -1 && uri.port != 443) return null
    return OFFICIAL_JOURNAL_VIEWER_URL
}

/** The viewer's address as the vault screen writes it, the way one types it into a browser: no scheme. */
fun journalViewerAddress(viewerUrl: String): String =
    runCatching { URI(viewerUrl).host }.getOrNull() ?: viewerUrl

/**
 * What "Send the link" shares: the message, then the viewer's full URL on a line of its own, so mail,
 * messages and notes turn it into a link. Same text as iOS `journalViewerShareText(message:viewer:)`.
 */
fun journalViewerShareText(message: String, viewerUrl: String): String = "$message\n$viewerUrl"
