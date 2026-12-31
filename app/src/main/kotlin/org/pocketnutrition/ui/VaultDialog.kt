// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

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
        // The dialog has a window of its own: its status bar icons follow the header band of the screen it shows.
        val theme = LocalPnTheme.current
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !theme.isHeaderDark
            }
        }
        vaultSetup(onClose)
    }
}
