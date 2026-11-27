package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.ai.*
import com.example.ui.components.*
import com.example.ui.viewmodel.CobaltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun AiModelsSettingsScreen(viewModel: CobaltViewModel, onBack: () -> Unit, onUsage: () -> Unit) {
    val context = LocalContext.current
    val store = remember { AiProviderStore(context) }
    val revision by AiProviderStore.changes.collectAsState()
    val provider = remember(revision) { store.provider() }
    val audioProvider = remember(revision) { store.provider(audio = true) }
    val navigation = rememberNavController()
    var providerSheet by remember { mutableStateOf<Boolean?>(null) }
    var modelSheet by remember { mutableStateOf<Boolean?>(null) }
    var returnToModels by remember { mutableStateOf(false) }

    NoteStorageNavHost(navController = navigation, startDestination = "main") {
        composable("main") {
            // Observe store changes inside NavHost's composable scope so Navigation graph memoization never freezes subtitles
            val liveRevision by AiProviderStore.changes.collectAsState()
            val liveProvider = remember(liveRevision) { store.provider() }
            val liveAudioProvider = remember(liveRevision) { store.provider(audio = true) }
            val imageModel = remember(liveRevision, liveProvider) { store.model(liveProvider) }
            val audioModel = remember(liveRevision, liveAudioProvider) { store.model(liveAudioProvider, true) }
            NoteStorageRoute(navigation, this) {
                AiSettingsPage(stringResource(com.example.R.string.settings_page_ai_models_title), stringResource(com.example.R.string.settings_page_ai_models_subtitle), onBack) {
                    item {
                        SettingsGroupLabel(stringResource(com.example.R.string.ai_models_settings_screen_section_provider))
                        ExpressiveSettingsGroup {
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(liveProvider.labelResource),
                                leadingIcon = {
                                    SettingsIconBadge(
                                        icon = providerIcon(liveProvider),
                                        iconColor = if (liveProvider == AiProvider.CUSTOM) Color.Unspecified else null
                                    )
                                },
                                onClick = { providerSheet = false },
                                compact = true,
                                shape = RoundedCornerShape(24.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        key(liveProvider) { AiApiKeyCard(liveProvider, store) }
                    }
                    item {
                        SettingsGroupLabel(stringResource(com.example.R.string.ai_models_settings_screen_section_models))
                        ExpressiveSettingsGroup {
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.ai_models_image_model), subtitle = stringResource(R.string.ai_models_provider_model, stringResource(liveProvider.labelResource), imageModel.ifBlank { stringResource(R.string.ai_models_choose_model) }),
                                onClick = { modelSheet = false }, shape = connectedPillShape(0, 2), compact = true
                            )
                            ExpressiveSettingsNavigationItem(
                                title = stringResource(R.string.ai_models_audio_model), subtitle = stringResource(R.string.ai_models_provider_model, stringResource(liveAudioProvider.labelResource), audioModel.ifBlank { stringResource(R.string.ai_models_choose_model) }),
                                onClick = { modelSheet = true }, shape = connectedPillShape(1, 2), compact = true
                            )
                        }
                    }
                    item {
                        SettingsGroupLabel(stringResource(com.example.R.string.ai_models_settings_screen_section_activity))
                        ExpressiveSettingsNavigationItem(stringResource(R.string.ai_models_usage), onUsage, subtitle = stringResource(R.string.ai_models_usage_summary), compact = true,
                            leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_history) })
                    }
                    item {
                        ExpressiveSettingsNavigationItem(stringResource(com.example.R.string.settings_page_advanced_settings_title),
                            onClick = { navigation.navigate("advanced") { launchSingleTop = true } },
                            subtitle = stringResource(R.string.ai_models_advanced_summary), compact = true,
                            leadingIcon = { SettingsIconBadge(R.drawable.ic_custom_info) })
                    }
                }
            }
        }
        composable("advanced") {
            NoteStorageRoute(navigation, this) {
                AiAdvancedSettings(
                    viewModel = viewModel,
                    store = store,
                    onBack = { navigation.popBackStack() },
                    onGuide = { navigation.navigate("guide") { launchSingleTop = true } }
                )
            }
        }
        composable("guide") {
            NoteStorageRoute(navigation, this) {
                AiPromptGuide(
                    onBack = { navigation.popBackStack() }
                )
            }
        }
    }
    providerSheet?.let { audio ->
        AiProviderSheet(if (audio) audioProvider else provider, { providerSheet = null; if (returnToModels) { modelSheet = audio; returnToModels = false } }) { chosen ->
            store.select(chosen, audio)
            providerSheet = null
            if (returnToModels) { modelSheet = audio; returnToModels = false }
        }
    }
    modelSheet?.let { audio ->
        key(audio, if (audio) audioProvider else provider) {
            AiModelSheet(store, audio, { modelSheet = null }, {
                modelSheet = null
                returnToModels = true
                providerSheet = audio
            })
        }
    }
}

@Composable
internal fun AiSettingsPage(title: String, subtitle: String, onBack: () -> Unit, content: LazyListScope.() -> Unit) {
    val list = rememberLazyListState()
    val header = rememberCollapsibleTopBarState(list, maxHeight = 160.dp)
    val height = with(LocalDensity.current) { header.heightPx.toDp() }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).nestedScroll(header.nestedScrollConnection)) {
        LazyColumn(
            state = list, modifier = Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = height + 12.dp,
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp), content = content
        )
        CollapsibleCommonTopBar(title = title, subtitle = subtitle, collapseFraction = header.collapseFraction,
            headerHeight = height, onBackClick = onBack)
    }
}

@Composable
private fun AiApiKeyCard(provider: AiProvider, store: AiProviderStore) {
    val context = LocalContext.current
    val apiKeyLabel = stringResource(R.string.ai_provider_api_key, stringResource(provider.labelResource))
    var keyText by remember(provider) { mutableStateOf(store.key(provider)) }
    var endpoint by remember(provider) { mutableStateOf(store.endpoint(provider)) }
    var keyPage by remember(provider) { mutableStateOf(store.keyPage(provider).orEmpty()) }
    var visible by remember(provider) { mutableStateOf(false) }
    var saved by remember(provider) { mutableStateOf(false) }
    var error by remember(provider) { mutableStateOf<String?>(null) }
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = keyText,
                onValueChange = { keyText = it; saved = false; error = null },
                label = { Text(apiKeyLabel) },
                placeholder = { Text(stringResource(R.string.ai_models_settings_screen_paste_api_key)) },
                singleLine = true,
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            painter = painterResource(if (visible) R.drawable.ic_custom_eye_off else R.drawable.ic_custom_eye),
                            contentDescription = stringResource(if (visible) R.string.ai_hide_api_key else R.string.ai_show_api_key)
                        )
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                ),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = apiKeyLabel }
            )
            if (provider == AiProvider.CUSTOM) {
                AiFilledField(
                    value = endpoint,
                    onValueChange = { endpoint = it; saved = false },
                    label = stringResource(R.string.ai_models_endpoint),
                    placeholder = stringResource(R.string.ai_models_endpoint_example),
                    keyboardType = KeyboardType.Uri
                )
                AiFilledField(
                    value = keyPage,
                    onValueChange = { keyPage = it; saved = false },
                    label = stringResource(R.string.ai_models_key_page),
                    placeholder = stringResource(R.string.ai_models_key_page_example),
                    keyboardType = KeyboardType.Uri
                )
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            if (saved) Text(stringResource(R.string.ai_models_settings_screen_settings_saved), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    try {
                        store.saveConnection(provider, keyText, endpoint, keyPage)
                        saved = true
                        error = null
                    } catch (e: AiUrlValidationFailure) {
                        error = e.message ?: context.getString(R.string.ai_model_picker_url_error)
                    } catch (_: Exception) {
                        error = context.getString(R.string.ai_models_key_failed)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.ai_models_settings_screen_save), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
            val link = store.keyPage(provider)
            if (link != null) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TextButton(
                        onClick = { com.example.util.CobaltCustomTabsLauncher.launch(context, link) }
                    ) {
                        Text(
                            text = if (provider == AiProvider.GEMINI) stringResource(R.string.ai_get_gemini_key) else stringResource(R.string.ai_get_provider_key, stringResource(provider.labelResource)),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiProviderSheet(selected: AiProvider, onDismiss: () -> Unit, onSelect: (AiProvider) -> Unit) {
    SettingsBottomSheet(stringResource(R.string.ai_model_picker_choose_provider), stringResource(R.string.ai_model_picker_provider_help), onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiProvider.entries.forEach { provider ->
                val isSelected = provider == selected
                val foreground = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                Surface(
                    onClick = { onSelect(provider) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SettingsIconBadge(
                            icon = providerIcon(provider),
                            iconColor = if (provider == AiProvider.CUSTOM) Color.Unspecified else null
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(stringResource(provider.labelResource), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = foreground)
                            Text(
                                if (provider == AiProvider.CUSTOM) stringResource(R.string.ai_custom_endpoint) else stringResource(R.string.ai_use_provider_key, stringResource(provider.labelResource)),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) foreground.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiModelSheet(store: AiProviderStore, audio: Boolean, onDismiss: () -> Unit, onProvider: () -> Unit) {
    val context = LocalContext.current
    val configurationRevision by AiProviderStore.changes.collectAsState()
    val provider = store.provider(audio)
    val scope = rememberCoroutineScope()
    var models by remember(provider) { mutableStateOf(store.cachedModels(provider)) }
    var query by remember { mutableStateOf("") }
    var manual by remember { mutableStateOf("") }
    val selected = remember(provider, audio, configurationRevision) { store.model(provider, audio) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var setup by remember { mutableStateOf(false) }

    suspend fun refresh() {
        loading = true
        error = null
        try {
            val discovered = AiGateway(context).discover(store.connection(audio))
            models = discovered
            store.cacheModels(provider, discovered)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: Exception) {
            error = when (e) {
                is AiFailure, is AiUrlValidationFailure -> e.message
                else -> null
            } ?: context.getString(R.string.ai_model_picker_load_error)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(provider, configurationRevision) { refresh() }

    val filtered = remember(models, query) {
        if (query.isBlank()) models
        else models.filter { it.id.contains(query, true) || it.label.contains(query, true) }
    }

    val listState = rememberLazyListState()

    // Scroll selected model into viewport when sheet opens
    LaunchedEffect(filtered, selected) {
        if (selected.isNotBlank()) {
            val selectedIndex = filtered.indexOfFirst { it.id == selected }
            if (selectedIndex >= 0) {
                listState.scrollToItem(selectedIndex)
            }
        }
    }

    SettingsBottomSheet(
        title = if (audio) stringResource(R.string.ai_models_audio_model) else stringResource(R.string.ai_models_image_model),
        description = stringResource(R.string.ai_model_picker_provider_models, stringResource(provider.labelResource)),
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .heightIn(max = 620.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Outlined Search Field with Refresh inside
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.ai_models_settings_screen_search_models)) },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_custom_search),
                        contentDescription = stringResource(R.string.ai_models_settings_screen_a11y_search),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_custom_close),
                                    contentDescription = stringResource(R.string.ai_models_settings_screen_a11y_clear_search),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        IconButton(
                            enabled = !loading,
                            onClick = { scope.launch { refresh() } },
                            modifier = Modifier.size(32.dp)
                        ) {
                            if (loading) {
                                @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                                LoadingIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.primary)
                            } else {
                                Icon(
                                    painter = painterResource(R.drawable.ic_custom_sync),
                                    contentDescription = stringResource(R.string.ai_models_settings_screen_a11y_refresh_model_list),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Provider indicator and Change provider action
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            painter = painterResource(providerIcon(provider)),
                            contentDescription = null,
                            tint = if (provider == AiProvider.CUSTOM) Color.Unspecified else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(provider.labelResource),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                TextButton(onClick = onProvider) {
                    Text(stringResource(R.string.ai_models_settings_screen_change_provider))
                }
            }

            // Model Cards List
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                item {
                    if (audio && provider == AiProvider.OPENROUTER) {
                        Text(
                            text = stringResource(R.string.ai_models_settings_screen_choose_another_provider_for_voice_notes_cobalt_does_not),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    error?.let {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    if (filtered.isEmpty()) {
                        Text(
                            text = if (loading) stringResource(R.string.ai_model_picker_loading)
                            else if (query.isNotBlank()) stringResource(R.string.ai_model_picker_no_matches)
                            else stringResource(R.string.ai_model_picker_no_models),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                items(filtered, key = { it.id }) { model ->
                    val isSelected = selected == model.id
                    val isSupported = audio || model.support != AiImageSupport.NOT_ADVERTISED
                    val foreground = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface

                    Surface(
                        onClick = {
                            if (isSupported) {
                                store.saveModel(provider, model.id, audio)
                                onDismiss()
                            }
                        },
                        enabled = isSupported,
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = model.label.ifBlank { model.id },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = foreground
                            )
                            val support = when (model.support) {
                                AiImageSupport.NOT_ADVERTISED -> stringResource(R.string.ai_model_picker_no_image)
                                AiImageSupport.ADVERTISED -> stringResource(R.string.ai_model_picker_image_unchecked)
                                AiImageSupport.UNKNOWN -> ""
                            }
                            val subtext = if (support.isBlank()) model.id else
                                stringResource(R.string.ai_model_picker_model_support, model.id, support)
                            Text(
                                text = subtext,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) foreground.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Custom Model section
                item {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            AiFilledField(
                                value = manual,
                                onValueChange = { manual = it },
                                label = stringResource(R.string.ai_models_custom_model_id),
                                placeholder = stringResource(R.string.ai_model_picker_exact_id)
                            )
                        }
                        if (manual.isNotBlank()) {
                            Button(
                                onClick = {
                                    store.saveModel(provider, manual.trim(), audio)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text(stringResource(R.string.ai_models_settings_screen_apply))
                            }
                        }
                    }

                    // Centered API key setup link button at the end
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp, bottom = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        TextButton(onClick = { setup = !setup }) {
                            Text(if (setup) stringResource(R.string.ai_model_picker_close_setup) else stringResource(R.string.ai_model_picker_open_setup))
                        }
                    }

                    if (setup) {
                        Spacer(Modifier.height(8.dp))
                        AiApiKeyCard(provider, store)
                    }
                }
            }
        }
    }
}

@Composable
internal fun aiFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent
)

@Composable
internal fun AiFilledField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    minLines: Int = 1,
    maxLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    info: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        if (info != null) {
            AiInfoLabel(label, info)
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = if (info == null) { { Text(label) } } else null,
            placeholder = { Text(placeholder) },
            singleLine = maxLines == 1,
            minLines = minLines,
            maxLines = maxLines,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            ),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label }
        )
    }
}

/** Tap-to-open explanation anchored to its label; dismisses on outside tap or Back. */
@Composable
internal fun AiInfoLabel(label: String, explanation: String, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Box {
            IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(40.dp)) {
                Icon(painterResource(R.drawable.ic_custom_info), contentDescription = stringResource(com.example.R.string.a11y_about_setting, label),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
            if (expanded) RoundedInfoPopup(stringResource(com.example.R.string.a11y_about_setting, label), explanation) { expanded = false }
        }
    }
}

internal fun providerIcon(provider: AiProvider): Int = when (provider) {
    AiProvider.GEMINI -> R.drawable.ic_ai_provider_gemini
    AiProvider.OPENAI -> R.drawable.ic_ai_provider_openai
    AiProvider.GROQ -> R.drawable.ic_ai_provider_groq
    AiProvider.OPENROUTER -> R.drawable.ic_ai_provider_openrouter
    AiProvider.CUSTOM -> R.drawable.ic_ai_provider_openapi
}
