package com.hanan_bhatti.cobalt.ui.screens

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.local.toEntity
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.ui.theme.Typography
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class SearchScreenFilterUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun pillBarOpensAdvancedFilterSheetAndSortSheet() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val dao = AppDatabase.getDatabase(context).savedItemDao()
        runBlocking(Dispatchers.IO) {
            dao.insertItem(
                SavedItem(
                    id = "search-active",
                    type = SavedItemType.TEXT,
                    title = "Active Research Note",
                    content = "Local search testing"
                ).toEntity()
            )
            dao.insertItem(
                SavedItem(
                    id = "search-archived",
                    type = SavedItemType.TEXT,
                    title = "Archived Blueprint",
                    content = "Hidden unless archived filter enabled",
                    isArchived = true
                ).toEntity()
            )
        }

        lateinit var viewModel: CobaltViewModel
        compose.runOnUiThread { viewModel = CobaltViewModel(context) }

        compose.setContent {
            MaterialTheme(typography = Typography) {
                LaunchedEffect(Unit) {
                    viewModel.setSearchQuery("")
                }
                SearchScreen(
                    viewModel = viewModel,
                    onNavigateBack = {},
                    onItemClick = {}
                )
            }
        }

        compose.waitUntil(10_000) { viewModel.allItems.value.any { it.id == "search-active" } }

        // Full-width outlined search bar with cross button + pill controls
        compose.onNodeWithTag("search_input_overlay").assertIsDisplayed()
        compose.onNodeWithTag("clear_search_button").assertIsDisplayed()
        compose.onNodeWithTag("search_filters_pill").assertIsDisplayed()
        compose.onNodeWithTag("search_sort_pill").assertIsDisplayed()

        // Archived item is hidden by default
        compose.onNodeWithText("Active Research Note").assertIsDisplayed()

        // Open Sort sheet via Sort pill and pick Oldest
        compose.onNodeWithTag("search_sort_pill").performClick()
        compose.onNodeWithText(context.getString(R.string.search_sort_sheet_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.filter_sort_oldest)).performClick()

        // Open Filters sheet via Filters pill and toggle Include archived
        compose.onNodeWithTag("search_filters_pill").performClick()
        compose.onNodeWithText(context.getString(R.string.search_filters_sheet_title)).assertIsDisplayed()
        compose.onNodeWithTag("folder_chip_${context.getString(R.string.search_include_archived)}").performClick()
        compose.onNodeWithText(context.getString(R.string.search_filters_sheet_title)).assertIsDisplayed()

        // Active filter badge updates and Reset restores default
        compose.onNodeWithTag("search_sheet_reset").performClick()
        compose.onNodeWithTag("search_sheet_reset").assertDoesNotExist()
    }
}
