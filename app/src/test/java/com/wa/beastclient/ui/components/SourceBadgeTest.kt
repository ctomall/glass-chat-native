package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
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

/** Local chats stay unmarked; only the Odoo source gets a label. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class SourceBadgeTest {

    @get:Rule
    val compose = createComposeRule()

    private fun render(provider: String) {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    Row(modifier = Modifier.padding(16.dp)) {
                        SourceBadge(provider = provider)
                    }
                }
            }
        }
    }

    @Test
    fun odooChatsAreMarked() {
        render("odoo")

        compose.onNodeWithText("ODOO").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/source-badge.png")
    }

    @Test
    fun localChatsStayUnmarked() {
        render("local")

        compose.onNodeWithText("ODOO").assertDoesNotExist()
        compose.onNodeWithText("LOCAL").assertDoesNotExist()
    }
}
