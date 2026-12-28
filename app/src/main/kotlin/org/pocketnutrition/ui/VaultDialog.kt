// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * The vault screen over what is on screen, for a report started without an account: closing it comes back to
 * the report, as the iOS sheet does.
 */
@Composable
internal fun VaultDialog(vaultSetup: @Composable (onClose: () -> Unit) -> Unit, onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false),
    ) {
        vaultSetup(onClose)
    }
}
