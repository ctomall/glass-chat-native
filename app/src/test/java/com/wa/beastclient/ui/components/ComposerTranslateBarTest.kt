package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.wa.beastclient.core.i18n.AppStrings
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WuppTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The bar under the composer: translation, a Translate retry and Replace. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ComposerTranslateBarTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun init() {
        AppStrings.init(RuntimeEnvironment.getApplication())
    }

    @After
    fun clear() {
        AppStrings.resetForTests()
    }

    @Test
    fun showsTranslationWithBothButtons() {
        var translates = 0
        var replaces = 0
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    Column {
                        ComposerTranslateBar(
                            preview = "Olá, o pedido chegou?",
                            targetLabel = "Português",
                            busy = false,
                            failed = false,
                            canReplace = true,
                            onTranslate = { translates++ },
                            onReplace = { replaces++ },
                        )
                    }
                }
            }
        }

        compose.onNodeWithText("Translate · Português", substring = true).assertExists()
        compose.onNodeWithText("Olá, o pedido chegou?").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/composer-translate-bar.png")

        compose.onNodeWithText("Translate").performClick()
        compose.onNodeWithText("Replace").performClick()
        assertEquals(1, translates)
        assertEquals(1, replaces)
    }

    @Test
    fun emptyPreviewInvitesTheFirstTap() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    Column {
                        ComposerTranslateBar(
                            preview = "",
                            targetLabel = "English",
                            busy = false,
                            failed = false,
                            canReplace = false,
                            onTranslate = {},
                            onReplace = {},
                        )
                    }
                }
            }
        }

        compose.onNodeWithText("Tap Translate", substring = true).assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/composer-translate-bar-empty.png")
    }
}
