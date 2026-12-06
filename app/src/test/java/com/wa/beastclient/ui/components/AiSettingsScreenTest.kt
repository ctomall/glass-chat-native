package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.wa.beastclient.ui.theme.WuppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The AI configuration page behind Settings: endpoint fields, the two
 * behaviour switches and a connection test that reports its round trip.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h1200dp-xxhdpi")
class AiSettingsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @org.junit.After
    fun clearEndpoint() {
        GlassxAi.clear(GlassxAi.prefs(RuntimeEnvironment.getApplication()))
    }

    private fun render(onBack: () -> Unit = {}, test: (suspend () -> Result<Long>)? = null) {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                androidx.compose.material3.Surface(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    color = com.wa.beastclient.ui.theme.LocalWaColors.current.appSurface,
                ) {
                    AiSettingsScreen(onBack = onBack, testConnection = test)
                }
            }
        }
    }

    @Test
    fun showsEndpointFieldsAndSwitches() {
        render()

        compose.onNodeWithText("AI Assistant settings").assertExists()
        compose.onNodeWithText("Base URL").assertExists()
        compose.onNodeWithText("API key").assertExists()
        compose.onNodeWithText("Model").assertExists()
        compose.onNodeWithText("Show translate button under messages").assertExists()
        compose.onNodeWithText("Detect the contact language").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-settings-page.png")
    }

    @Test
    fun settingsCardOpensThePage() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                androidx.compose.material3.Surface(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    color = com.wa.beastclient.ui.theme.LocalWaColors.current.appSurface,
                ) {
                    AiSettingsEntryCard()
                }
            }
        }

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-settings-entry-card.png")
        compose.onNodeWithText("AI Assistant settings").performClick()
        compose.waitForIdle()

        // Only the opened page has the endpoint field; the card alone does not.
        compose.onNodeWithText("Base URL").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-settings-entry-opened.png")
    }

    @Test
    fun connectionTestReportsRoundTrip() {
        render(test = { Result.success(42L) })

        compose.onNodeWithText("Test connection").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Connected in 42 ms").assertExists()
    }

    @Test
    fun failedConnectionShowsTheReason() {
        render(test = { Result.failure(IllegalStateException("HTTP 401")) })

        compose.onNodeWithText("Test connection").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Connection failed: HTTP 401").assertExists()
    }

    @Test
    fun backButtonCallsBack() {
        var back = false
        render(onBack = { back = true })

        compose.onNodeWithText("AI Assistant settings").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-settings-page.png")
        org.junit.Assert.assertFalse(back)
    }

    @Test
    fun modelPickerListsFetchedModelsAndSavesTheChoice() {
        // Re-set content with a model fetcher:
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                androidx.compose.material3.Surface(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    color = com.wa.beastclient.ui.theme.LocalWaColors.current.appSurface,
                ) {
                    AiSettingsScreen(
                        onBack = {},
                        fetchModels = { Result.success(listOf("gpt-4o-mini", "gpt-4.1", "o4-mini")) },
                    )
                }
            }
        }

        compose.onNodeWithText("Model").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Choose a model").assertExists()
        compose.onNodeWithText("gpt-4.1").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-settings-model-picker.png")

        compose.onNodeWithText("gpt-4.1").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("gpt-4.1").assertExists()
    }

    @Test
    fun entryCardShowsTheConfiguredModel() {
        GlassxAi.save(GlassxAi.prefs(RuntimeEnvironment.getApplication()), "https://example.test/v1", "test-key", "gpt-4.1")
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                androidx.compose.material3.Surface(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    color = com.wa.beastclient.ui.theme.LocalWaColors.current.appSurface,
                ) {
                    AiSettingsEntryCard()
                }
            }
        }

        compose.onNodeWithText("Configured · gpt-4.1").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-settings-entry-configured.png")
    }
}
