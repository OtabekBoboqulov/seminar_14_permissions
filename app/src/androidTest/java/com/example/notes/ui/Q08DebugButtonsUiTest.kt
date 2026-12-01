package com.example.notes.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.notes.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** UI test: launches MainActivity (run on the emulator, see NOTES.md). */
@RunWith(AndroidJUnit4::class)
class Q08DebugButtonsUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    /** Presses the debug buttons in the real app. */
    @Test
    fun debugButtons() {
        compose.onNodeWithText("Debug").performScrollTo().performClick()
        compose.onNodeWithText("Blocking query on main").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("IllegalStateException", substring = true).assertExists()

        compose.onNodeWithText("Suspend query in viewModelScope").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("resumed on 'main'", substring = true))
                .fetchSemanticsNodes().isNotEmpty()
        }
    }
}
