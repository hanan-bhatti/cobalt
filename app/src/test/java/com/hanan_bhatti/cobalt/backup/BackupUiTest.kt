package com.hanan_bhatti.cobalt.backup

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.hanan_bhatti.cobalt.ui.screens.settings.BackupSelectionControls
import com.hanan_bhatti.cobalt.ui.screens.settings.BackupSettingsContent
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[34],application=Application::class,qualifiers="w360dp-h800dp-xxhdpi")
class BackupUiTest {
    @get:Rule val rule=createComposeRule()
    @Test fun archivedItemsExplainTheDifferenceFromTheFilteredHomeCount() {
        val inventory = BackupInventory(List(322) { index ->
            SavedItem(id = "count-$index", type = SavedItemType.TEXT, title = "", content = "", isArchived = index >= 295)
        }, ready = true)
        val choice = BackupSelection(archived = false)
        rule.setContent {
            MaterialTheme {
                BackupSettingsContent(BackupConfig(repositoryId = "fixture", destinations = listOf(
                    BackupDestination("device", "content://fixture", selection = choice))), BackupProgress(), inventory, 0, {})
            }
        }
        rule.onNodeWithContentDescription("Library: 322").assertIsDisplayed()
        rule.onNodeWithContentDescription("Selected: 295").assertIsDisplayed()
        rule.onNodeWithText("Library includes 27 archived items.").assertIsDisplayed()
    }

    @Test fun largeTextDarkSelectionControlsRemainReachableAndKeepExclusions() {
        var selection by mutableStateOf(BackupSelection())
        rule.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,2f)) {
                MaterialTheme(colorScheme=darkColorScheme()) {Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {BackupSelectionControls(selection,listOf("Public","Private / Research folder with a long name")){selection=it}}}
            }
        }
        rule.onRoot().captureRoboImage(filePath="build/backup-ui/selection-dark-large-text.png")
        rule.onNodeWithContentDescription("Notes").performScrollTo().assertIsDisplayed().performClick();assertFalse("TEXT" in selection.types)
        rule.onNodeWithContentDescription("Private / Research folder with a long name").performScrollTo().assertIsDisplayed().performClick();assertTrue("Private / Research folder with a long name" in selection.excludedFolders)
        rule.onNodeWithContentDescription("Recoverable drafts").performScrollTo().assertIsDisplayed().performClick();assertTrue(selection.drafts)
        rule.onNodeWithContentDescription("Side dock").performScrollTo().assertIsDisplayed().performClick();assertFalse("Side dock" in selection.settings)
    }
}
