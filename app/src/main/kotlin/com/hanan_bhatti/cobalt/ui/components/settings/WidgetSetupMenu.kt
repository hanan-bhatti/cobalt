package com.hanan_bhatti.cobalt.ui.components.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.components.common.CobaltCleanMenuItem
import com.hanan_bhatti.cobalt.ui.components.common.CobaltOriginPopupMenu
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltHazeState
import com.hanan_bhatti.cobalt.ui.components.common.rememberCobaltBlurEnabled

@Composable
internal fun WidgetSetupMenu(onRemove: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val widgetOptionsTitle = stringResource(R.string.widget_setup_menu_widget_options)
    val blurSettings = LocalCobaltBlurSettings.current
    val hazeState = LocalCobaltHazeState.current
    val useBlur = rememberCobaltBlurEnabled(blurSettings)
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val menuWidth = (screenWidth - 32.dp).coerceIn(180.dp, 260.dp)

    Box {
        IconButton(onClick = { open = !open }) {
            Icon(painterResource(R.drawable.ic_custom_more_vert), widgetOptionsTitle)
        }
        CobaltOriginPopupMenu(
            expanded = open,
            onDismissRequest = { open = false },
            alignment = Alignment.TopEnd,
            transformOrigin = TransformOrigin(1f, 0f),
            hazeState = hazeState,
            blurSettings = blurSettings,
            useBlur = useBlur,
            verticalOffset = 48.dp,
            width = menuWidth
        ) {
            CobaltCleanMenuItem(
                label = stringResource(R.string.widget_setup_menu_remove_saved_setup),
                iconRes = R.drawable.ic_widget_remove_setup,
                accentColor = MaterialTheme.colorScheme.error,
                isDestructive = true,
                onClick = {
                    open = false
                    onRemove()
                }
            )
        }
    }
}
