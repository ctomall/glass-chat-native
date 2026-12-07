package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WuppTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Odoo bridge settings page and the row that opens it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h1400dp-xxhdpi")
class OdooSettingsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @After
    fun clearOdoo() {
        OdooBridge.clear(OdooBridge.prefs(RuntimeEnvironment.getApplication()))
    }

    private fun render(test: (suspend () -> Result<Long>)? = null) {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    OdooSettingsScreen(onBack = {}, testConnection = test)
                }
            }
        }
    }

    @Test
    fun showsTheConnectionFields() {
        render()

        compose.onNodeWithText("Odoo bridge").assertExists()
        compose.onNodeWithText("Base URL").assertExists()
        compose.onNodeWithText("API key").assertExists()
        compose.onNodeWithText("Login").assertExists()
        compose.onNodeWithText("Password").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-settings-page.png")
    }

    @Test
    fun connectionTestReportsTheRoundTrip() {
        render(test = { Result.success(120L) })

        compose.onNodeWithText("Test connection").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Connected in 120 ms").assertExists()
    }

    @Test
    fun failedConnectionShowsTheReason() {
        render(test = { Result.failure(IllegalStateException("HTTP 401")) })

        compose.onNodeWithText("Test connection").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Connection failed: HTTP 401").assertExists()
    }

    @Test
    fun entryCardOpensThePage() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    OdooBridgeEntryCard()
                }
            }
        }

        compose.onNodeWithText("Odoo bridge").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Password").assertExists()
    }
}
