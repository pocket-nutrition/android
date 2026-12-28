// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.pocketnutrition.R
import org.pocketnutrition.api.ApiException
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.api.PocketNutritionApi
import org.pocketnutrition.core.DISH_FILE_MEDIA_TYPE
import org.pocketnutrition.core.DishFile
import org.pocketnutrition.core.DishFileDish
import org.pocketnutrition.core.DishFileImport
import org.pocketnutrition.core.DishFileRead
import org.pocketnutrition.core.DishFileRefusal
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.dishFavouriteKey
import org.pocketnutrition.core.dishFileIngredientIds
import org.pocketnutrition.core.dishFileName
import org.pocketnutrition.core.encodeDishFile
import org.pocketnutrition.core.exportDishFile
import org.pocketnutrition.core.importDishFile
import org.pocketnutrition.core.isPocketNutritionLink
import org.pocketnutrition.core.pickLocalized
import org.pocketnutrition.core.readDishFile
import org.pocketnutrition.model.MealShortcutsStore

// The shared dish file in the app (meal-logging step 7): Mes plats' ⋮ "Exporter mes plats" writes the file and
// hands it to the share sheet; "Importer des plats", or a `.pndishes` opened from another app, reads it, asks the
// API which ingredient ids it still knows, and shows the import sheet. As iOS `DishFileFlow.swift`.

/** The folder of the cache the FileProvider shares (`res/xml/camera_paths.xml`, "dish_file"). */
private const val EXPORT_FOLDER = "dish-file"

/** A file read for import is never this large; anything bigger is not a dish file. */
private const val MAX_FILE_BYTES = 5 * 1024 * 1024

/** Whether "Exporter mes plats" has anything to write: a dish with a food, or a starred food. */
fun MealShortcutsStore.hasDishFileContent(): Boolean =
    dishes.any { it.items.isNotEmpty() } || starredFoods.isNotEmpty()

/**
 * "Exporter mes plats": every dish and starred food, no nutrition, written to the cache as "Mes plats
 * 2026-12-03.pndishes" and handed to the system share sheet (Drive, Files, mail, Nearby Share…).
 */
fun shareDishFile(context: Context, shortcuts: MealShortcutsStore) {
    val now = System.currentTimeMillis()
    val file = exportDishFile(shortcuts.dishes, shortcuts.favouritesState, now)
    val folder = File(context.cacheDir, EXPORT_FOLDER).apply { mkdirs() }
    // One file at a time: an older export would only take room.
    folder.listFiles()?.forEach { it.delete() }
    val written = File(folder, dishFileName(now) { Strings.active.dishFileFileName(it) })
    written.writeText(encodeDishFile(file), Charsets.UTF_8)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.camera", written)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = DISH_FILE_MEDIA_TYPE
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(written.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, Strings.active.dishFileExport))
}

/** The incoming file of a VIEW or SEND intent, if it carries one. The app's own links are VIEW intents too. */
fun dishFileUri(intent: Intent?): Uri? = when (intent?.action) {
    Intent.ACTION_VIEW -> intent.data?.takeUnless { isPocketNutritionLink(it.toString()) }
    Intent.ACTION_SEND -> intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
    else -> null
}

/** The import sheet's content: the file's name, what it holds, and which dishes are ticked. */
data class DishFileOffer(val fileName: String, val content: DishFileImport, val ticked: Set<Int>) {
    val tickedCount: Int get() = ticked.size

    /** The favourites the phone does not star yet, and can (they have an id). */
    val newFavourites: Int get() = content.favourites.count { it.key != null && !it.alreadyHere }

    /** "Importer N plats" does something: a ticked dish, or a favourite to add. */
    val canImport: Boolean get() = tickedCount > 0 || newFavourites > 0
}

/**
 * Where the import is: reading, refused with a reason, or offering the sheet. Held by Mes plats, fed by its menu
 * (the picker) and by the activity (a file opened from another app).
 */
@Stable
class DishFileImporter {
    var refusal by mutableStateOf<DishFileRefusal?>(null)
    var offer by mutableStateOf<DishFileOffer?>(null)
    var busy by mutableStateOf(false)
        private set

    /** Reads [uri] and prepares the sheet, or the refusal. */
    suspend fun open(context: Context, uri: Uri, shortcuts: MealShortcutsStore) {
        if (busy) return
        busy = true
        try {
            val (name, bytes) = withContext(Dispatchers.IO) { readUri(context, uri) }
            val read = bytes?.let(::readDishFile) ?: DishFileRead.Refused(DishFileRefusal.INVALID)
            when (read) {
                is DishFileRead.Refused -> refusal = read.reason
                is DishFileRead.Valid -> {
                    val catalogue = catalogueFor(read.file)
                    val content = importDishFile(
                        read.file,
                        catalogue,
                        shortcuts.dishes.map { DishFileDish.of(it, shortcuts.isFavourite(dishFavouriteKey(it.id))) },
                        shortcuts.pinned,
                    )
                    offer = DishFileOffer(
                        fileName = name,
                        content = content,
                        ticked = content.dishes.indices.filterNot { content.dishes[it].alreadyHere }.toSet(),
                    )
                }
            }
        } finally {
            busy = false
        }
    }

    /** "Importer N plats": the ticked dishes and the file's favourites into the store. Returns N. */
    fun confirm(shortcuts: MealShortcutsStore): Int {
        val current = offer ?: return 0
        val selected = current.content.dishes.filterIndexed { index, _ -> index in current.ticked }
        shortcuts.importDishes(selected, current.content.favourites)
        offer = null
        return selected.size
    }

    private fun readUri(context: Context, uri: Uri): Pair<String, ByteArray?> {
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: ""
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (out.size() <= MAX_FILE_BYTES) {
                    val count = stream.read(buffer)
                    if (count < 0) break
                    out.write(buffer, 0, count)
                }
                out.toByteArray().takeIf { it.size <= MAX_FILE_BYTES }
            }
        }.getOrNull()
        return name to bytes
    }

    /**
     * Each ingredient id of the file → the name the catalogue gives it, asked of the API in parallel. An id the
     * API does not know (404) is left out, so its food falls back to its label. A failed request never decides:
     * the id is kept, with the file's label as its name.
     */
    private suspend fun catalogueFor(file: DishFile): Map<String, String> = coroutineScope {
        val lang = LanguageSettings.effective
        val labels = (file.dishes.flatMap { it.ingredients } + file.favourites)
            .mapNotNull { food -> food.ingredientId?.let { it to (food.label ?: it) } }
            .toMap()
        dishFileIngredientIds(file).map { id ->
            async {
                try {
                    PocketNutritionApi.ingredientDetail(id)?.let { id to (pickLocalized(it.names, lang) ?: labels.getValue(id)) }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: ApiException) {
                    id to labels.getValue(id)
                }
            }
        }.awaitAll().filterNotNull().toMap()
    }
}

/** The refusal dialog, then the import sheet, whichever is due. */
@Composable
fun DishFileImportHost(importer: DishFileImporter, shortcuts: MealShortcutsStore, onImported: (Int) -> Unit) {
    val strings = Strings.active
    importer.refusal?.let { reason ->
        AlertDialog(
            onDismissRequest = { importer.refusal = null },
            title = { Text(strings.dishFileImport) },
            text = {
                Text(
                    when (reason) {
                        DishFileRefusal.NEWER_VERSION -> strings.dishFileErrorNewer
                        DishFileRefusal.INVALID -> strings.dishFileErrorInvalid
                        DishFileRefusal.EMPTY -> strings.dishFileErrorEmpty
                    },
                )
            },
            confirmButton = { TextButton(onClick = { importer.refusal = null }) { Text(strings.rowConfirm) } },
            containerColor = PnColor.SurfacePaper,
        )
    }
    importer.offer?.let { offer ->
        DishFileImportSheet(
            offer = offer,
            onToggle = { index ->
                importer.offer = offer.copy(ticked = if (index in offer.ticked) offer.ticked - index else offer.ticked + index)
            },
            onImport = { onImported(importer.confirm(shortcuts)) },
            onCancel = { importer.offer = null },
        )
    }
}

/**
 * The import confirmation (mockup "Fichier · import"): the file's name and counts, one ticked row per dish (a
 * dish already here starts unticked, "Déjà dans vos plats"), the recalculation line, "Importer N plats" and
 * "Annuler".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DishFileImportSheet(offer: DishFileOffer, onToggle: (Int) -> Unit, onImport: () -> Unit, onCancel: () -> Unit) {
    val strings = Strings.active
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onCancel, sheetState = sheetState, containerColor = PnColor.SurfacePaper) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        ) {
            Text(
                strings.dishFileImport,
                color = PnColor.InkDefault,
                fontFamily = FontFamily.Serif,
                fontSize = 26.sp,
                modifier = Modifier.semantics { heading() },
            )
            val counts = listOfNotNull(
                offer.content.dishes.size.takeIf { it > 0 }?.let(strings::dishFileSummaryDishes),
                offer.content.favourites.size.takeIf { it > 0 }?.let(strings::dishFileSummaryFavourites),
            ).joinToString(", ")
            Text(
                listOf(offer.fileName, counts).filter { it.isNotEmpty() }.joinToString(" · "),
                color = PnColor.InkSoft,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
            )
            if (offer.content.dishes.isNotEmpty()) {
                val shape = RoundedCornerShape(PnRadius.Default)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PnColor.SurfaceCard, shape)
                        .border(1.dp, PnColor.InkLine, shape)
                        .clip(shape),
                ) {
                    offer.content.dishes.forEachIndexed { index, dish ->
                        if (index > 0) HorizontalDivider(color = PnColor.InkLine, modifier = Modifier.padding(start = 52.dp))
                        ImportDishRow(
                            name = dish.name,
                            detail = strings.dishesIngredients(dish.ingredients.size),
                            alreadyHere = dish.alreadyHere,
                            ticked = index in offer.ticked,
                            onToggle = { onToggle(index) },
                        )
                    }
                }
            }
            Text(
                strings.dishFileRecalculated,
                color = PnColor.InkSoft,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 14.dp, bottom = 18.dp),
            )
            PillButton(
                strings.dishFileImportAction(offer.tickedCount),
                onClick = onImport,
                enabled = offer.canImport,
                modifier = Modifier.fillMaxWidth(),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(PnRadius.Pill))
                    .clickable(role = Role.Button, onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                Text(strings.dishFileCancel, color = PnColor.BrandLeafDeep, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/** A dish of the file: the tick, its name and number of foods, and "Déjà dans vos plats" when it is. */
@Composable
private fun ImportDishRow(name: String, detail: String, alreadyHere: Boolean, ticked: Boolean, onToggle: () -> Unit) {
    val strings = Strings.active
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(value = ticked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PnIcon(
            if (ticked) R.drawable.ic_check_box_fill else R.drawable.ic_check_box_outline_blank,
            tint = if (ticked) PnColor.BrandLeafDeep else PnColor.InkSoft,
            size = 24.dp,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, color = PnColor.InkDefault, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(detail, color = PnColor.InkSoft, fontSize = 13.sp)
        }
        if (alreadyHere) {
            Text(
                strings.dishFileAlreadyHere,
                color = PnColor.InkDefault,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .background(PnColor.SurfaceCream, RoundedCornerShape(PnRadius.Pill))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}
