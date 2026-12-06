// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.pocketnutrition.core.NutrientsShown

@Serializable
private data class NutrientsShownFile(val version: Int = 1, val keys: List<String> = emptyList())

/**
 * Nutriments affichés on this phone (meal-logging topic 1b, decision 11). One list: with daily targets on it is
 * the targets' watch list, kept in [TargetsStore] (and the vault); with targets off it is the person's own list,
 * kept here in `nutrients_shown.json` (`{"version":1,"keys":[…]}`, excluded from backup like the targets). The
 * rules are [NutrientsShown]; iOS has the same store in `NutrientsShownStore.swift`.
 */
class NutrientsShownStore(private val file: File) {

    /** The own list (targets off), null until the person changes it: the card then shows the three macros. */
    var ownKeys: List<String>? by mutableStateOf(load())
        private set

    fun state(targetsOn: Boolean, targets: TargetsStore): NutrientsShown =
        NutrientsShown(targetsOn = targetsOn, watchKeys = targets.watchList.keys, ownKeys = ownKeys)

    /** The nutrients the day card shows, in the person's order. */
    fun chosen(targetsOn: Boolean, targets: TargetsStore): List<String> = state(targetsOn, targets).chosen

    /** Writes a change where the list lives: the watch list with targets on, the own file with targets off. */
    fun apply(next: NutrientsShown, targets: TargetsStore) {
        if (next.targetsOn) {
            if (next.watchKeys != targets.watchList.keys) targets.setWatchList(targets.watchList.withKeys(next.watchKeys))
            return
        }
        val keys = next.ownKeys ?: return
        if (keys == ownKeys) return
        ownKeys = keys
        persist(keys)
    }

    /** A missing or unreadable file reads as "never changed". */
    private fun load(): List<String>? {
        if (!file.exists()) return null
        return runCatching { json.decodeFromString(NutrientsShownFile.serializer(), file.readText()).keys }
            .getOrNull()
            ?.let(NutrientsShown::clean)
    }

    private fun persist(keys: List<String>) {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, "${file.name}.tmp")
        temporary.writeText(json.encodeToString(NutrientsShownFile.serializer(), NutrientsShownFile(keys = keys)))
        temporary.renameTo(file)
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    }
}

/** "Targets on" for Nutriments affichés: the preview flag, and targets set up. */
fun nutrientsShownTargetsOn(flagEnabled: Boolean, controller: DailyTargetsController): Boolean =
    flagEnabled && !controller.needsSetup()
