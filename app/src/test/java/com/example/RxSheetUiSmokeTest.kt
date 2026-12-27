package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.di.AppContainer
import com.example.ui.RxSheetApp
import com.example.ui.theme.RxSheetTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Smoke tests verifying [RxSheetApp] renders the Hub, navigates via typed [AppDestination]
 * routes, and opens clinician profile & offline data import overlays.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RxSheetApplication::class)
class RxSheetUiSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun launchApp() {
        val app = ApplicationProvider.getApplicationContext<RxSheetApplication>()
        val container = AppContainer(app)
        composeRule.setContent {
            RxSheetTheme {
                RxSheetApp(container = container)
            }
        }
        composeRule.waitForIdle()
        val disclaimerButtons = composeRule.onAllNodes(
            androidx.compose.ui.test.hasTestTag("clinical_disclaimer_accept_button")
        ).fetchSemanticsNodes()
        if (disclaimerButtons.isNotEmpty()) {
            composeRule.onNodeWithTag("clinical_disclaimer_accept_button").performClick()
            composeRule.waitForIdle()
        }
    }

    @Test
    fun `hub launches and navigates to drug index and profile import modals`() {
        launchApp()

        composeRule.onNodeWithTag("home_3d_launcher_grid_root").assertIsDisplayed()

        // Navigate to Profile via More Tools sheet and verify CSV & BODHI controls
        composeRule.onNodeWithTag("tile_more_tools").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("more_tools_profile").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Dr. Clinician").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("profile_manage_catalog_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("import_github_csv_button").assertIsDisplayed()
    }

    @Test
    fun `hub navigates to clinical guidelines and quick opd workspaces`() {
        launchApp()

        composeRule.onNodeWithTag("tile_protocols").performClick()
        composeRule.onNodeWithTag("symptom_wizard_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("clinical_back_to_hub_button").performClick()

        composeRule.onNodeWithTag("tile_quick_opd").performClick()
        composeRule.onNodeWithTag("quick_rx_pane").assertIsDisplayed()
    }
}
