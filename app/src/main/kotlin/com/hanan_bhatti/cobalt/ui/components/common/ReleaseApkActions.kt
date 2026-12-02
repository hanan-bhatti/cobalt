package com.hanan_bhatti.cobalt.ui.components.common

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.util.CobaltCustomTabsLauncher
import com.hanan_bhatti.cobalt.util.GitHubReleaseRepository
import com.hanan_bhatti.cobalt.util.ReleaseApk
import com.hanan_bhatti.cobalt.util.ReleaseApkVariant
import com.hanan_bhatti.cobalt.util.ReleaseFeedException
import com.hanan_bhatti.cobalt.util.formatReleaseSize
import com.hanan_bhatti.cobalt.util.localizedMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** An APK action always revalidates the selected version/asset before opening its URL. */
@Composable
fun ReleaseApkActions(
    version: String, assets: List<ReleaseApk>, releaseUrl: String? = null,
    onDownloadOpened: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember(version) { mutableStateOf(false) }
    var error by remember(version) { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (assets.isEmpty()) Text(stringResource(R.string.release_apk_actions_download_unavailable), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        assets.forEach { asset ->
            OutlinedButton(enabled = !busy, onClick = {
                busy = true; error = null
                scope.launch {
                    try {
                        val confirmed = GitHubReleaseRepository.verifyApk(context, version, asset)
                        CobaltCustomTabsLauncher.launch(context, confirmed.url)
                        onDownloadOpened()
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (failure: Exception) {
                        error = (failure as? ReleaseFeedException)?.reason?.localizedMessage(context)
                            ?: context.getString(com.hanan_bhatti.cobalt.R.string.release_apk_confirm_failed)
                    }
                    finally { busy = false }
                }
            }) {
                if (busy) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                else Icon(painterResource(R.drawable.ic_custom_download), null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                val label = stringResource(when (asset.variant) {
                    ReleaseApkVariant.Standard -> R.string.release_apk_standard
                    ReleaseApkVariant.Foss -> R.string.release_apk_foss
                    ReleaseApkVariant.Play -> R.string.release_apk_play
                })
                val size = formatReleaseSize(context, asset.sizeBytes)
                Text(if (size == null) label else stringResource(R.string.release_apk_with_size, label, size))
            }
        }
        if (error != null) Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        if (!releaseUrl.isNullOrBlank()) TextButton(onClick = { CobaltCustomTabsLauncher.launch(context, releaseUrl) }) {
            Text(stringResource(R.string.release_apk_actions_view_github_release))
        }
    }
}
