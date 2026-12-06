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
import kotlinx.coroutines.launch
import org.pocketnutrition.R
import org.pocketnutrition.api.BarcodeProduct
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.api.PocketNutritionApi
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius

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
    var isReportSent: Boolean by mutableStateOf(false)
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
                    if (notFoundCode != ean13) isReportSent = false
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

    /** "Report this product": the code to report, once per code; null when there is nothing to send. */
    fun report(): String? {
        if (isReportSent) return null
        return notFoundCode?.also { isReportSent = true }
    }
}

/**
 * The barcode flow, from the live camera to a product handed to [onFound]: a port of iOS
 * `BarcodeScanFlowView`. While the lookup runs the camera stays up under a light card; a product the
 * catalogue does not know and a lookup that failed each get their own card, with "Retry" back to the
 * camera. A product found without nutrient values is still handed to [onFound]: the meal row says so.
 *
 * [onReportMissing] sends the report from the caller's scope, so closing the flow right after the tap
 * does not cancel it.
 */
@Composable
fun BarcodeScanFlow(
    onFound: (BarcodeProduct) -> Unit,
    onReportMissing: (ean13: String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = Strings.active
    val state = remember {
        BarcodeScanState(hasCamera = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY))
    }

    Box(
        modifier = Modifier.fillMaxSize().background(PnColor.SurfaceInverse),
        contentAlignment = Alignment.Center,
    ) {
        when (val stage = state.stage) {
            ScanStage.Unavailable -> ScanMessageCard(
                title = strings.SCAN_UNAVAILABLE_TITLE,
                body = strings.SCAN_UNAVAILABLE,
                primary = strings.SCAN_CLOSE,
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
                if (stage == ScanStage.LookingUp) LookingUpCard(strings.SCAN_LOOKING_UP)
            }

            ScanStage.NotFound -> ScanMessageCard(
                title = strings.SCAN_NOT_FOUND_TITLE,
                body = strings.SCAN_NOT_FOUND,
                primary = strings.RETRY,
                onPrimary = state::retry,
                secondary = strings.SEARCH_CANCEL,
                onSecondary = onClose,
                tertiary = if (state.isReportSent) strings.SCAN_REPORT_SENT else strings.SCAN_REPORT,
                onTertiary = if (state.isReportSent) null else {
                    { state.report()?.let(onReportMissing) }
                },
            )

            is ScanStage.Failed -> ScanMessageCard(
                title = strings.SCAN_ERROR_TITLE,
                body = strings.error(stage.reason),
                primary = strings.RETRY,
                onPrimary = state::retry,
                secondary = strings.SEARCH_CANCEL,
                onSecondary = onClose,
            )
        }
    }
}

/**
 * The wait, on a light card like the flow's other cards: the loader's tile is the dark green of the
 * camera's surround and would vanish into it. The loader says the words for a screen reader, so the
 * text under it is not read twice.
 */
@Composable
private fun LookingUpCard(label: String) {
    Column(
        modifier = Modifier.scanCard(PnRadius.Default).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LogoLoader(contentDescription = label, modifier = Modifier.size(48.dp))
        Text(label, color = PnColor.InkDefault, fontSize = 16.sp, modifier = Modifier.clearAndSetSemantics {})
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
            .scanCard(CARD_RADIUS)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The cards' mark, iOS's barcode.viewfinder. Decorative: the title below says what the card is about.
        PnIcon(R.drawable.ic_barcode_scanner, tint = PnColor.BrandLeaf, size = 40.dp)
        Text(
            text = title,
            color = PnColor.InkDefault,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Text(text = body, color = PnColor.InkSoft, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
        PrimaryButton(text = primary, onClick = onPrimary)
        if (secondary != null && onSecondary != null) {
            TextButton(onClick = onSecondary) {
                Text(secondary, color = PnColor.InkSoft, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }
        if (tertiary != null) {
            TextButton(onClick = { onTertiary?.invoke() }, enabled = onTertiary != null) {
                Text(
                    text = tertiary,
                    color = if (onTertiary == null) PnColor.InkSoft else PnColor.BrandLeafDeep,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private val CARD_RADIUS = 20.dp

private fun Modifier.scanCard(radius: Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return background(PnColor.SurfaceCard, shape).border(1.dp, PnColor.InkLine, shape)
}
