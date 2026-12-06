package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WuppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The two connection modes and their live state. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class BridgeModesCardTest {

    @get:Rule
    val compose = createComposeRule()

    private fun render(jid: String, odooConfigured: Boolean, localCount: Int = 0, odooCount: Int = 0) {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    BridgeModesCard(localJid = jid, odooConfigured = odooConfigured, localCount = localCount, odooCount = odooCount)
                }
            }
        }
    }

    @Test
    fun showsBothModesReady() {
        render(jid = "5511999999999@s.whatsapp.net", odooConfigured = true, localCount = 12, odooCount = 3)

        compose.onNodeWithText("On-phone bridge").assertExists()
        compose.onNodeWithText("5511999999999@s.whatsapp.net · 12 chats").assertExists()
        compose.onNodeWithText("Odoo bridge").assertExists()
        compose.onNodeWithText("Configured · Odoo · 3 chats").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/bridge-modes.png")
    }

    @Test
    fun showsTheEmptyStateForBoth() {
        render(jid = "", odooConfigured = false)

        compose.onNodeWithText("Not paired").assertExists()
        compose.onNodeWithText("Not configured").assertExists()
    }
}
