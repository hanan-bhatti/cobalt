package com.example.ui.components

import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.*
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.activity.compose.BackHandler
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.CustomFolderEntity
import com.example.ui.screens.FolderDirectoryItem
import com.example.ui.screens.FolderIcon
import com.example.ui.screens.PinnedFolderCard
import com.example.ui.screens.folderPresetColors
import com.example.ui.screens.folderPresetIcons
import com.example.ui.screens.parseHexColor
import dev.chrisbanes.haze.HazeState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderBottomSheet(
    isVisible: Boolean,
    onDismiss: () -> Unit,
    initialFolder: CustomFolderEntity? = null,
    initialItemCount: Int = 0,
    onSave: (CustomFolderEntity, String?) -> Unit,
    onDelete: ((CustomFolderEntity) -> Unit)? = null,
    useBlur: Boolean = false,
    hazeState: HazeState? = null,
    existingFolderNames: List<String> = emptyList()
) {
    val focusManager = LocalFocusManager.current
    val titleFocusRequester = remember { FocusRequester() }
    val imePadding = WindowInsets.ime.asPaddingValues().calculateBottomPadding()

    // State that reacts to initialFolder changes perfectly
    var folderNameInput by remember(initialFolder) { mutableStateOf(initialFolder?.name ?: "") }
    var selectedColorHex by remember(initialFolder) { mutableStateOf(initialFolder?.colorHex ?: folderPresetColors.first().first) }
    var selectedIconName by remember(initialFolder) { mutableStateOf(initialFolder?.iconName ?: folderPresetIcons.first()) }
    var isPinned by remember(initialFolder) { mutableStateOf(initialFolder?.isPinned ?: false) }
    val originalName = initialFolder?.name

    val trimmedInput = folderNameInput.trim()
    val isOverLimit = folderNameInput.length > 50
    val isDuplicate = remember(trimmedInput, existingFolderNames, initialFolder) {
        trimmedInput.isNotBlank() &&
        (initialFolder == null || !trimmedInput.equals(initialFolder.name.trim(), ignoreCase = true)) &&
        existingFolderNames.any { it.trim().equals(trimmedInput, ignoreCase = true) }
    }
    val hasFolderError = isDuplicate || isOverLimit

    LaunchedEffect(isVisible) {
        if (isVisible && initialFolder == null) {
            // Auto-focus only if creating a new folder
            try {
                titleFocusRequester.requestFocus()
            } catch (e: Exception) {}
        }
    }

    val previewFolder = CustomFolderEntity(
        name = if (folderNameInput.isBlank()) stringResource(R.string.bookmark_transfer_rows_new_folder) else folderNameInput,
        colorHex = selectedColorHex,
        iconName = selectedIconName,
        isPinned = isPinned,
        isSynced = initialFolder?.isSynced ?: false
    )

    val transitionState = remember { MutableTransitionState(isVisible) }
    transitionState.targetState = isVisible

    if (transitionState.currentState || transitionState.targetState || !transitionState.isIdle) {
        BackHandler(enabled = isVisible) {
            onDismiss()
            focusManager.clearFocus()
        }
        // Use Dialog so the sheet appears above MainActivity's bottom bar layer
        Dialog(
            onDismissRequest = {
                onDismiss()
                focusManager.clearFocus()
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            AnimatedVisibility(
                visibleState = transitionState,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val blurSettings = LocalCobaltBlurSettings.current
                    val isDarkTheme = com.example.ui.theme.LocalIsDarkTheme.current
                    val scrimSurface = if (isDarkTheme) Color.Black else MaterialTheme.colorScheme.surfaceContainerLowest
                    val scrimTint = if (isDarkTheme) {
                        (blurSettings.tintStrength * 0.9f).coerceIn(0.18f, 0.50f)
                    } else {
                        (blurSettings.tintStrength * 0.65f).coerceIn(0.12f, 0.34f)
                    }
                    val scrimModifier = if (useBlur && hazeState != null) {
                        Modifier
                            .fillMaxSize()
                            .cobaltHazeEffect(
                                hazeState = hazeState,
                                surfaceColor = scrimSurface,
                                settings = blurSettings,
                                isScrim = true,
                                tintAlphaOverride = scrimTint
                            )
                    } else {
                        Modifier
                            .fillMaxSize()
                            .background(scrimSurface.copy(alpha = if (isDarkTheme) 0.55f else 0.68f))
                    }

                    // Blurred Scrim
                    Box(
                        modifier = scrimModifier.clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                onDismiss()
                                focusManager.clearFocus()
                            }
                        )
                    )

                    // Bottom Sheet Content
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp)
                            .padding(bottom = imePadding + 8.dp),
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                        ) {
                            // Folder Preview
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isPinned) {
                                    PinnedFolderCard(
                                        folder = previewFolder,
                                        count = initialItemCount,
                                        modifier = Modifier.width(160.dp),
                                        onClick = {},
                                        onCustomize = {}
                                    )
                                } else {
                                    FolderDirectoryItem(
                                        folder = previewFolder,
                                        count = initialItemCount,
                                        modifier = Modifier.fillMaxWidth(0.9f),
                                        onClick = {},
                                        onCustomize = {}
                                    )
                                }
                            }

                            // Simple Input Field with 50-char hard stop & language-aware subscript counter
                            val maxFolderChars = 50
                            CompositionLocalProvider(LocalLayoutDirection provides resolveInputLayoutDirection(folderNameInput)) {
                                BasicTextField(
                                    value = folderNameInput,
                                    onValueChange = { incoming ->
                                        folderNameInput = clampWithCharLimit(folderNameInput, incoming, maxFolderChars)
                                    },
                                    textStyle = MaterialTheme.typography.headlineMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        textDirection = TextDirection.Content
                                    ),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (folderNameInput.isNotBlank() && !isDuplicate && !isOverLimit) {
                                                onSave(previewFolder, originalName)
                                                onDismiss()
                                                focusManager.clearFocus()
                                            }
                                        }
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    decorationBox = { innerTextField ->
                                        if (folderNameInput.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.folder_bottom_sheet_folder_name),
                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                        innerTextField()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(titleFocusRequester)
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            HorizontalDivider(
                                thickness = if (hasFolderError) 1.5.dp else 0.75.dp,
                                color = if (hasFolderError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                                modifier = Modifier.fillMaxWidth()
                            )

                            CharacterLimitSubscript(
                                text = folderNameInput,
                                maxLength = maxFolderChars
                            )

                            // Inline duplicate / over limit notice
                            AnimatedVisibility(
                                visible = hasFolderError,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    Icon(
                                        painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_custom_close),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isDuplicate) stringResource(R.string.folder_name_duplicate) else stringResource(R.string.folder_name_too_long),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            // Pin Switch
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.folder_bottom_sheet_pin_to_home),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Switch(
                                    checked = isPinned,
                                    onCheckedChange = { isPinned = it }
                                )
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            // Color Picker
                            Text(stringResource(R.string.folder_bottom_sheet_color), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(12.dp))
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(folderPresetColors) { (hex, _) ->
                                    val isSelected = hex == selectedColorHex
                                    val color = parseHexColor(hex)
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .clickable { selectedColorHex = hex }
                                            .border(
                                                width = if (isSelected) 3.dp else 0.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_custom_check),
                                                contentDescription = stringResource(R.string.folder_bottom_sheet_a11y_selected),
                                                tint = Color.White,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            // Icon Picker
                            Text(stringResource(R.string.folder_bottom_sheet_icon), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(12.dp))
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(folderPresetIcons) { iconName ->
                                    val isSelected = iconName == selectedIconName
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clickable { selectedIconName = iconName }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            FolderIcon(
                                                iconName = iconName,
                                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(32.dp))

                            // Actions
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (initialFolder != null && onDelete != null) {
                                    TextButton(onClick = { onDelete(initialFolder) }) {
                                        Text(stringResource(R.string.folder_bottom_sheet_delete), color = MaterialTheme.colorScheme.error)
                                    }
                                } else {
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = {
                                        onDismiss()
                                        focusManager.clearFocus()
                                    }) {
                                        Text(stringResource(R.string.common_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            if (folderNameInput.isNotBlank() && !isDuplicate) {
                                                onSave(previewFolder, originalName)
                                                onDismiss()
                                                focusManager.clearFocus()
                                            }
                                        },
                                        enabled = folderNameInput.isNotBlank() && !isDuplicate && !isOverLimit,
                                        shape = CircleShape
                                    ) {
                                        Text(if (initialFolder == null) stringResource(R.string.folder_create_action) else stringResource(R.string.capture_save))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
