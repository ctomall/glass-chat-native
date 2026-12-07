package com.wa.beastclient.ui.components

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.wa.beastclient.ui.theme.WuppTheme
import org.robolectric.annotation.GraphicsMode
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Day labels follow the phone language instead of being English constants. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "zh-rCN")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OdooDayLocalizationTest {

    @org.junit.Before
    fun initStrings() {
        com.wa.beastclient.core.i18n.AppStrings.init(RuntimeEnvironment.getApplication())
    }

    @get:org.junit.Rule
    val compose = createComposeRule()

    private class Repo : OdooRepository {
        override suspend fun chats() = Result.success(emptyList<OdooBridge.Chat>())
        override suspend fun messages(chatKey: String, since: String): Result<List<OdooBridge.Message>> {
            val now = System.currentTimeMillis()
            return Result.success(
                listOf(
                    OdooBridge.Message("a", chatKey, false, "Cliente", "oi", now - 86_400_000L),
                    OdooBridge.Message("b", chatKey, true, "Me", "olá", now),
                )
            )
        }
        override suspend fun send(chatKey: String, text: String) = Result.success("")
    }

    @Test
    fun threadShowsChineseDayLabels() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                androidx.compose.material3.Surface(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    color = com.wa.beastclient.ui.theme.LocalWaColors.current.appSurface,
                ) {
                    OdooThreadScreen(
                        chat = OdooBridge.Chat("c1", "Cliente", 0),
                        repo = Repo(),
                        onBack = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("今天").assertExists()
        compose.onNodeWithText("昨天").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-thread-zh.png")
    }

    @Test
    fun todayAndYesterdayAreTranslated() {
        val day = 24L * 60L * 60L * 1000L
        val now = 1_800_000_000_000L
        assertEquals("今天", formatOdooDay(now, now))
        assertEquals("昨天", formatOdooDay(now - day, now))
    }
}