package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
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
 * The assistant sheet in a Portuguese conversation: it should offer the two
 * translation modes and print the language it detected.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h1600dp-xxhdpi")
class GlassxAiSheetTest {

    @get:Rule
    val compose = createComposeRule()

    private val lines = listOf(
        GlassxAi.Line(false, "Cliente", "Olá! Posso ter mais informações sobre o pedido de 500 unidades?"),
        GlassxAi.Line(true, "Me", "Olá, chefe! Já estou verificando com o time."),
        GlassxAi.Line(false, "Cliente", "Perfeito. Qual é o prazo de entrega para essa quantidade?"),
    )

    private fun renderSheet() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                GlassxAiSheet(
                    chatTitle = "Cliente",
                    lines = lines,
                    draft = "Vou confirmar com a equipe e retorno em breve.",
                    colors = LocalWaColors.current,
                    onDismiss = {},
                    onUseDraft = {},
                )
            }
        }
    }

    @Test
    fun initialActionRunsTheChosenMode() {
        // No endpoint configured, so SUMMARY falls back to the on-device summary.
        val many = (1..8).map { i ->
            GlassxAi.Line(i % 2 == 0, "Cliente", "mensagem $i sobre o pedido de 500 unidades")
        }
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                GlassxAiSheet(
                    chatTitle = "Cliente",
                    lines = many,
                    draft = "",
                    colors = LocalWaColors.current,
                    onDismiss = {},
                    onUseDraft = {},
                    initialAction = ComposerAiAction.SUMMARY,
                )
            }
        }

        compose.waitForIdle()
        compose.onNodeWithText("8 messages, 4 from the other side. Key lines:", substring = true).assertExists()
        // Scroll the sheet so the generated summary itself is in the frame.
        compose.onNodeWithText("Key lines:", substring = true).performScrollTo()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-sheet-summary.png")
    }

    @Test
    fun offersBothTranslationModesAndShowsPartnerLanguage() {
        renderSheet()

        compose.onNodeWithText("Translate for them").assertExists()
        compose.onNodeWithText("Translate their last message").assertExists()
        compose.onNodeWithText("Partner language: Portuguese").assertExists()

        compose.onNodeWithText("Translate for them").performScrollTo()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-sheet-portuguese.png")
    }
}
