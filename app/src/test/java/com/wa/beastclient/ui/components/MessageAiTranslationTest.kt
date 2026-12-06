package com.wa.beastclient.ui.components

import android.app.Application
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
 * The per-bubble translate affordance: one tap turns the incoming text into a
 * translation, and a failed request leaves a retry next to the bubble.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class MessageAiTranslationTest {

    @get:Rule
    val compose = createComposeRule()

    private fun render(translate: (suspend (String) -> String?)?) {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                MessageAiTranslationLine(messageId = "msg-1", text = "Olá, qual o prazo?", translate = translate)
            }
        }
    }

    @Test
    fun tappingTranslateShowsTheTranslation() {
        render { "Hello, what is the deadline?" }

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/bubble-ai-translate-idle.png")
        compose.onNodeWithText("Translate").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Hello, what is the deadline?").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/bubble-ai-translate.png")
    }

    @Test
    fun longTranslationCanBeExpandedAndCollapsed() {
        val long = "Hello, thank you for the order. The team is checking the quantities and we will confirm the delivery window tomorrow morning, plus the tracking number once it leaves the warehouse."
        render { long }

        compose.onNodeWithText("Translate").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("More").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/bubble-ai-translate-collapsed.png")
        compose.onNodeWithText("More").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Less").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/bubble-ai-translate-expanded.png")
    }

    @Test
    fun failureOffersRetry() {
        render { null }

        compose.onNodeWithText("Translate").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Translation failed").assertExists()
        compose.onNodeWithText("Retry").assertExists()
    }
}
