package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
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
 * The long-press menu offers copy, reuse and (when an endpoint exists) translate,
 * each as a full-width row so the choice is one thumb tap.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class MessageActionMenuTest {

    @get:Rule
    val compose = createComposeRule()

    private val repo = object : OdooRepository {
        override suspend fun chats() = Result.success(
            listOf(OdooBridge.Chat("5511999999999@s.whatsapp.net", "Cliente SP", 0))
        )

        override suspend fun messages(chatKey: String, since: String) = Result.success(
            listOf(OdooBridge.Message("m1", "5511999999999@s.whatsapp.net", false, "Cliente SP", "Bom dia", 1800))
        )

        override suspend fun send(chatKey: String, text: String) = Result.success("sent")
    }

    @Before
    fun init() {
        AppStrings.init(RuntimeEnvironment.getApplication())
        val prefs = GlassxAi.prefs(RuntimeEnvironment.getApplication())
        GlassxAi.save(prefs, base = "https://api.example.com/v1", key = "k", model = "gpt-test")
    }

    @After
    fun clear() {
        AppStrings.resetForTests()
    }

    @Test
    fun menuShowsThreeRowsWithAnEndpoint() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    OdooThreadScreen(chat = repo.let {
                        OdooBridge.Chat("5511999999999@s.whatsapp.net", "Cliente SP", 0)
                    }, repo = repo, onBack = {})
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Bom dia").performTouchInput { longClick() }
        compose.waitForIdle()

        compose.onNodeWithText("Copy").assertExists()
        compose.onNodeWithText("Use in reply").assertExists()
        compose.onNodeWithText("Translate this message").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/message-actions-ai.png")
    }
}
