package com.hanan_bhatti.cobalt.ui.screens

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.core.app.ApplicationProvider
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.theme.Typography
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import dev.chrisbanes.haze.HazeState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class FoldersPullSearchTest {
    @get:Rule
    val compose = createComposeRule()

    private fun createViewModel(): CobaltViewModel {
        val context = ApplicationProvider.getApplicationContext<Application>()
        lateinit var viewModel: CobaltViewModel
        compose.runOnUiThread {
            viewModel = CobaltViewModel(context)
            viewModel.createFolder("Projects")
            viewModel.createFolder("Travel")
        }
        return viewModel
    }

    @Test
    fun pullDownRevealsFolderSearchFiltersAndCloses() {
        val viewModel = createViewModel()
        val context = ApplicationProvider.getApplicationContext<Application>()

        compose.setContent {
            MaterialTheme(typography = Typography) {
                FoldersScreen(
                    viewModel = viewModel,
                    hazeState = HazeState()
                )
            }
        }

        compose.onNodeWithTag("folders_pull_search_bar").assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.folders_screen_system_categories)).assertIsDisplayed()

        compose.onNodeWithTag("folders_grid").performTouchInput {
            swipeDown(startY = 100f, endY = 650f, durationMillis = 300)
        }
        compose.waitForIdle()

        compose.onNodeWithTag("folders_pull_search_bar").assertIsDisplayed()
        val inputNode = compose.onNodeWithTag("folders_pull_search_input")
        inputNode.assertIsDisplayed()

        inputNode.performTextInput("Proj")
        compose.waitForIdle()

        compose.onNodeWithText(context.getString(R.string.folders_screen_system_categories)).assertDoesNotExist()
        compose.onNodeWithText("Projects").assertIsDisplayed()
        compose.onNodeWithText("Travel").assertDoesNotExist()

        compose.onNodeWithContentDescription(context.getString(R.string.home_pull_search_close)).performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("folders_pull_search_bar").assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.folders_screen_system_categories)).assertIsDisplayed()
    }
}
