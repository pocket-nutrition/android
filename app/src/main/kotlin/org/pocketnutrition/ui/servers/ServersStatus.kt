// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.servers

import org.pocketnutrition.api.PocketNutritionApi
import org.pocketnutrition.recognition.DEFAULT_RECOGNITION_URL
import org.pocketnutrition.recognition.hostOf
import org.pocketnutrition.vault.VaultProtocol

/**
 * What Paramètres › Serveurs says about each server (contract servers.*, 2.26.0), worked out from the settings that
 * already exist: the nutrition API address, the recognition address and the vault session. Nothing new is stored.
 * Pure functions, so the rules are unit-tested without a screen. As iOS.
 */

/** A nutrition data or recognition address: the official one, or another. */
enum class ServerStatus { OFFICIAL, CUSTOM }

/** The vault row: no session on this phone, a session, or a session whose vault screens are locked. */
enum class VaultRowStatus { OFF, ON, LOCKED }

/** The recognition row's chip: "Nécessite le coffre-fort" while no vault is linked, else its address status. */
sealed interface RecognitionRowStatus {
    data object NeedsVault : RecognitionRowStatus
    data class Address(val status: ServerStatus) : RecognitionRowStatus
}

/** Same address: scheme and host case-insensitive, trailing slashes ignored. */
private fun sameAddress(a: String, b: String): Boolean =
    a.trim().trimEnd('/').equals(b.trim().trimEnd('/'), ignoreCase = true)

/** [baseUrl] is the address in use (ApiSettings.baseUrl): an override that does not validate is not in use. */
fun nutritionStatus(baseUrl: String): ServerStatus =
    if (sameAddress(baseUrl, PocketNutritionApi.DEFAULT_BASE_URL)) ServerStatus.OFFICIAL else ServerStatus.CUSTOM

/** [baseUrl] is the address in use (RecognitionSettings.baseUrl), the official one when none is saved. */
fun recognitionStatus(baseUrl: String): ServerStatus =
    if (sameAddress(baseUrl, DEFAULT_RECOGNITION_URL)) ServerStatus.OFFICIAL else ServerStatus.CUSTOM

/**
 * The Servers card at the root of Paramètres: servers.summaryOfficial while both addresses are the official ones,
 * servers.summaryCustom as soon as either is not. The vault's address is not part of it: it is set when the vault
 * is turned on, on the vault screen.
 */
fun usesOnlyOfficialServers(nutritionBaseUrl: String, recognitionBaseUrl: String): Boolean =
    nutritionStatus(nutritionBaseUrl) == ServerStatus.OFFICIAL && recognitionStatus(recognitionBaseUrl) == ServerStatus.OFFICIAL

/** A pending two-factor sign-in has no session yet, so it is [VaultRowStatus.OFF] too. */
fun vaultRowStatus(linked: Boolean, screensLocked: Boolean): VaultRowStatus = when {
    !linked -> VaultRowStatus.OFF
    screensLocked -> VaultRowStatus.LOCKED
    else -> VaultRowStatus.ON
}

/**
 * [needsVault] is the add screen's own test (showsCaptureVaultLock): recognition delivers its result through the
 * vault, so without one the row says so whatever the server. A locked vault keeps its keys: recognition carries on.
 */
fun recognitionRowStatus(needsVault: Boolean, baseUrl: String): RecognitionRowStatus =
    if (needsVault) RecognitionRowStatus.NeedsVault else RecognitionRowStatus.Address(recognitionStatus(baseUrl))

/** The host shown on the vault row: the linked vault's, else the official vault's. */
fun vaultRowHost(linkedServerUrl: String?): String =
    linkedServerUrl?.let(::hostOf) ?: hostOf(VaultProtocol.DEFAULT_SERVER_URL).orEmpty()

/** The host shown for an address, or the address itself when it has none to show. */
fun displayHost(baseUrl: String): String = hostOf(baseUrl) ?: baseUrl
