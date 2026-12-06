package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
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

/**
 * The composer grows on focus and reveals the AI chips; typing alone is enough
 * to keep them visible, so the bar does not jump while the user writes.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class AiComposerBarTest {

    @get:Rule
    val compose = createComposeRule()

    private fun render(initial: String = "") {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    var draft by remember { mutableStateOf(initial) }
                    androidx.compose.foundation.layout.Column {
                        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                        AiComposerBar(
                            draft = draft,
                            placeholder = "Message",
                            sending = false,
                            onDraftChange = { draft = it },
                            onSend = {},
                            onAiAction = {},
                        )
                    }
                }
            }
        }
    }

    @Test
    fun collapsedComposerHidesTheChips() {
        render("")

        compose.onNodeWithText("Summarise").assertDoesNotExist()
        compose.onNodeWithText("Message").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/composer-collapsed.png")
    }

    @Test
    fun typingRevealsTheAiChips() {
        render("")

        compose.onNode(hasSetTextAction()).performTextInput("Oi")
        compose.waitForIdle()

        compose.onNodeWithText("Summarise").assertExists()
        compose.onNodeWithText("Suggest").assertExists()
        compose.onNodeWithText("Translate").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/composer-expanded.png")
    }
}
