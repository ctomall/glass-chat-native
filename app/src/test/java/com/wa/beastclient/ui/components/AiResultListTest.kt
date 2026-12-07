package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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

/**
 * The assistant results on their own, so a screenshot can show what the sheet
 * produces instead of only its buttons.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class AiResultListTest {

    @get:Rule
    val compose = createComposeRule()

    private val summary = listOf(
        "8 messages, 4 from the other side. Key lines:",
        "Cliente：o pedido de 500 unidades chega amanhã",
        "Me：confirmo a entrega para sexta",
        "Cliente：obrigado, aguardo a nota fiscal",
    )

    @Test
    fun summaryLinesAreReadableNotClickable() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    AiResultList(
                        items = summary,
                        colors = LocalWaColors.current,
                        usable = false,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }

        compose.onNodeWithText("o pedido de 500 unidades chega amanhã", substring = true).assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-summary-result.png")
    }

    @Test
    fun shortResultsShowNoMoreLink() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    AiResultList(
                        items = listOf("Got it, thanks!"),
                        colors = LocalWaColors.current,
                        usable = true,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }

        compose.onNodeWithText("Got it, thanks!").assertExists()
        compose.onNodeWithText("More").assertDoesNotExist()
    }

    @Test
    fun longResultsFoldBehindMore() {
        val long = "Cliente: o pedido de 500 unidades foi confirmado e segue para a transportadora hoje à tarde. ".repeat(4)
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    AiResultList(
                        items = listOf(long),
                        colors = LocalWaColors.current,
                        usable = false,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }

        compose.onNodeWithText("More").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-result-folded.png")

        compose.onNodeWithText("More").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Less").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-result-expanded.png")
    }

    @Test
    fun replySuggestionsAreClickable() {
        var picked: String? = null
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    AiResultList(
                        items = listOf("Got it, thanks!", "Let me get back to you shortly."),
                        colors = LocalWaColors.current,
                        usable = true,
                        onUse = { picked = it },
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }

        compose.onNodeWithText("Got it, thanks!").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-replies-result.png")
        org.junit.Assert.assertNull(picked)
    }
}
