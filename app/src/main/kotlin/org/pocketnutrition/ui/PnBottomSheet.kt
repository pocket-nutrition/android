// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/**
 * Every bottom sheet of the app: Material3's [ModalBottomSheet] on the theme's sheet ground.
 *
 * The sheet has a window of its own, whose status bar icons Material3 would pick from the sheet's content. They
 * sit on a header band in every case: the band of the page behind the scrim under a short sheet, the sheet's own
 * band when it reaches the top of the screen (a screen shown as a sheet has the header it has as a page, see
 * [PnHeader]), or the band of a taller sheet underneath. So they follow the theme's header, as on a page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PnBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    sheetGesturesEnabled: Boolean = true,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    shouldDismissOnClickOutside: Boolean = true,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.windowInsets },
    content: @Composable ColumnScope.() -> Unit,
) {
    val theme = LocalPnTheme.current
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        sheetGesturesEnabled = sheetGesturesEnabled,
        shape = shape,
        containerColor = theme.sheetGround,
        dragHandle = dragHandle,
        contentWindowInsets = contentWindowInsets,
        properties = ModalBottomSheetProperties(
            isAppearanceLightStatusBars = !theme.isHeaderDark,
            isAppearanceLightNavigationBars = !theme.isDark,
            shouldDismissOnClickOutside = shouldDismissOnClickOutside,
        ),
        content = content,
    )
}
