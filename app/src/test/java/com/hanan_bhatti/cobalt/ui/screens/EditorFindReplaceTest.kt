package com.hanan_bhatti.cobalt.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.hanan_bhatti.cobalt.ui.components.notes.EditorFloatingSearchReplaceBar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class EditorFindReplaceTest {
    @get:Rule val compose = createComposeRule()
    @Test fun replacementReceivesFocusAndMixedLanguageInput() {
        var requested: Triple<String, String, Boolean>? = null
        compose.setContent { MaterialTheme {
            EditorFloatingSearchReplaceBar(hazeState = null, useBlur = false, onFind = { _, _ -> },
                onReplace = { query, text, all -> requested = Triple(query, text, all) }, onClose = {})
        } }
        compose.onNodeWithTag("editor_find_input").performTextInput("اردو")
        compose.onNodeWithContentDescription("Toggle replace").performClick()
        compose.onNodeWithTag("editor_replace_input").assertIsFocused().performTextInput("Urdu نئی تحریر")
        compose.onNodeWithText("All").performClick()
        compose.runOnIdle { assertEquals(Triple("اردو", "Urdu نئی تحریر", true), requested) }
    }
    @Test fun floatingControlsKeepSeparateMinimumTouchTargets() {
        compose.setContent { MaterialTheme {
            EditorFloatingSearchReplaceBar(hazeState = null, useBlur = false, onFind = { _, _ -> },
                onReplace = { _, _, _ -> }, onClose = {})
        } }
        for (name in listOf("Previous match", "Next match", "Toggle replace", "Close find and replace")) {
            compose.onNodeWithContentDescription(name).assertWidthIsAtLeast(androidx.compose.ui.unit.Dp(32f))
                .assertHeightIsAtLeast(androidx.compose.ui.unit.Dp(32f))
        }
        compose.onNodeWithContentDescription("Toggle replace").performClick()
        compose.onNodeWithText("Replace").assertHeightIsAtLeast(androidx.compose.ui.unit.Dp(32f))
        compose.onNodeWithText("All").assertHeightIsAtLeast(androidx.compose.ui.unit.Dp(32f))
    }
}
