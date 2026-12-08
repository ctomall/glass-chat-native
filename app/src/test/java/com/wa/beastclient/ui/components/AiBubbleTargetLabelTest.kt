package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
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

/**
 * A Chinese app translating a Portuguese message: the bubble says where the
 * translation landed instead of leaving the direction implicit.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class AiBubbleTargetLabelTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun initStrings() {
        AppStrings.init(RuntimeEnvironment.getApplication())
    }

    @After
    fun clearStrings() {
        AppStrings.resetForTests()
    }

    @Test
    fun translatedBubbleNamesTheTargetLanguage() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(color = LocalWaColors.current.appSurface) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        MessageAiTranslationLine(
                            messageId = "m1",
                            text = "Bom dia, chegou o pedido?",
                            translate = { "早上好，订单到了吗？" },
                        )
                    }
                }
            }
        }

        compose.onNodeWithText("Translate").performClick()
        compose.waitForIdle()

        // App language is English in this frame, so the Portuguese bubble lands in English.
        compose.onNodeWithText("Translated to English", substring = true).assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/ai-translate-target.png")
    }
}
