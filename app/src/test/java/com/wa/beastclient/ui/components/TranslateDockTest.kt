package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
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
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The translate drawer on its own: preview tile, target label and two pills. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class TranslateDockTest {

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
    fun showsPreviewAndReportsReplace() {
        var replaced = 0
        var undone = 0
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    TranslateDock(
                        targetLabel = "Português",
                        preview = "Olá, o pedido chegou?",
                        busy = false,
                        failed = false,
                        onUndo = { undone++ },
                        onReplace = { replaced++ },
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
        }

        compose.onNodeWithText("Translate · Português", substring = true).assertExists()
        compose.onNodeWithText("Olá, o pedido chegou?").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/translate-dock.png")

        compose.onNodeWithText("Replace").performClick()
        compose.onNodeWithText("Undo").performClick()
        assertEquals(1, replaced)
        assertEquals(1, undone)
    }

    @Test
    fun busyStateHidesThePreview() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    TranslateDock(
                        targetLabel = "English",
                        preview = "",
                        busy = true,
                        failed = false,
                        onUndo = {},
                        onReplace = {},
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
        }

        compose.onNodeWithText("Translating…").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/translate-dock-busy.png")
    }

    @Test
    fun fillsTheKeyboardHeightSlot() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                        TranslateDock(
                            targetLabel = "English",
                            preview = "Hello, has the order arrived? The mold takes about 30 days, so the earlier we confirm it the better.",
                            busy = false,
                            failed = false,
                            onUndo = {},
                            onReplace = {},
                            modifier = Modifier
                                .align(androidx.compose.ui.Alignment.BottomCenter)
                                .height(420.dp),
                            fillHeight = true,
                        )
                    }
                }
            }
        }

        compose.onNodeWithText("Undo").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/translate-dock-full.png")
    }
}
