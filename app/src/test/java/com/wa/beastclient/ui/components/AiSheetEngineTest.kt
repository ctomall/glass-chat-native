package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.wa.beastclient.core.i18n.AppStrings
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

/** The sheet tells you which engine will answer. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class AiSheetEngineTest {

    @get:Rule
    val compose = createComposeRule()

    private val lines = listOf(
        GlassxAi.Line(false, "Cliente", "Bom dia, chegou o pedido?"),
        GlassxAi.Line(true, "", "Chegou sim, envio hoje."),
    )

    @Before
    fun initStrings() {
        AppStrings.init(RuntimeEnvironment.getApplication())
    }

    @After
    fun clearStrings() {
        AppStrings.resetForTests()
    }

    private fun renderSheet() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    GlassxAiSheet(
                        chatTitle = "Cliente",
                        lines = lines,
                        draft = "",
                        colors = LocalWaColors.current,
                        onDismiss = {},
                        onUseDraft = {},
                    )
                }
            }
        }
    }

    @Test
    fun showsTheOnDeviceBadgeWhenNothingIsConfigured() {
        val prefs = GlassxAi.prefs(RuntimeEnvironment.getApplication())
        GlassxAi.save(prefs, base = "", key = "", model = "")

        renderSheet()

        compose.onNodeWithText("On-device only").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-sheet-local-badge.png")
    }

    @Test
    fun showsTheModelNameWhenConfigured() {
        val prefs = GlassxAi.prefs(RuntimeEnvironment.getApplication())
        GlassxAi.save(prefs, base = "https://api.example.com/v1", key = "k", model = "gpt-test-1")

        renderSheet()

        compose.onNodeWithText("Using gpt-test-1").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-sheet-model-badge.png")
    }
}
