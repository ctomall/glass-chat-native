package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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

/** The send circle on its own, extracted from the composer. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ChatSendButtonTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tapReportsASendAndDisabledStaysQuiet() {
        var taps = 0
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(color = LocalWaColors.current.appSurface) {
                    Row(modifier = Modifier.padding(8.dp)) {
                        ChatSendButton(enabled = true, onClick = { taps++ })
                        ChatSendButton(enabled = false, onClick = { taps += 100 })
                    }
                }
            }
        }

        compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Send")).assertCountEquals(2)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/send-button.png")

        compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Send"))[0].performClick()
        assertEquals(1, taps)
    }
}
