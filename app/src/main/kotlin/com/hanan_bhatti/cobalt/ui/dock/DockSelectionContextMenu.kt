package com.hanan_bhatti.cobalt.ui.dock

import androidx.compose.runtime.Composable
import com.hanan_bhatti.cobalt.ui.components.notes.CobaltSelectionMenuHost

/** A service overlay owns its menu window; it cannot depend on Activity ActionMode. */
@Composable
internal fun DockSelectionContextMenu(content: @Composable () -> Unit) {
    CobaltSelectionMenuHost(content)
}
