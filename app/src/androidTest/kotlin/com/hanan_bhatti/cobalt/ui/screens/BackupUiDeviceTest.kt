package com.hanan_bhatti.cobalt.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hanan_bhatti.cobalt.backup.*
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.ui.theme.CobaltShapes
import com.hanan_bhatti.cobalt.ui.theme.Typography
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import com.hanan_bhatti.cobalt.ui.screens.settings.BackupChoicePanel
import com.hanan_bhatti.cobalt.ui.screens.settings.BackupPageActions
import com.hanan_bhatti.cobalt.ui.screens.settings.BackupSettingsContent
import com.hanan_bhatti.cobalt.ui.screens.settings.BackupSheet

@RunWith(AndroidJUnit4::class)
class BackupUiDeviceTest {
    @get:Rule val compose = createComposeRule()
    private fun inventory(live: Int = 295, trash: Int = 27) = BackupInventory(
        List(live) { SavedItem(id = "live-$it", type = SavedItemType.TEXT, title = "Fixture $it", content = "", folders = if (it % 2 == 0) listOf("Public") else emptyList()) } +
            List(trash) { SavedItem(id = "trash-$it", type = SavedItemType.TEXT, title = "Trash $it", content = "", isDeleted = true) }, true)
    private fun scrollTo(text: String) {
        val list = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        list.performScrollToNode(hasText(text))
        val target = compose.onNodeWithText(text)
        // LazyColumn first locates the card. A card can be taller than the viewport at 200% text;
        // scroll its actual child into view rather than returning to the card's starting index.
        repeat(4) { attempt ->
            if (attempt == 0 || !target.isDisplayed()) {
                val node = target.fetchSemanticsNode()
                val delta = node.positionInRoot.y + node.size.height / 2f - list.fetchSemanticsNode().boundsInRoot.center.y
                list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, delta) }
            }
        }
        target.assertIsDisplayed()
    }
    private fun tap(text: String) {
        val node=compose.onNodeWithText(text)
        if(!node.isDisplayed())node.performScrollTo()
        node.assertIsDisplayed().performClick()
    }
    private fun selected(count: Int) = compose.onAllNodesWithText("$count items selected").onLast().assertIsDisplayed()
    private fun capture(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        // Native screenshots must wait for the dialog animation and SurfaceFlinger publication.
        android.os.SystemClock.sleep(600)
        val expectedPackage = instrumentation.targetContext.packageName
        check(instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString() == expectedPackage) {
            "The validation app must be in front before capturing its screen."
        }
        val file = File(instrumentation.targetContext.getExternalFilesDir(null), "backup-validation/$name.png")
        file.parentFile!!.mkdirs()
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        try {
            check(instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString() == expectedPackage) {
                "The foreground app changed during capture."
            }
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally { bitmap.recycle() }
    }

    @Test fun overviewHierarchyAndScheduleAreClearAndCountsChangeOnlyWithChoices() {
        val inventory = inventory()
        var selection by mutableStateOf(BackupSelection(history = false))
        var hours by mutableIntStateOf(24)
        var showing by mutableStateOf(false)
        var dark by mutableStateOf(false)
        compose.setContent {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = Typography, shapes = CobaltShapes) {
                Surface {
                    val destination = BackupDestination("device", "content://fixture", selection = selection,
                        label = "My backups", lastBackup = 1_800_000_000_000, savedItems = 295, selectedItems = 295)
                    Box(Modifier.width(360.dp)) {
                        BackupSettingsContent(BackupConfig(repositoryId = "fixture", destinations = listOf(destination), intervalHours = hours),
                            BackupProgress(), inventory, 7, {}, BackupPageActions(selection = { showing = true }, interval = { hours = it }),
                            notificationHint = "Live Updates are off. Progress will appear as a regular notification.",
                            notificationAction = "Allow Live Updates")
                    }
                    if (showing) BackupSheet("What to back up", "Choose the content for this location.", { showing = false }, scroll = false) {
                        BackupChoicePanel(selection, listOf("Public"), inventory, change = { selection = it },
                            footer = { Button({ showing = false }) { Text("Save choices") } })
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Library: 295").assertIsDisplayed()
        compose.onNodeWithContentDescription("Selected: 295").assertIsDisplayed()
        compose.onNodeWithContentDescription("Waiting: 7").assertIsDisplayed()
        val overview = compose.onNodeWithText("Backup overview").fetchSemanticsNode().boundsInRoot
        val location = compose.onNodeWithText("Save location").fetchSemanticsNode().boundsInRoot
        assertTrue(location.top > overview.top)
        capture("overview-light")
        compose.runOnIdle { dark = true }; capture("overview-dark")
        scrollTo("Weekly")
        compose.onNodeWithText("Weekly").performClick().assertIsSelected()
        compose.runOnIdle { assertEquals(168, hours) }
        capture("schedule-dark")
        scrollTo("What to back up"); compose.onNodeWithText("What to back up").performClick()
        selected(295)
        compose.onNodeWithText("Save choices").assertIsDisplayed()
        compose.onNodeWithContentDescription("Notes").performScrollTo().assertIsDisplayed().performClick()
        selected(0)
        compose.onNodeWithContentDescription("Notes").performScrollTo().assertIsDisplayed().performClick()
        tap("Extras")
        compose.onNodeWithContentDescription("Trash").performScrollTo().performClick()
        selected(322)
        compose.onNodeWithText("295 items in your library · 27 in Trash").assertIsDisplayed()
        capture("selection-counts-dark")
        compose.onNodeWithText("Save choices").performClick()
        scrollTo("Backup overview")
        compose.onNodeWithContentDescription("Library: 295").assertIsDisplayed()
        compose.onNodeWithContentDescription("Selected: 322").assertIsDisplayed()
        compose.onNodeWithText("Includes 27 items from Trash.").assertIsDisplayed()
        scrollTo("Restore from a folder")
        compose.onNodeWithText("Restore from a folder").assertIsDisplayed()
        capture("restore-entry-dark")
    }

    @Test fun largeTextSelectionSheetKeepsTabsCountsAndSaveVisibleWithLongFolderNames() {
        val inventory = inventory()
        var selection by mutableStateOf(BackupSelection(history = false))
        var saved = false
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                MaterialTheme(colorScheme = darkColorScheme(), typography = Typography, shapes = CobaltShapes) {
                    BackupSheet("What to back up", "Choose content for this location.", {}, scroll = false) {
                        BackupChoicePanel(selection, listOf("Public", "Private / Research folder with a long name اردو"), inventory,
                            change = { selection = it }, footer = { Button({ saved = true }, shape = androidx.compose.foundation.shape.CircleShape) { Text("Save choices") } })
                    }
                }
            }
        }
        compose.onNodeWithText("295 items selected").assertIsDisplayed()
        assertTrue("The sheet must retain the requested 200% text scale.",
            compose.onNodeWithText("295 items selected").fetchSemanticsNode().boundsInRoot.height >=
                30 * InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density)
        compose.onNodeWithText("Save choices").assertIsDisplayed()
        capture("selection-dark-200-percent")
        tap("Folders")
        compose.onNodeWithContentDescription("Private / Research folder with a long name اردو").performScrollTo().performClick()
        compose.runOnIdle { assertTrue("Private / Research folder with a long name اردو" in selection.excludedFolders) }
        tap("Preferences")
        compose.onNodeWithContentDescription("Side dock").performScrollTo().performClick()
        compose.runOnIdle { assertFalse("Side dock" in selection.settings) }
        compose.onNodeWithText("Save choices").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(saved) }
        capture("preferences-dark-200-percent")
    }

    @Test fun restoreReviewHasExact500CountAndAnAlwaysReachableActionAtLargeText() {
        val inventory = inventory(500, 0)
        var selection by mutableStateOf(BackupSelection(history = false, settings = emptySet()))
        var restored = 0
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                MaterialTheme(colorScheme = darkColorScheme(), typography = Typography, shapes = CobaltShapes) {
                    BackupSheet("Review restore", "Existing items stay.", {}, scroll = false) {
                        BackupChoicePanel(selection, listOf("Public"), inventory, change = { selection = it }, restoring = true,
                            header = { Text("Complete backup") },
                            footer = { Button({ restored = inventory.selected(selection) }, shape = androidx.compose.foundation.shape.CircleShape) { Text("Restore 500 items") } })
                    }
                }
            }
        }
        compose.onNodeWithText("500 items selected").assertIsDisplayed()
        compose.onNodeWithText("500 items in this backup · 0 in Trash").assertIsDisplayed()
        compose.onNodeWithText("Restore 500 items").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(500, restored) }
        capture("restore-review-dark-200-percent")
    }

    @Test fun sourceFailuresAndProgressAreVisibleWithoutRawCachePathsOrInflatedCounts() {
        val inventory = inventory()
        val issue = BackupIssue("failed", "Missing recording", "attachment_missing", "attachment")
        val destination = BackupDestination("webdav", "https://example.invalid/fixture", label = "My backups",
            error = "294 items saved; 1 needs attention.", savedItems = 294, selectedItems = 295,
            attentionItems = 1, issues = listOf(issue))
        var busy by mutableStateOf(false)
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme(), typography = Typography, shapes = CobaltShapes) {
                BackupSettingsContent(BackupConfig(repositoryId = "fixture", destinations = listOf(destination)),
                    if (busy) BackupProgress(running = true, operation = "Backing up", processed = 150, total = 295,
                        saved = 149, attention = 1, issues = listOf(issue), cloudTransfer = true,
                        phase = "Copying items", totalBytes = 30L * 1024 * 1024, processedBytes = 15L * 1024 * 1024,
                        phaseStartedAt = android.os.SystemClock.elapsedRealtime() - 6000,
                        transferUpdatedAt = android.os.SystemClock.elapsedRealtime(), uploadBytesPerSecond = 1024L * 1024) else BackupProgress(error = true,
                        message = "Available items were saved. 1 item needs attention.", attention = 1, issues = listOf(issue)),
                    inventory, 1, {}, notificationHint = "Live Updates are off. Progress will appear as a regular notification.",
                    notificationAction = "Allow Live Updates")
            }
        }
        compose.onNodeWithText("Backup needs attention").assertIsDisplayed()
        compose.onNodeWithText("Retry backup").assertIsDisplayed()
        compose.onNodeWithContentDescription("Library: 295").assertIsDisplayed()
        capture("partial-backup-dark")
        compose.runOnIdle { busy = true }
        compose.onNodeWithText("150 of 295 items").assertIsDisplayed()
        compose.onNodeWithText("149 saved · 1 needs attention").assertIsDisplayed()
        compose.onNodeWithText("Pause backup").assertIsDisplayed()
        capture("progress-dark")
    }
}
