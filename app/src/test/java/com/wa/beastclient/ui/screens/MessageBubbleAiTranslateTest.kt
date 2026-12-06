package com.wa.beastclient.ui.screens

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.wa.beastclient.data.db.MessageEntity
import com.wa.beastclient.ui.theme.WuppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The bubble-level rule around the translate chip: it must not appear when no
 * AI endpoint is configured, otherwise every incoming bubble shows a button
 * that can only fail. The configured look lives in MessageAiTranslationTest.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class MessageBubbleAiTranslateTest {

    @get:Rule
    val compose = createComposeRule()

    private val incoming = MessageEntity(
        id = "msg-in",
        chatJid = "5511999999999@s.whatsapp.net",
        senderJid = "5511999999999@s.whatsapp.net",
        senderName = "Cliente",
        isFromMe = false,
        timestamp = 1_800_000_000_000,
        body = "Hi",
        msgType = "TEXT",
    )

    private fun render(msg: MessageEntity) {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                MessageBubbleRow(
                    msg = msg,
                    isGroup = false,
                    showTail = true,
                    ghostPlayedActive = false,
                    onClickEditBadge = {},
                    onManualSendPlayedReceipt = {},
                    onOpenMedia = {},
                    onLongPress = {},
                )
            }
        }
    }

    @Test
    fun incomingBubbleStaysCleanWhenAiIsNotConfigured() {
        render(incoming)

        compose.onNodeWithText("Hi").assertExists()
        compose.onNodeWithText("Translate").assertDoesNotExist()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/bubble-with-translate.png")
    }

    @Test
    fun outgoingBubbleDoesNotShowTranslate() {
        render(incoming.copy(id = "msg-out", isFromMe = true))

        compose.onNodeWithText("Translate").assertDoesNotExist()
    }
}
