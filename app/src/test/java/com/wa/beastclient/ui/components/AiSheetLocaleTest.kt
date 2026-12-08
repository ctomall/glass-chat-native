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

/** The assistant sheet in French, proving the AI strings are translated. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "fr-rFR-w411dp-h891dp-xxhdpi")
class AiSheetLocaleTest {

    @get:Rule
    val compose = createComposeRule()

    @org.junit.Before
    fun initStrings() {
        // appString() only reaches resources once a context is registered.
        com.wa.beastclient.core.i18n.AppStrings.init(RuntimeEnvironment.getApplication())
    }

    @org.junit.After
    fun clearStrings() {
        // Otherwise this French context would leak into every later test in the JVM.
        com.wa.beastclient.core.i18n.AppStrings.resetForTests()
    }

    @Test
    fun frenchLabelsShowUp() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    GlassxAiSheet(
                        chatTitle = "Cliente SP",
                        lines = listOf(
                            GlassxAi.Line(false, "Cliente SP", "Bonjour, la commande est arrivée ?"),
                            GlassxAi.Line(true, "", "Oui, expédiée aujourd'hui."),
                        ),
                        draft = "",
                        colors = LocalWaColors.current,
                        onDismiss = {},
                        onUseDraft = {},
                    )
                }
            }
        }

        compose.onNodeWithText("Assistant IA").assertExists()
        compose.onNodeWithText("Résumer").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-sheet-fr.png")
    }
}
