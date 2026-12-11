// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.content.Context
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.core.content.edit
import org.pocketnutrition.core.design.PnColor

// The meal photo's twin of the microphone explainer: where the photo goes, said before the first one.
// The microphone has its system prompt to hang the explainer on; a library photo raises none, so the
// explainer is shown once, on the first tap of the camera, before the camera-or-library menu. As on iOS
// (`DictationSession.tapPhoto`), the vault comes first: without one, the tap explains that it is needed.

private const val PREFS_NAME = "meal_photo"
private const val KEY_EXPLAINED = "explained"

/** What a tap on the meal builder's camera leads to. */
internal enum class PhotoTap {
    /** Whether a vault account is linked is still being read: the tap does nothing. */
    WAIT,
    EXPLAIN_VAULT,
    /** First photo: the explainer, then the source menu. */
    EXPLAIN,
    /** Camera or library. */
    CHOOSE_SOURCE,
}

/** [vaultLinked] is null until the session has been read; [explained] once the explainer was continued from. */
internal fun photoTap(vaultLinked: Boolean?, explained: Boolean): PhotoTap = when (captureTap(vaultLinked)) {
    CaptureTap.WAIT -> PhotoTap.WAIT
    CaptureTap.EXPLAIN_VAULT -> PhotoTap.EXPLAIN_VAULT
    CaptureTap.CAPTURE -> if (explained) PhotoTap.CHOOSE_SOURCE else PhotoTap.EXPLAIN
}

fun isMealPhotoExplained(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_EXPLAINED, false)

fun markMealPhotoExplained(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { putBoolean(KEY_EXPLAINED, true) }
}

/** "Continue" and "Cancel", as on iOS: Cancel leaves it to be shown again on the next tap. */
@Composable
fun PhotoExplainerDialog(onContinue: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.active.PHOTO_EXPLAINER_TITLE, color = PnColor.InkDefault) },
        text = { Text(Strings.active.PHOTO_EXPLAINER_BODY, color = PnColor.InkSoft) },
        confirmButton = {
            TextButton(onClick = onContinue) { Text(Strings.active.MIC_EXPLAIN_CONTINUE, color = PnColor.BrandLeafDeep) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(Strings.active.SEARCH_CANCEL, color = PnColor.InkSoft) }
        },
        containerColor = PnColor.SurfaceCard,
    )
}
