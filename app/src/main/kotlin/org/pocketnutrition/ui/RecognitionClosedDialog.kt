// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import org.pocketnutrition.core.design.PnColor

/**
 * The recognition server does not take this account's captures: shown in place of a recording, the
 * camera or the photo library, with one "OK". As iOS.
 */
@Composable
internal fun RecognitionClosedDialog(onDismiss: () -> Unit) {
    val strings = Strings.active
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.RECOGNITION_NOTICE_TITLE, color = PnColor.InkDefault) },
        text = { Text(strings.RECOGNITION_CLOSED_BODY, color = PnColor.InkSoft) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.ROW_CONFIRM, color = PnColor.BrandLeafDeep) }
        },
        containerColor = PnColor.SurfaceCard,
    )
}
