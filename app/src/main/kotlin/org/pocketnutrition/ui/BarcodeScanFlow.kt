// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.pocketnutrition.R
import org.pocketnutrition.api.BarcodeProduct
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.api.PocketNutritionApi
import org.pocketnutrition.core.ReportRefusal
import org.pocketnutrition.core.ReportRefusedException
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.design.PnTheme

/**
 * Where the barcode flow stands once the camera may be used: the lookup half of iOS
 * `BarcodeScanFlowView.Stage`. The permission half is settled before the flow opens, by the dialogs in
 * `CameraPermission.kt`.
 */
internal sealed interface ScanStage {
    /** A device with no camera. */
    data object Unavailable : ScanStage
    data object Scanning : ScanStage
    data object LookingUp : ScanStage
    data object NotFound : ScanStage
    /** The lookup did not get an answer; [reason] follows the "Error:" prefix. */
    data class Failed(val reason: String) : ScanStage
}

/**
 * The flow's state, kept apart from the composable so its rules can be tested: a detection starts a
 * lookup only while scanning, each outcome has its own stage, and "Retry" goes back to the camera.
 */
internal class BarcodeScanState(hasCamera: Boolean) {
    var stage: ScanStage by mutableStateOf(if (hasCamera) ScanStage.Scanning else ScanStage.Unavailable)
        private set

    /** The code the catalogue did not know, so it can be reported once with "Report this product". */
    var notFoundCode: String? by mutableStateOf(null)
        private set

    /** The report of [notFoundCode]. */
    var report: MissingReport by mutableStateOf(MissingReport.Idle)
        private set

    /**
     * Looks [ean13] up and returns the product to add, or null when there is none to add (the stage
     * then says why).
     *
     * The stage check is the real guard against a second detection turning into a second addition. The
     * camera composable has its own `hasFired` flag, but it lives with the camera, which Compose may
     * recreate while the product is still in frame; this state does not depend on it.
     */
    suspend fun lookUp(
        ean13: String,
        lookup: suspend (String) -> BarcodeProduct?,
        failureText: (Exception) -> String,
    ): BarcodeProduct? {
        if (stage != ScanStage.Scanning) return null
        stage = ScanStage.LookingUp
        return try {
            lookup(ean13).also { found ->
                if (found == null) {
                    if (notFoundCode != ean13) report = MissingReport.Idle
                    notFoundCode = ean13
                    stage = ScanStage.NotFound
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            stage = ScanStage.Failed(failureText(failure))
            null
        }
    }

    /** "Retry", from a product not found or a failed lookup: back to the camera. */
    fun retry() {
        if (stage == ScanStage.NotFound || stage is ScanStage.Failed) stage = ScanStage.Scanning
    }

    /** "Report this product": sent once per code; a refused report can be tried again. */
    suspend fun reportMissing(send: suspend (ean13: String) -> Unit) {
        val code = notFoundCode ?: return
        if (report == MissingReport.Sending || report == MissingReport.Sent) return
        report = MissingReport.Sending
        val outcome = try {
            send(code)
            MissingReport.Sent
        } catch (refused: ReportRefusedException) {
            if (refused.refusal == ReportRefusal.AccountNeeded) MissingReport.AccountNeeded else MissingReport.Refused(refused.refusal)
        }
        // Another product may have been scanned meanwhile: this answer is not about it.
        if (notFoundCode == code) report = outcome
    }

    /** "Cancel" on the account card: back to the product not found. */
    fun forgetReport() {
        if (report == MissingReport.AccountNeeded) report = MissingReport.Idle
    }
}

internal sealed interface MissingReport {
    data object Idle : MissingReport
    data object Sending : MissingReport
    data object Sent : MissingReport

    /** No linked vault account: the card explains it and offers to create one. */
    data object AccountNeeded : MissingReport
    data class Refused(val refusal: ReportRefusal) : MissingReport
}

/**
 * The barcode flow, from the live camera to a product handed to [onFound]: a port of iOS
 * `BarcodeScanFlowView`. While the lookup runs the camera stays up under a light card; a product the
 * catalogue does not know and a lookup that failed each get their own card, with "Retry" back to the
 * camera. A product found without nutrient values is still handed to [onFound]: the meal row says so.
 *
 * [reportScope] is the caller's, so closing the flow right after "Report this product" does not cancel the report.
 */
@Composable
fun BarcodeScanFlow(
    onFound: (BarcodeProduct) -> Unit,
    reportScope: CoroutineScope,
    vaultSetup: @Composable (onClose: () -> Unit) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = Strings.active
    val state = remember {
        BarcodeScanState(hasCamera = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY))
    }

    val report: () -> Unit = { reportScope.launch { state.reportMissing(::reportMissingBarcode) } }
    var showVault by remember { mutableStateOf(false) }
    if (showVault) {
        // With an account now linked, the report the person asked for goes out without a second tap; without
        // one, the account card comes back.
        VaultDialog(vaultSetup) {
            showVault = false
            report()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(PnColor.SurfaceInverse),
        contentAlignment = Alignment.Center,
    ) {
        when (val stage = state.stage) {
            ScanStage.Unavailable -> ScanMessageCard(
                title = strings.scanUnavailableTitle,
                body = strings.scanUnavailable,
                primary = strings.addScreenClose,
                onPrimary = onClose,
            )

            // One branch for both stages: two would let Compose dispose the camera and bind it again
            // right as a lookup begins.
            ScanStage.Scanning, ScanStage.LookingUp -> {
                BarcodeScannerScreen(
                    onBarcodeDetected = { ean13 ->
                        scope.launch {
                            state.lookUp(
                                ean13 = ean13,
                                lookup = { PocketNutritionApi.lookupBarcode(it, LanguageSettings.effective) },
                                failureText = { strings.failureText(it) ?: it.toString() },
                            )?.let(onFound)
                        }
                    },
                    onClose = onClose,
                    showHint = stage == ScanStage.Scanning,
                )
                if (stage == ScanStage.LookingUp) LookingUpCard(strings.scanLookingUp)
            }

            ScanStage.NotFound -> if (state.report == MissingReport.AccountNeeded) ScanMessageCard(
                title = strings.feedbackAccountTitle,
                body = strings.feedbackAccountBody,
                primary = strings.feedbackAccountAction,
                onPrimary = { showVault = true },
                secondary = strings.searchCancel,
                onSecondary = state::forgetReport,
            ) else ScanMessageCard(
                title = strings.scanNotFoundTitle,
                body = (state.report as? MissingReport.Refused)?.let { strings.reportRefusalText(it.refusal) } ?: strings.scanNotFound,
                primary = strings.errorsRetry,
                onPrimary = state::retry,
                secondary = strings.searchCancel,
                onSecondary = onClose,
                tertiary = when (state.report) {
                    MissingReport.Sent -> strings.scanReportSent
                    MissingReport.Sending -> strings.feedbackSubmitting
                    else -> strings.scanReport
                },
                onTertiary = report.takeIf { state.report != MissingReport.Sent && state.report != MissingReport.Sending },
            )

            is ScanStage.Failed -> ScanMessageCard(
                title = strings.scanErrorTitle,
                body = strings.errorsPrefix(stage.reason),
                primary = strings.errorsRetry,
                onPrimary = state::retry,
                secondary = strings.searchCancel,
                onSecondary = onClose,
            )
        }
    }
}

/**
 * The wait, on a card like the flow's other cards: the loader's tile is the dark green of the
 * camera's surround and would vanish into it. The loader says the words for a screen reader, so the
 * text under it is not read twice.
 */
@Composable
private fun LookingUpCard(label: String) {
    Column(
        modifier = Modifier.scanCard(pnTheme, PnRadius.Default).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LogoLoader(contentDescription = label, modifier = Modifier.size(48.dp))
        Text(label, color = pnTheme.foreground, fontSize = 16.sp, modifier = Modifier.clearAndSetSemantics {})
    }
}

/** One of the flow's cards: what happened, then up to three ways on, the same layout as on iOS. */
@Composable
private fun ScanMessageCard(
    title: String,
    body: String,
    primary: String,
    onPrimary: () -> Unit,
    secondary: String? = null,
    onSecondary: (() -> Unit)? = null,
    tertiary: String? = null,
    /** Null shows [tertiary] as done, no longer a button. */
    onTertiary: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .safeDrawingPadding()
            .padding(32.dp)
            .fillMaxWidth()
            .scanCard(pnTheme, CARD_RADIUS)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The cards' mark, iOS's barcode.viewfinder. Decorative: the title below says what the card is about.
        PnIcon(R.drawable.ic_barcode_scanner, tint = pnTheme.accent, size = 40.dp)
        Text(
            text = title,
            color = pnTheme.foreground,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Text(text = body, color = pnTheme.foregroundSoft, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
        PrimaryButton(text = primary, onClick = onPrimary)
        if (secondary != null && onSecondary != null) {
            TextButton(onClick = onSecondary) {
                Text(secondary, color = pnTheme.foregroundSoft, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }
        if (tertiary != null) {
            TextButton(onClick = { onTertiary?.invoke() }, enabled = onTertiary != null) {
                Text(
                    text = tertiary,
                    color = if (onTertiary == null) pnTheme.foregroundSoft else pnTheme.tint,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private val CARD_RADIUS = 20.dp

private fun Modifier.scanCard(theme: PnTheme, radius: Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return background(theme.cardBackground, shape).border(1.dp, theme.hairline, shape)
}
