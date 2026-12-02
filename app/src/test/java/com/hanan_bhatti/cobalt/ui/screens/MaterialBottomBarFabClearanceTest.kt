package com.hanan_bhatti.cobalt.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.components.navigation.CobaltBottomBarItem
import com.hanan_bhatti.cobalt.ui.components.navigation.CobaltBottomBar
import com.hanan_bhatti.cobalt.ui.theme.Typography
import com.hanan_bhatti.cobalt.ui.viewmodel.CobaltViewModel
import dev.chrisbanes.haze.HazeState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class MaterialBottomBarFabClearanceTest {
    @get:Rule
    val compose = createComposeRule()

    private fun createViewModel(): CobaltViewModel {
        val context = ApplicationProvider.getApplicationContext<Application>()
        context.getSharedPreferences("cobalt_settings", 0).edit()
            .putBoolean("use_material_nav_bar", true)
            .commit()
        lateinit var viewModel: CobaltViewModel
        compose.runOnUiThread { viewModel = CobaltViewModel(context) }
        return viewModel
    }

    private fun navItems() = listOf(
        CobaltBottomBarItem("home", R.drawable.ic_nav_home_outline, "Home", R.drawable.ic_nav_home_bold),
        CobaltBottomBarItem("media_hub", R.drawable.ic_nav_media_outline, "Hub", R.drawable.ic_nav_media_bold),
        CobaltBottomBarItem("folders", R.drawable.ic_nav_folders_outline, "Folders", R.drawable.ic_nav_folders_bold),
        CobaltBottomBarItem("profile", R.drawable.ic_nav_settings_outline, "Settings", R.drawable.ic_nav_settings_bold)
    )

    @Test
    fun mediaHubFabClearsMaterialBottomBarAndOpensSearchSheet() {
        val viewModel = createViewModel()
        val context = ApplicationProvider.getApplicationContext<Application>()
        val searchFabDesc = context.getString(R.string.media_hub_screen_a11y_search_media)

        compose.setContent {
            MaterialTheme(typography = Typography) {
                val hazeState = HazeState()
                Box(modifier = Modifier.fillMaxSize()) {
                    MediaHubScreen(
                        viewModel = viewModel,
                        onMediaClick = {}
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .testTag("material_bottom_bar")
                    ) {
                        CobaltBottomBar(
                            items = navItems(),
                            currentRoute = "media_hub",
                            hazeState = hazeState,
                            viewModel = viewModel,
                            useMaterialNavBar = true,
                            onNavigate = {}
                        )
                    }
                }
            }
        }

        val fabNode = compose.onNodeWithContentDescription(searchFabDesc)
        fabNode.assertIsDisplayed()
        val fabBounds = fabNode.fetchSemanticsNode().boundsInRoot
        val barBounds = compose.onNodeWithTag("material_bottom_bar").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected MediaHub FAB (${fabBounds.bottom}) to sit above Material bottom bar (${barBounds.top})",
            fabBounds.bottom <= barBounds.top
        )

        fabNode.performClick()
        compose.runOnIdle {
            assertTrue(viewModel.showMediaSearchBottomSheet.value)
        }
    }

    @Test
    fun foldersFabClearsMaterialBottomBarAndOpensCreateSheet() {
        val viewModel = createViewModel()
        val context = ApplicationProvider.getApplicationContext<Application>()
        val newFolderFabDesc = context.getString(R.string.folders_screen_a11y_new_folder)

        compose.setContent {
            MaterialTheme(typography = Typography) {
                val hazeState = HazeState()
                Box(modifier = Modifier.fillMaxSize()) {
                    FoldersScreen(
                        viewModel = viewModel,
                        hazeState = hazeState
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .testTag("material_bottom_bar")
                    ) {
                        CobaltBottomBar(
                            items = navItems(),
                            currentRoute = "folders",
                            hazeState = hazeState,
                            viewModel = viewModel,
                            useMaterialNavBar = true,
                            onNavigate = {}
                        )
                    }
                }
            }
        }

        val fabNode = compose.onNodeWithTag("fab_create_folder")
        fabNode.assertIsDisplayed()
        val fabBounds = fabNode.fetchSemanticsNode().boundsInRoot
        val barBounds = compose.onNodeWithTag("material_bottom_bar").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected Folders FAB (${fabBounds.bottom}) to sit above Material bottom bar (${barBounds.top})",
            fabBounds.bottom <= barBounds.top
        )

        compose.onNodeWithContentDescription(newFolderFabDesc).performClick()
        compose.onNodeWithText(context.getString(R.string.bookmark_transfer_rows_new_folder)).assertIsDisplayed()
    }
}
