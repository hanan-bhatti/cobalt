package com.hanan_bhatti.cobalt.ui.components.navigation

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.theme.LocalIsDarkTheme
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurredSheetDialog
import com.hanan_bhatti.cobalt.ui.components.common.LocalCobaltHazeState

/**
 * Blurred action sheet used by the radial FAB for More / Image picker etc.
 * Delegates to [CobaltBlurredSheetDialog] for consistent scrim + frosted/liquid-glass surface.
 */
@Composable
internal fun FabActionSheet(
    title: String,
    items: List<RadialMenuItem>,
    onDismiss: () -> Unit,
    hazeState: HazeState? = LocalCobaltHazeState.current,
    @Suppress("UNUSED_PARAMETER") useBlur: Boolean = false
) {
    BackHandler { onDismiss() }

    CobaltBlurredSheetDialog(
        onDismiss = onDismiss,
        hazeState = hazeState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.75f).dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            items.forEach { item ->
                Surface(
                    onClick = { onDismiss(); item.action() },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(painterResource(item.iconResId), null, tint = item.color, modifier = Modifier.size(22.dp))
                        Text(item.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

/** System pickers return into the normal reviewable Capture draft; never auto-save. */
@Composable
internal fun rememberFabImageAction(
    viewModel: CobaltViewModel,
    hazeState: HazeState? = null,
    useBlur: Boolean = false
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var visible by remember { mutableStateOf(false) }
    var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) viewModel.handleSharedMultipleImages(uris)
    }
    val cameraContract = remember { object : ActivityResultContracts.TakePicture() {
        override fun createIntent(context: android.content.Context, input: android.net.Uri): android.content.Intent =
            super.createIntent(context, input).apply {
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                clipData = android.content.ClipData.newRawUri(context.getString(com.hanan_bhatti.cobalt.R.string.clipboard_camera_capture), input)
            }
    } }
    val camera = rememberLauncherForActivityResult(cameraContract) { success ->
        val path = cameraPath
        cameraPath = null
        if (path != null) {
            if (success) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
                viewModel.handleSharedIntent("image/jpeg", null, uri)
                // The source is kept until staging finishes; existing aged-share cache cleanup reclaims it.
            } else scope.launch(Dispatchers.IO) { File(path).delete() }
        }
    }
    if (visible) FabActionSheet(
        title = context.getString(com.hanan_bhatti.cobalt.R.string.capture_sheet_add_image),
        items = listOf(
            RadialMenuItem(R.drawable.ic_custom_image, context.getString(com.hanan_bhatti.cobalt.R.string.capture_sheet_choose_gallery), MaterialTheme.colorScheme.primary) {
                try { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                catch (_: Exception) { Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_fab_capture_sheets_the_image_picker_is_unavailable_try_sharing_an, Toast.LENGTH_LONG).show() }
            },
            RadialMenuItem(R.drawable.ic_capture_camera, context.getString(com.hanan_bhatti.cobalt.R.string.capture_sheet_take_photo), MaterialTheme.colorScheme.primary) {
                scope.launch {
                    try {
                        val uri = withContext(Dispatchers.IO) {
                            val dir = File(context.cacheDir, "shares/capture").apply { check(mkdirs() || isDirectory) }
                            val file = File.createTempFile("capture-", ".jpg", dir)
                            cameraPath = file.path
                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        }
                        camera.launch(uri)
                    } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                    catch (_: Exception) {
                        cameraPath?.let { path -> withContext(Dispatchers.IO) { File(path).delete() } }
                        cameraPath = null
                        Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_fab_capture_sheets_the_camera_is_unavailable_you_can_choose_an_ima, Toast.LENGTH_LONG).show()
                    }
                }
            }
        ),
        onDismiss = { visible = false },
        hazeState = hazeState,
        useBlur = useBlur
    )
    return { visible = true }
}
