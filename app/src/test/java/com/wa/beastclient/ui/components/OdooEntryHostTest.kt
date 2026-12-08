package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WuppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The settings row names the module it is connected to. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class OdooEntryHostTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun hostIsTakenFromTheUrl() {
        assertEquals("erp.example.com", odooBaseHost("https://erp.example.com"))
        assertEquals("erp.example.com", odooBaseHost("https://erp.example.com/"))
        assertEquals("10.0.0.5:8069", odooBaseHost("http://10.0.0.5:8069"))
        assertEquals("erp.example.com/odoo", odooBaseHost("https://erp.example.com/odoo"))
        assertEquals("erp.example.com/odoo", odooBaseHost("https://erp.example.com/odoo/"))
        assertEquals("", odooBaseHost("   "))
    }

    @Test
    fun cardShowsTheConfiguredHost() {
        val ctx = RuntimeEnvironment.getApplication()
        OdooBridge.save(
            OdooBridge.prefs(ctx),
            OdooBridge.Config(base = "https://erp.example.com", apiKey = "k", login = "", password = ""),
        )

        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    OdooBridgeEntryCard(modifier = Modifier.padding(16.dp))
                }
            }
        }

        compose.onNodeWithText("Connected to erp.example.com").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-entry-host.png")
    }
}
