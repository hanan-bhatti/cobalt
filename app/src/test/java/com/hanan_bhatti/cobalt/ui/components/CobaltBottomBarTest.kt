package com.hanan_bhatti.cobalt.ui.components

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.hanan_bhatti.cobalt.R
import dev.chrisbanes.haze.HazeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.hanan_bhatti.cobalt.ui.components.common.CobaltBlurSettings
import com.hanan_bhatti.cobalt.ui.components.navigation.CobaltBottomBarItem
import com.hanan_bhatti.cobalt.ui.components.navigation.CobaltFloatingNavigationBar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class CobaltBottomBarTest {
    @get:Rule
    val compose = createComposeRule()

    private val items = listOf(
        CobaltBottomBarItem("home", R.drawable.ic_nav_home_outline, "Home", R.drawable.ic_nav_home_bold),
        CobaltBottomBarItem("media_hub", R.drawable.ic_nav_media_outline, "Hub", R.drawable.ic_nav_media_bold),
        CobaltBottomBarItem("folders", R.drawable.ic_nav_folders_outline, "Folders", R.drawable.ic_nav_folders_bold),
        CobaltBottomBarItem("profile", R.drawable.ic_nav_settings_outline, "Settings", R.drawable.ic_nav_settings_bold),
    )

    @Test
    fun floatingPillAbsorbsClicksBetweenIconsAndStillNavigatesOnIconTap() {
        var underlyingClicks by mutableIntStateOf(0)
        var selectedRoute by mutableStateOf("home")
        val hazeState = HazeState()

        compose.setContent {
            MaterialTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Full-width clickable item sitting directly beneath the bottom bar
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(140.dp)
                            .testTag("underlying_target")
                            .clickable { underlyingClicks++ }
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                    ) {
                        CobaltFloatingNavigationBar(
                            items = items,
                            currentRoute = selectedRoute,
                            hazeState = hazeState,
                            useBlur = false,
                            blurSurfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            blurSettings = CobaltBlurSettings(enabled = false),
                            onNavigate = { selectedRoute = it }
                        )
                    }
                }
            }
        }

        val hubBounds = compose.onNodeWithContentDescription("Hub").fetchSemanticsNode().boundsInRoot
        val foldersBounds = compose.onNodeWithContentDescription("Folders").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected space between Hub and Folders icons to test gap click",
            foldersBounds.left > hubBounds.right + 4f
        )

        val gapCenter = Offset(
            x = (hubBounds.right + foldersBounds.left) / 2f,
            y = hubBounds.center.y
        )
        compose.onRoot().performTouchInput { click(gapCenter) }
        compose.runOnIdle {
            assertEquals(0, underlyingClicks)
            assertEquals("home", selectedRoute)
        }

        compose.onNodeWithContentDescription("Folders").performClick()
        compose.runOnIdle {
            assertEquals("folders", selectedRoute)
            assertEquals(0, underlyingClicks)
        }
    }
}
