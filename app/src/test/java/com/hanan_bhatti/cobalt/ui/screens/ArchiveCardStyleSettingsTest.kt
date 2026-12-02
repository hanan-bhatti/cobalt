package com.hanan_bhatti.cobalt.ui.screens

import android.app.Application
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.hanan_bhatti.cobalt.ui.components.archive.ArchiveItemCard
import com.hanan_bhatti.cobalt.ui.components.archive.ArchiveItemRow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ArchiveCardStyleSettingsTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun settingsRepositoryStoresAndUpdatesArchiveCardStyle() {
        val repo = SettingsRepository(context)
        // Default is Editorial
        assertEquals(SettingsRepository.CARD_STYLE_EDITORIAL, repo.archiveCardStyle.value)

        // Switch to Classic
        repo.setArchiveCardStyle(SettingsRepository.CARD_STYLE_CLASSIC)
        assertEquals(SettingsRepository.CARD_STYLE_CLASSIC, repo.archiveCardStyle.value)

        // Switch back to Editorial
        repo.setArchiveCardStyle(SettingsRepository.CARD_STYLE_EDITORIAL)
        assertEquals(SettingsRepository.CARD_STYLE_EDITORIAL, repo.archiveCardStyle.value)
    }

    @Test
    fun archiveItemCardRendersInEditorialStyle() {
        val item = SavedItem(
            id = "test_note_1",
            type = SavedItemType.TEXT,
            title = "Editorial Note Card",
            content = "Testing content-first card layout.",
            folders = listOf("Ideas")
        )

        composeTestRule.setContent {
            MaterialTheme {
                ArchiveItemCard(
                    item = item,
                    onClick = {},
                    onDelete = {},
                    onManageFolders = {},
                    onArchive = {},
                    cardStyle = SettingsRepository.CARD_STYLE_EDITORIAL
                )
            }
        }

        composeTestRule.onNodeWithTag("item_card_${item.id}").assertIsDisplayed()
        composeTestRule.onNodeWithText("Editorial Note Card").assertIsDisplayed()
    }

    @Test
    fun archiveItemCardRendersInClassicStyle() {
        val item = SavedItem(
            id = "test_note_2",
            type = SavedItemType.TEXT,
            title = "Classic Note Card",
            content = "Testing classic card layout.",
            folders = listOf("Ideas")
        )

        composeTestRule.setContent {
            MaterialTheme {
                ArchiveItemCard(
                    item = item,
                    onClick = {},
                    onDelete = {},
                    onManageFolders = {},
                    onArchive = {},
                    cardStyle = SettingsRepository.CARD_STYLE_CLASSIC
                )
            }
        }

        composeTestRule.onNodeWithTag("item_card_${item.id}").assertIsDisplayed()
        composeTestRule.onNodeWithText("Classic Note Card").assertIsDisplayed()
    }

    @Test
    fun archiveItemRowRendersInEditorialStyle() {
        val item = SavedItem(
            id = "test_link_1",
            type = SavedItemType.LINK,
            title = "Editorial Link Row",
            content = "https://example.com/test",
            linkDescription = "A link description"
        )

        composeTestRule.setContent {
            MaterialTheme {
                ArchiveItemRow(
                    item = item,
                    onClick = {},
                    onDelete = {},
                    onManageFolders = {},
                    onArchive = {},
                    cardStyle = SettingsRepository.CARD_STYLE_EDITORIAL
                )
            }
        }

        composeTestRule.onNodeWithTag("item_row_${item.id}").assertIsDisplayed()
        composeTestRule.onNodeWithText("Editorial Link Row").assertIsDisplayed()
    }

    @Test
    fun archiveItemRowRendersInClassicStyle() {
        val item = SavedItem(
            id = "test_link_2",
            type = SavedItemType.LINK,
            title = "Classic Link Row",
            content = "https://example.com/test",
            linkDescription = "A link description"
        )

        composeTestRule.setContent {
            MaterialTheme {
                ArchiveItemRow(
                    item = item,
                    onClick = {},
                    onDelete = {},
                    onManageFolders = {},
                    onArchive = {},
                    cardStyle = SettingsRepository.CARD_STYLE_CLASSIC
                )
            }
        }

        composeTestRule.onNodeWithTag("item_row_${item.id}").assertIsDisplayed()
        composeTestRule.onNodeWithText("Classic Link Row").assertIsDisplayed()
    }
}
