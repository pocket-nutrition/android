// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch
import org.pocketnutrition.R
import org.pocketnutrition.api.FeedbackCorrection
import org.pocketnutrition.api.FeedbackRequest
import org.pocketnutrition.api.IngredientDetail
import org.pocketnutrition.api.PocketNutritionApi
import org.pocketnutrition.api.ReportSender
import org.pocketnutrition.core.FEEDBACK_CATEGORIES
import org.pocketnutrition.core.FeedbackErrorDef
import org.pocketnutrition.core.FeedbackInput
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.ReportRefusedException
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.feedbackCurrentValue

// "Signaler": reporting an inaccuracy on one food of the meal, from its open row in the tray. Moved out of
// the add screen's file unchanged. As iOS `IngredientFeedbackSheet`.

private enum class FeedbackStatus { IDLE, SENDING, DONE, ERROR }

/**
 * Body of the feedback bottom sheet: header, pending corrections list, the category accordion, a
 * comment field and the submit/close row. Kept as its own composable, rather than inlined in
 * [MealItemRow] like its method sheet is, because this one owns a small state machine
 * (accordion + draft + pending corrections + send status) that would otherwise crowd the row.
 */
@Composable
internal fun FeedbackSheetContent(item: MealIngredient, vaultSetup: @Composable (onClose: () -> Unit) -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val sender = remember { ReportSender() }

    // A report needs a vault account: without one the sheet says so instead of showing the form. Null while
    // the stored session is read. Read again when the vault screen closes.
    var hasAccount by remember { mutableStateOf<Boolean?>(null) }
    var showVault by remember { mutableStateOf(false) }
    LaunchedEffect(showVault) { if (!showVault) hasAccount = sender.hasAccount() }
    if (showVault) VaultDialog(vaultSetup) { showVault = false }

    // Fills in the nutrition/identity hints feedbackCurrentValue cannot answer from `item` alone —
    // see that function's doc comment. A nice-to-have enrichment, not a gate: the sheet renders and
    // works immediately regardless of whether or when this resolves, and a failure (offline, unknown
    // id) just leaves those hints absent rather than surfacing an error the reporter did not ask about.
    var ingredientDetail by remember { mutableStateOf<IngredientDetail?>(null) }
    LaunchedEffect(Unit) {
        ingredientDetail = runCatching { PocketNutritionApi.ingredientDetail(item.ingredientId) }.getOrNull()
    }

    var expandedCategory by remember { mutableStateOf<String?>(null) }
    var draftCategory by remember { mutableStateOf<String?>(null) }
    var draftError by remember { mutableStateOf<FeedbackErrorDef?>(null) }
    var draftValue by remember { mutableStateOf("") }
    var draftUnit by remember { mutableStateOf("") }
    val corrections = remember { mutableStateListOf<FeedbackCorrection>() }
    var comment by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(FeedbackStatus.IDLE) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun selectError(categoryCode: String, error: FeedbackErrorDef) {
        draftCategory = categoryCode
        draftError = error
        when (val input = error.input) {
            is FeedbackInput.Select -> {
                draftValue = input.options.firstOrNull()?.code ?: ""
                draftUnit = ""
            }
            is FeedbackInput.NumberUnit -> {
                draftValue = ""
                draftUnit = input.units.first()
            }
            else -> {
                draftValue = ""
                draftUnit = ""
            }
        }
    }

    fun addCorrection() {
        val error = draftError ?: return
        val categoryCode = draftCategory ?: return
        val value = draftValue.trim()
        if (value.isEmpty()) return
        corrections.add(
            FeedbackCorrection(
                category = categoryCode,
                code = error.code,
                value = value,
                unit = if (error.input is FeedbackInput.NumberUnit) draftUnit else null,
            ),
        )
        draftError = null
        draftCategory = null
        draftValue = ""
        if (status == FeedbackStatus.ERROR) status = FeedbackStatus.IDLE
    }

    val canSend = (corrections.isNotEmpty() || comment.trim().isNotEmpty()) &&
        status != FeedbackStatus.SENDING && status != FeedbackStatus.DONE

    fun submit() {
        if (!canSend) return
        status = FeedbackStatus.SENDING
        scope.launch {
            // Same reason as the analyse/search calls in the parent screen: cancellation is rethrown
            // rather than shown, since it fires only when the sheet is dismissed mid-request.
            try {
                sender.send(
                    FeedbackRequest(
                        name = item.label,
                        ingredientId = item.ingredientId.takeIf { it.isNotEmpty() },
                        corrections = corrections.toList(),
                        comment = comment.trim().takeIf { it.isNotEmpty() },
                        cookingMethod = item.cookingMethod,
                        measuredState = item.measuredState,
                        // No `source` at this call site: that only exists on a prediction result,
                        // which this row does not hold. Omitted rather than guessed — see
                        // FeedbackRequest's own doc comment.
                    ),
                )
                status = FeedbackStatus.DONE
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: ReportRefusedException) {
                errorMessage = Strings.active.reportRefusalText(failure.refusal)
                status = FeedbackStatus.ERROR
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = item.label,
            color = pnTheme.foreground,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
        )

        if (hasAccount == false) {
            Text(Strings.active.feedbackAccountTitle, color = pnTheme.foreground, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(Strings.active.feedbackAccountBody, color = pnTheme.foregroundSoft, fontSize = 14.sp)
            PrimaryButton(text = Strings.active.feedbackAccountAction, onClick = { showVault = true })
        } else if (status == FeedbackStatus.DONE) {
            Text(Strings.active.feedbackSuccess, color = pnTheme.foreground, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
        } else {
            Text(Strings.active.feedbackIntro, color = pnTheme.foregroundSoft, fontSize = 12.sp)

            if (corrections.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    corrections.forEachIndexed { index, correction ->
                        val category = FEEDBACK_CATEGORIES.first { it.code == correction.category }
                        val error = category.errors.first { it.code == correction.code }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(pnTheme.badSoft, RoundedCornerShape(PnRadius.Small))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val field = "${category.label(Strings.active)} › ${error.label(Strings.active)}"
                            Text(
                                text = correction.value?.let {
                                    val unit = correction.unit?.let { unit -> " $unit" }.orEmpty()
                                    Strings.active.feedbackCorrection(field = field, value = it + unit)
                                } ?: field,
                                color = pnTheme.danger,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "×",
                                color = pnTheme.danger,
                                fontSize = 16.sp,
                                modifier = Modifier
                                    .clickable { corrections.removeAt(index) }
                                    .semantics { contentDescription = Strings.active.feedbackRemoveCorrection }
                                    .padding(4.dp),
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FEEDBACK_CATEGORIES.forEach { category ->
                    val open = expandedCategory == category.code
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, pnTheme.foregroundSoft.copy(alpha = 0.25f), RoundedCornerShape(PnRadius.Small)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expandedCategory = if (open) null else category.code
                                    draftError = null
                                    draftCategory = null
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(category.label(Strings.active), color = pnTheme.foreground, fontSize = 14.sp)
                            PnIcon(if (open) R.drawable.ic_expand_less else R.drawable.ic_expand_more, tint = pnTheme.foregroundSoft, size = 18.dp)
                        }
                        if (open) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                category.errors.forEach { error ->
                                    val active = draftCategory == category.code && draftError?.code == error.code
                                    val current = feedbackCurrentValue(error.hint, item, ingredientDetail, Strings.active)
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = error.label(Strings.active) + (current?.let { " · " + Strings.active.feedbackCurrent(it) } ?: ""),
                                            color = if (active) pnTheme.tint else pnTheme.foregroundSoft,
                                            fontSize = 12.sp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectError(category.code, error) }
                                                .padding(vertical = 4.dp),
                                        )
                                        if (active) {
                                            FeedbackDraftInput(
                                                error = error,
                                                value = draftValue,
                                                unit = draftUnit,
                                                onValue = { draftValue = it },
                                                onUnit = { draftUnit = it },
                                            )
                                            TextButton(
                                                onClick = { addCorrection() },
                                                enabled = draftValue.isNotBlank(),
                                            ) {
                                                Text(Strings.active.feedbackAdd)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = comment,
                onValueChange = {
                    if (it.length <= 2000) {
                        comment = it
                        if (status == FeedbackStatus.ERROR) status = FeedbackStatus.IDLE
                    }
                },
                label = { Text(Strings.active.feedbackComment) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
            )

            Text(Strings.active.feedbackPrivacyNote, color = pnTheme.foregroundSoft, fontSize = 12.sp)

            if (status == FeedbackStatus.ERROR) {
                Text(
                    text = errorMessage ?: Strings.active.feedbackFailure,
                    color = pnTheme.danger,
                    fontSize = 12.sp,
                )
            }

            PrimaryButton(
                text = if (status == FeedbackStatus.SENDING) Strings.active.feedbackSubmitting else Strings.active.feedbackSubmit,
                enabled = canSend,
                onClick = { submit() },
            )
        }

        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text(Strings.active.feedbackClose, color = pnTheme.foregroundSoft)
        }

        Spacer(Modifier.height(8.dp))
    }
}

/** The typed value an error needs, switched on [FeedbackErrorDef.input]. Mirrors `DraftInput` in the sandbox. */
@Composable
private fun FeedbackDraftInput(
    error: FeedbackErrorDef,
    value: String,
    unit: String,
    onValue: (String) -> Unit,
    onUnit: (String) -> Unit,
) {
    when (val input = error.input) {
        is FeedbackInput.Select -> {
            var expanded by remember { mutableStateOf(false) }
            val label = input.options.firstOrNull { it.code == value }?.label?.invoke(Strings.active)
                ?: input.options.firstOrNull()?.label?.invoke(Strings.active).orEmpty()
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, pnTheme.foregroundSoft.copy(alpha = 0.4f), RoundedCornerShape(PnRadius.Small))
                        .clickable { expanded = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, color = pnTheme.foreground, fontSize = 13.sp)
                    PnIcon(R.drawable.ic_arrow_drop_down, tint = pnTheme.foregroundSoft)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    input.options.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label(Strings.active)) },
                            onClick = {
                                onValue(option.code)
                                expanded = false
                            },
                        )
                    }
                }
            }
        }
        is FeedbackInput.NumberUnit -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValue,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                var expanded by remember { mutableStateOf(false) }
                Box {
                    Row(
                        modifier = Modifier
                            .border(1.dp, pnTheme.foregroundSoft.copy(alpha = 0.4f), RoundedCornerShape(PnRadius.Small))
                            .clickable { expanded = true }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(unit, color = pnTheme.foreground, fontSize = 13.sp)
                        PnIcon(R.drawable.ic_arrow_drop_down, tint = pnTheme.foregroundSoft)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        input.units.forEach { u ->
                            DropdownMenuItem(
                                text = { Text(u) },
                                onClick = {
                                    onUnit(u)
                                    expanded = false
                                },
                            )
                        }
                    }
                }
            }
        }
        is FeedbackInput.Number -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValue,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                input.suffix?.let { Text(it, color = pnTheme.foregroundSoft, fontSize = 12.sp) }
            }
        }
        is FeedbackInput.Text -> {
            OutlinedTextField(
                value = value,
                onValueChange = onValue,
                placeholder = if (input.placeholder != null) {
                    { Text(input.placeholder.invoke(Strings.active)) }
                } else {
                    null
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
