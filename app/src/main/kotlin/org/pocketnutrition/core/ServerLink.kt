// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import java.net.URLDecoder
import org.pocketnutrition.api.isValidServerUrl
import org.pocketnutrition.recognition.isValidApiKey
import org.pocketnutrition.recognition.isValidRecognitionUrl
import org.pocketnutrition.vault.validatedVaultServerUrl

// The link that configures self-hosted servers, usually shown as a QR code:
//
//   pocketnutrition://servers?nutrition=<https URL>&vault=<https URL>&recognition=<https URL>&recognition_key=<key>
//
// Reading it and deciding what it changes, without the app's storage, so it is unit-tested. iOS
// `ServerLink.swift` follows the same rules. Anyone can make such a link: it is all or nothing, and the app saves
// nothing before the person has seen every address and accepted.

/** One of the three servers a link can carry, in the order Settings lists them. */
enum class ServerLinkServer { NUTRITION, VAULT, RECOGNITION }

/** A server the confirmation lists: its host, and its port and path if any. */
data class ServerLinkEntry(val server: ServerLinkServer, val address: String)

/** A link that passed every check. [recognitionKey] is a secret: never shown, never logged. */
data class ServerLink(val nutrition: String?, val vault: String?, val recognition: String?, val recognitionKey: String?) {

    val entries: List<ServerLinkEntry>
        get() = listOf(
            ServerLinkServer.NUTRITION to nutrition,
            ServerLinkServer.VAULT to vault,
            ServerLinkServer.RECOGNITION to recognition,
        ).mapNotNull { (server, url) -> url?.let { ServerLinkEntry(server, linkAddress(it)) } }

    /** Never prints the key. */
    override fun toString(): String = "ServerLink(${entries.joinToString { it.address }})"
}

private const val LINK_SCHEME = "pocketnutrition"
private const val KEY = "recognition_key"

/** Longer addresses would push the other servers and the warning out of the confirmation's view. */
private const val MAX_ADDRESS_LENGTH = 100
private val PLAIN_ADDRESS = Regex("(?i:https)://([A-Za-z0-9.-]+)(?::([0-9]{1,5}))?(?:/[A-Za-z0-9._~/-]*)?")
private val SERVER_NAMES = listOf("nutrition", "vault", "recognition")

/** Whether an opened URI is one of the app's own links, whatever it says: such a URI is never a dish file. */
fun isPocketNutritionLink(raw: String?): Boolean = raw?.startsWith("$LINK_SCHEME:", ignoreCase = true) == true

/**
 * The servers of a link, or null when anything in it is wrong: another link, no server, an address or a key that
 * cannot be used, a key without a recognition server, a parameter given twice. Unknown parameters are ignored, so
 * a printed QR code keeps working as the format grows.
 */
fun parseServerLink(raw: String): ServerLink? {
    // A fragment means an unencoded "#", which would silently cut a key short.
    if ('#' in raw || '?' !in raw) return null
    val target = raw.substringBefore('?').lowercase()
    if (target != "$LINK_SCHEME://servers" && target != "$LINK_SCHEME://servers/") return null

    val values = mutableMapOf<String, String>()
    for (pair in raw.substringAfter('?').split('&')) {
        val name = pair.substringBefore('=')
        if (name != KEY && name !in SERVER_NAMES) continue
        if ('=' !in pair || name in values) return null
        val value = percentDecoded(pair.substringAfter('='))
        // Visible ASCII only: what an HTTP header can carry for a key, and no look-alike letters in a host.
        if (value.isNullOrEmpty() || value.any { it.code !in 0x21..0x7E }) return null
        values[name] = value
    }

    val urls = SERVER_NAMES.filter { it in values }.associateWith { linkServerUrl(values.getValue(it)) ?: return null }
    if (urls.isEmpty()) return null
    val key = values[KEY]
    if (key != null && ("recognition" !in urls || !isValidApiKey(key))) return null
    return ServerLink(urls["nutrition"], urls["vault"], urls["recognition"], key)
}

/** Percent-decoding only: a "+" stays a "+", where a form's rule would make it a space. Null when malformed. */
private fun percentDecoded(raw: String): String? = try {
    URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8")
} catch (_: IllegalArgumentException) {
    null
}

/**
 * An address all three settings accept, written plainly. Stricter than the settings, so that both apps read a link
 * the same way and the confirmation shows exactly where the data goes: a host name or an IPv4 address, a port, a
 * path without escapes.
 */
private fun linkServerUrl(value: String): String? {
    if (value.length > MAX_ADDRESS_LENGTH) return null
    val (host, port) = PLAIN_ADDRESS.matchEntire(value)?.destructured ?: return null
    if (!isPlainHost(host) || (port.isNotEmpty() && port.toInt() !in 1..65535)) return null
    return validatedVaultServerUrl(value)?.takeIf { isValidServerUrl(it) && isValidRecognitionUrl(it) }
}

/** A host name whose last label starts with a letter, or an IPv4 address. */
private fun isPlainHost(host: String): Boolean {
    val labels = host.split('.')
    if (labels.any { it.isEmpty() || it.startsWith('-') || it.endsWith('-') }) return false
    if (labels.last().first().isLetter()) return true
    return labels.size == 4 && labels.all { it.length <= 3 && it.all(Char::isDigit) && it.toInt() < 256 }
}

/** What accepting a link did. */
sealed interface ServerLinkOutcome {
    /** The recognition server or its key could not be stored: nothing was changed. */
    data object Failed : ServerLinkOutcome
    data class Applied(val vault: ServerLinkVault) : ServerLinkOutcome
}

sealed interface ServerLinkVault {
    /** No vault in the link, or the one this phone is already linked to. */
    data object Unchanged : ServerLinkVault

    /** The address was saved: the vault screen opens, to create an account or log in. */
    data object Open : ServerLinkVault

    /**
     * The phone is linked to another vault and stays so. [recognitionMayRefuse]: the link also set a recognition
     * server, which may not trust the vault in use.
     */
    data class Kept(val current: String, val requested: String, val recognitionMayRefuse: Boolean) : ServerLinkVault
}

/**
 * Applies an accepted link through the app's own settings. Recognition goes first: its key is the only thing that
 * can fail to be stored, and nothing else has changed then. A linked vault session is never touched.
 */
fun applyServerLink(
    link: ServerLink,
    linkedVault: String?,
    saveRecognition: (url: String, key: String?) -> Boolean,
    saveNutrition: (String) -> Unit,
    saveVault: (String) -> Unit,
): ServerLinkOutcome {
    if (link.recognition != null && !saveRecognition(link.recognition, link.recognitionKey)) return ServerLinkOutcome.Failed
    link.nutrition?.let(saveNutrition)
    val vault = when {
        link.vault == null -> ServerLinkVault.Unchanged
        linkedVault == null -> {
            saveVault(link.vault)
            ServerLinkVault.Open
        }
        isSameServer(link.vault, linkedVault) -> ServerLinkVault.Unchanged
        else -> ServerLinkVault.Kept(linkAddress(linkedVault), linkAddress(link.vault), recognitionMayRefuse = link.recognition != null)
    }
    return ServerLinkOutcome.Applied(vault)
}

/** The address as the person must read it: host, port and path as written, a punycode host (`xn--…`) included. */
private fun linkAddress(url: String): String = splitAddress(url).let { (authority, path) -> authority + path }

/** Same host (without case), port and path. */
private fun isSameServer(a: String, b: String): Boolean {
    val (authorityA, pathA) = splitAddress(a)
    val (authorityB, pathB) = splitAddress(b)
    return authorityA.equals(authorityB, ignoreCase = true) && pathA == pathB
}

/** Authority and path, without `https://`, the default port or a trailing slash. */
private fun splitAddress(url: String): Pair<String, String> {
    val text = url.drop("https://".length)
    val authority = text.substringBefore('/')
    return authority.removeSuffix(":443") to text.drop(authority.length).trimEnd('/')
}
