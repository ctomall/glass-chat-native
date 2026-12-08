package com.wa.beastclient.ui.components



import android.app.Application

import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.ui.test.junit4.createComposeRule

import androidx.compose.ui.test.hasSetTextAction

import androidx.compose.ui.test.onNodeWithContentDescription

import androidx.compose.ui.test.onNodeWithText

import androidx.compose.ui.test.onRoot

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode



import androidx.compose.ui.test.performTextInput

import com.github.takahirom.roborazzi.captureRoboImage

import com.wa.beastclient.ui.theme.WuppTheme

import org.junit.Assert.assertEquals
import org.junit.Rule

import org.junit.Test

import org.junit.runner.RunWith

import org.robolectric.RobolectricTestRunner

import org.robolectric.RuntimeEnvironment

import org.robolectric.annotation.Config

import org.robolectric.annotation.GraphicsMode



/** The read-only Odoo browser: chat list, thread, empty and error states. */

@RunWith(RobolectricTestRunner::class)

@GraphicsMode(GraphicsMode.Mode.NATIVE)

@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h1000dp-xxhdpi")

class OdooBrowserTest {



    @get:Rule

    val compose = createComposeRule()



    private class FakeRepo(

        private val chats: Result<List<OdooBridge.Chat>>,

        private val messages: Result<List<OdooBridge.Message>>,

        private val sendResult: Result<String> = Result.success("sent-1"),

    ) : OdooRepository {

        override suspend fun chats() = chats

        override suspend fun messages(chatKey: String, since: String) = messages

        override suspend fun send(chatKey: String, text: String) = sendResult

    }



    private val sampleChats = listOf(

        OdooBridge.Chat("5511999999999@s.whatsapp.net", "Cliente SP", 2, lastText = "Bom dia, chegou o pedido?", lastTimestamp = 1_800_000_000_000),

        OdooBridge.Chat("5521888888888@s.whatsapp.net", "Loja Rio", 0, lastText = "Obrigado!", lastTimestamp = 1_800_000_100_000),

    )



    private val sampleMessages = listOf(

        OdooBridge.Message("m1", "5511999999999@s.whatsapp.net", false, "Cliente SP", "Bom dia, chegou o pedido?", 1800),

        OdooBridge.Message("m2", "5511999999999@s.whatsapp.net", true, "Me", "Chegou sim, envio hoje.", 1900),

    )



    private fun render(repo: OdooRepository) {

        compose.setContent {

            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {

                androidx.compose.material3.Surface(

                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),

                    color = com.wa.beastclient.ui.theme.LocalWaColors.current.appSurface,

                ) {

                    OdooChatsScreen(repo = repo, onBack = {})

                }

            }

        }

    }



    @Test

    fun listsChatsAndOpensOne() {

        render(FakeRepo(Result.success(sampleChats), Result.success(sampleMessages)))



        compose.waitForIdle()

        compose.onNodeWithText("Cliente SP").assertExists()

        compose.onNodeWithText("Loja Rio").assertExists()

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-chats-list.png")



        compose.onNodeWithText("Cliente SP").performClick()

        compose.waitForIdle()



        compose.onNodeWithText("Bom dia, chegou o pedido?").assertExists()

        compose.onNodeWithText("Chegou sim, envio hoje.").assertExists()

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-thread.png")

    }



    @Test

    fun sendsAMessageFromTheThread() {

        render(FakeRepo(Result.success(sampleChats), Result.success(sampleMessages)))



        compose.waitForIdle()

        compose.onNodeWithText("Cliente SP").performClick()

        compose.waitForIdle()



        compose.onNode(hasSetTextAction()).performTextInput("Confirmado, envio hoje.")

        compose.onNodeWithContentDescription("Send").performClick()

        compose.waitForIdle()



        compose.onNodeWithText("Confirmado, envio hoje.").assertExists()

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-thread-sent.png")

    }



    @Test

    fun sendFailureIsReported() {

        render(FakeRepo(Result.success(sampleChats), Result.success(sampleMessages), Result.failure(IllegalStateException("HTTP 502"))))



        compose.waitForIdle()

        compose.onNodeWithText("Cliente SP").performClick()

        compose.waitForIdle()



        compose.onNode(hasSetTextAction()).performTextInput("Teste")

        compose.onNodeWithContentDescription("Send").performClick()

        compose.waitForIdle()



        compose.onNodeWithText("HTTP 502").assertExists()

    }



    @Test
    fun openingAThreadClearsItsUnreadBadge() {
        render(FakeRepo(Result.success(sampleChats), Result.success(sampleMessages)))
        compose.waitForIdle()

        // The sample chat has 2 unread messages.
        compose.onNodeWithText("2").assertExists()
        compose.onNodeWithText("Cliente SP").performClick()
        compose.waitForIdle()
        // In the thread now; the list is gone.

        // Back to the list: the badge is gone.
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("2").assertDoesNotExist()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-read-cleared.png")
    }

    @Test
    fun endToEndSyncOpenSendKeepsTheThreadConsistent() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                androidx.compose.material3.Surface(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    color = com.wa.beastclient.ui.theme.LocalWaColors.current.appSurface,
                ) {
                    OdooChatsScreen(
                        repo = FakeRepo(Result.success(sampleChats), Result.success(sampleMessages)),
                        onBack = {},
                        syncToLocal = { Result.success(OdooSync.SyncResult(chats = 2, messages = 5)) },
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Sync to phone").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("2 chats · 5 messages synced").assertExists()

        compose.onNodeWithText("Cliente SP").performClick()
        compose.waitForIdle()
        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("Pedido confirmado")
        compose.onNodeWithContentDescription("Send").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Pedido confirmado", substring = true).assertExists()
        compose.onNodeWithText("offline").assertDoesNotExist()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-flow.png")
    }

    @Test
    fun failedSendOffersRetry() {
        var attempts = 0
        val flaky = object : OdooRepository {
            override suspend fun chats() = Result.success(sampleChats)
            override suspend fun messages(chatKey: String, since: String) = Result.success(sampleMessages)
            override suspend fun send(chatKey: String, text: String): Result<String> {
                attempts++
                return if (attempts == 1) Result.failure(IllegalStateException("offline")) else Result.success("sent-after-retry")
            }
        }
        render(flaky)
        compose.waitForIdle()
        compose.onNodeWithText("Cliente SP").performClick()
        compose.waitForIdle()

        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("teste de envio")
        compose.onNodeWithContentDescription("Send").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("offline").assertExists()
        compose.onNodeWithText("Retry").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-send-retry.png")

        compose.onNodeWithText("Retry").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("offline").assertDoesNotExist()
        compose.onNodeWithText("teste de envio", substring = true).assertExists()
        assertEquals(2, attempts)
    }

    @Test
    fun emptyListWithoutAModulePointsAtSettings() {
        var wentBack = 0
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                androidx.compose.material3.Surface(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    color = com.wa.beastclient.ui.theme.LocalWaColors.current.appSurface,
                ) {
                    OdooChatsScreen(
                        repo = FakeRepo(Result.success(emptyList()), Result.success(emptyList())),
                        onBack = { wentBack++ },
                        configured = false,
                    )
                }
            }
        }

        compose.onNodeWithText("No module connected yet").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-not-connected.png")

        compose.onNodeWithText("Open module settings").performClick()
        assertEquals(1, wentBack)
    }

    @Test
    fun afterSyncingYouCanLeaveForTheList() {
        var opened = 0
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                androidx.compose.material3.Surface(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    color = com.wa.beastclient.ui.theme.LocalWaColors.current.appSurface,
                ) {
                    OdooChatsScreen(
                        repo = FakeRepo(Result.success(sampleChats), Result.success(sampleMessages)),
                        onBack = {},
                        syncToLocal = { Result.success(OdooSync.SyncResult(chats = 2, messages = 5)) },
                        onOpenLocalList = { opened++ },
                    )
                }
            }
        }

        compose.onNodeWithText("View in list").assertDoesNotExist()
        compose.onNodeWithText("Sync to phone").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("View in list").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-sync-view.png")

        compose.onNodeWithText("View in list").performClick()
        assertEquals(1, opened)
    }


    fun syncButtonReportsTheCount() {

        compose.setContent {

            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {

                androidx.compose.material3.Surface(

                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),

                    color = com.wa.beastclient.ui.theme.LocalWaColors.current.appSurface,

                ) {

                    OdooChatsScreen(

                        repo = FakeRepo(Result.success(sampleChats), Result.success(sampleMessages)),

                        onBack = {},

                        syncToLocal = { Result.success(OdooSync.SyncResult(chats = 2, messages = 5)) },

                    )

                }

            }

        }



        compose.waitForIdle()

        compose.onNodeWithText("Sync to phone").performClick()

        compose.waitForIdle()



        compose.onNodeWithText("2 chats", substring = true).assertExists()

        compose.onNodeWithText("5 messages synced", substring = true).assertExists()

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-sync.png")

    }



    @Test

    fun searchFiltersTheChats() {

        render(FakeRepo(Result.success(sampleChats), Result.success(sampleMessages)))



        compose.waitForIdle()

        compose.onNode(hasSetTextAction()).performTextInput("Loja")

        compose.waitForIdle()



        compose.onNodeWithText("Loja Rio").assertExists()

        compose.onNodeWithText("Cliente SP").assertDoesNotExist()

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-chats-search.png")

    }



    @Test

    fun unreadFilterHidesReadChats() {

        render(FakeRepo(Result.success(sampleChats), Result.success(sampleMessages)))



        compose.waitForIdle()

        compose.onNodeWithText("Unread only").performClick()

        compose.waitForIdle()



        compose.onNodeWithText("Cliente SP").assertExists()

        compose.onNodeWithText("Loja Rio").assertDoesNotExist()

    }



    @Test

    fun threadLoadsEarlierMessagesOnDemand() {

        val many = (0 until 60).map { i ->

            OdooBridge.Message("m$i", "5511999999999@s.whatsapp.net", i % 2 == 0, "Cliente", "mensagem $i", 1000L + i)

        }

        render(FakeRepo(Result.success(sampleChats), Result.success(many)))



        compose.waitForIdle()

        compose.onNodeWithText("Cliente SP").performClick()

        compose.waitForIdle()



        // Only the newest window is on screen, so the oldest message is not there yet.

        compose.onNodeWithText("mensagem 0").assertDoesNotExist()

        compose.onNodeWithText("Load earlier messages").assertExists()

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-thread-paged.png")



        compose.onNodeWithText("Load earlier messages").performClick()

        compose.waitForIdle()

        compose.onNodeWithText("mensagem 0").assertExists()

    }



    @Test

    fun replyIdeasFillTheComposer() {

        render(FakeRepo(Result.success(sampleChats), Result.success(sampleMessages)))



        compose.waitForIdle()

        compose.onNodeWithText("Cliente SP").performClick()

        compose.waitForIdle()



        compose.onNodeWithText("Got it, thanks!").assertExists()

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-reply-ideas.png")



        compose.onNodeWithText("Got it, thanks!").performClick()

        compose.waitForIdle()

        compose.onNodeWithText("Got it, thanks!").assertExists()

    }



    @Test

    fun threadShowsDaySeparators() {

        val day = 24L * 60L * 60L * 1000L

        val now = System.currentTimeMillis()

        val spaced = listOf(

            OdooBridge.Message("old", "5511999999999@s.whatsapp.net", false, "Cliente", "antigo", now - 2 * day),

            OdooBridge.Message("yest", "5511999999999@s.whatsapp.net", true, "Me", "ontem", now - day),

            OdooBridge.Message("today", "5511999999999@s.whatsapp.net", false, "Cliente", "hoje", now),

        )

        render(FakeRepo(Result.success(sampleChats), Result.success(spaced)))



        compose.waitForIdle()

        compose.onNodeWithText("Cliente SP").performClick()

        compose.waitForIdle()



        compose.onNodeWithText("Today").assertExists()

        compose.onNodeWithText("Yesterday").assertExists()

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-thread-days.png")

    }



    @Test

    fun syncReportsChatsThatFailed() {

        compose.setContent {

            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {

                androidx.compose.material3.Surface(

                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),

                    color = com.wa.beastclient.ui.theme.LocalWaColors.current.appSurface,

                ) {

                    OdooChatsScreen(

                        repo = FakeRepo(Result.success(sampleChats), Result.success(sampleMessages)),

                        onBack = {},

                        syncToLocal = {

                            Result.success(

                                OdooSync.SyncResult(chats = 1, messages = 3, failed = listOf("Cliente SP"))

                            )

                        },

                    )

                }

            }

        }



        compose.waitForIdle()

        compose.onNodeWithText("Sync to phone").performClick()

        compose.waitForIdle()



        compose.onNodeWithText("1 failed: Cliente SP", substring = true).assertExists()

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-sync-partial.png")

    }



    @Test

    fun listShowsWhenItWasLastRefreshed() {

        render(FakeRepo(Result.success(sampleChats), Result.success(sampleMessages)))



        compose.waitForIdle()

        compose.onNodeWithText("updated", substring = true).assertExists()

    }



    @Test
    fun unreadDividerSitsBeforeTheFirstIncomingAfterMyLastMessage() {
        val msgs = listOf(
            OdooBridge.Message("m1", "5511999999999@s.whatsapp.net", false, "Cliente SP", "Bom dia", 1800),
            OdooBridge.Message("m2", "5511999999999@s.whatsapp.net", true, "Me", "Oi, tudo bem?", 1810),
            OdooBridge.Message("m3", "5511999999999@s.whatsapp.net", false, "Cliente SP", "Tudo e voce?", 1820),
            OdooBridge.Message("m4", "5511999999999@s.whatsapp.net", false, "Cliente SP", "Segue o pedido", 1830),
        )
        assertEquals("m3", unreadDividerMessageId(msgs))
        assertEquals(null, unreadDividerMessageId(msgs.take(2)))
        assertEquals(null, unreadDividerMessageId(msgs.filter { !it.fromMe }))
    }

    @Test
    fun groupHeadingStaysPinnedWhileScrolling() {
        val now = System.currentTimeMillis()
        val chats = (1..12).map { n ->
            OdooBridge.Chat(
                "chat$n@s.whatsapp.net",
                "Contato $n",
                0,
                lastText = "ultima mensagem $n",
                lastTimestamp = if (n <= 6) now - n * 60_000L else now - (n + 20) * 86_400_000L,
            )
        }
        render(FakeRepo(Result.success(chats), Result.success(sampleMessages)))
        compose.waitForIdle()

        val headerBefore = compose.onNodeWithText("Earlier", substring = true)
            .fetchSemanticsNode().boundsInRoot.top
        compose.onNode(hasScrollAction()).performScrollToNode(androidx.compose.ui.test.hasText("Contato 12", substring = true))
        compose.waitForIdle()
        // Sticky: the heading clamps near the top instead of scrolling off with its chats.
        val headerAfter = compose.onNodeWithText("Earlier", substring = true)
            .fetchSemanticsNode().boundsInRoot.top
        org.junit.Assert.assertTrue("expected sticky header to move up: $headerBefore -> $headerAfter", headerAfter < headerBefore)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-chats-sticky.png")
    }

    @Test
    fun chatsGroupIntoTodayYesterdayWeekAndEarlier() {
        val now = 1_700_000_000_000L
        val day = 86_400_000L
        val chats = listOf(
            OdooBridge.Chat("a@s.whatsapp.net", "Hoje", 0, lastTimestamp = now - 60_000L),
            OdooBridge.Chat("b@s.whatsapp.net", "Ontem", 0, lastTimestamp = now - day),
            OdooBridge.Chat("c@s.whatsapp.net", "Semana", 0, lastTimestamp = now - 3 * day),
            OdooBridge.Chat("d@s.whatsapp.net", "Antigo", 0, lastTimestamp = now - 30 * day),
            OdooBridge.Chat("e@s.whatsapp.net", "Sem data", 0),
        )

        val labels = groupOdooChatsByDay(chats, now).filterIsInstance<OdooChatGroup.Header>().map { it.label }

        assertEquals(listOf("Today", "Yesterday", "This week", "Earlier"), labels)
    }

    @Test
    fun unreadPointerOutsideTheWindowGrowsIt() {
        // 80 messages, the unread pointer sits on message 10, far outside the default 50.
        val many = (1..80).map { n ->
            OdooBridge.Message("m$n", "5511999999999@s.whatsapp.net", n % 2 == 0, if (n % 2 == 0) "Me" else "Cliente SP", "mensagem $n", 1800L + n)
        }
        val chats = listOf(OdooBridge.Chat("5511999999999@s.whatsapp.net", "Cliente SP", 70, unreadFrom = "m10"))
        render(FakeRepo(Result.success(chats), Result.success(many)))
        compose.waitForIdle()
        compose.onNodeWithText("Cliente SP").performClick()
        compose.waitForIdle()

        // The window grew, so the divider exists and message 10 came with it.
        compose.onNodeWithText("New messages").assertExists()
        compose.onNodeWithText("mensagem 10", substring = true).assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-unread-window-grew.png")
    }

    @Test
    fun moduleUnreadPointerWinsOverTheLocalGuess() {
        val msgs = listOf(
            OdooBridge.Message("m1", "5511999999999@s.whatsapp.net", false, "Cliente SP", "Bom dia", 1800),
            OdooBridge.Message("m2", "5511999999999@s.whatsapp.net", true, "Me", "Oi", 1810),
            OdooBridge.Message("m3", "5511999999999@s.whatsapp.net", false, "Cliente SP", "Tudo bem?", 1820),
        )
        // The local guess would put the divider before m3; the module says m1.
        val chats = listOf(OdooBridge.Chat("5511999999999@s.whatsapp.net", "Cliente SP", 2, unreadFrom = "m1"))
        render(FakeRepo(Result.success(chats), Result.success(msgs)))
        compose.waitForIdle()
        compose.onNodeWithText("Cliente SP").performClick()
        compose.waitForIdle()

        val dividerTop = compose.onNodeWithText("New messages").fetchSemanticsNode().boundsInRoot.top
        val firstMessageTop = compose.onNodeWithText("Bom dia").fetchSemanticsNode().boundsInRoot.top
        // Divider sits above the first message, because that is where the module put it.
        org.junit.Assert.assertTrue("divider $dividerTop should be above $firstMessageTop", dividerTop < firstMessageTop)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-unread-from-module.png")
    }

    @Test
    fun threadDrawsTheUnreadDivider() {
        val msgs = listOf(
            OdooBridge.Message("m1", "5511999999999@s.whatsapp.net", false, "Cliente SP", "Bom dia", 1800),
            OdooBridge.Message("m2", "5511999999999@s.whatsapp.net", true, "Me", "Oi, tudo bem?", 1810),
            OdooBridge.Message("m3", "5511999999999@s.whatsapp.net", false, "Cliente SP", "Tudo e voce?", 1820),
        )
        render(FakeRepo(Result.success(sampleChats), Result.success(msgs)))
        compose.waitForIdle()
        compose.onNodeWithText("Cliente SP").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("New messages").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-unread-divider.png")
    }

    @Test
    fun longThreadOffersJumpToLatest() {
        val many = (1..40).map { n ->
            OdooBridge.Message("m$n", "5511999999999@s.whatsapp.net", n % 2 == 0, if (n % 2 == 0) "Me" else "Cliente SP", "mensagem $n", 1800L + n)
        }
        render(FakeRepo(Result.success(sampleChats), Result.success(many)))
        compose.waitForIdle()
        compose.onNodeWithText("Cliente SP").performClick()
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Jump to latest").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-thread-jump.png")

        compose.onNodeWithContentDescription("Jump to latest").performClick()
        compose.waitUntil(4_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Jump to latest")).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun longPressOffersCopyAndUseInReply() {
        render(FakeRepo(Result.success(sampleChats), Result.success(sampleMessages)))
        compose.waitForIdle()
        compose.onNodeWithText("Cliente SP").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Bom dia, chegou o pedido?").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("Copy").assertExists()
        compose.onNodeWithText("Use in reply").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-message-menu.png")

        compose.onNodeWithText("Copy").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Copied").assertExists()
        val clip = org.robolectric.RuntimeEnvironment.getApplication()
            .getSystemService(android.content.ClipboardManager::class.java)
            .primaryClip?.getItemAt(0)?.text?.toString()
        org.junit.Assert.assertEquals("Bom dia, chegou o pedido?", clip)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-message-copied.png")
    }

    @Test
    fun longPressCanDropTheMessageIntoTheComposer() {
        render(FakeRepo(Result.success(sampleChats), Result.success(sampleMessages)))
        compose.waitForIdle()
        compose.onNodeWithText("Cliente SP").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Bom dia, chegou o pedido?").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("Use in reply").performClick()
        compose.waitForIdle()

        // The composer now holds the message text.
        // One copy in the bubble, one now in the composer.
        compose.onAllNodes(androidx.compose.ui.test.hasText("Bom dia, chegou o pedido?", substring = true)).assertCountEquals(2)
    }

    @Test
    fun tappingTheCountCopiesTheJid() {
        render(FakeRepo(Result.success(sampleChats), Result.success(sampleMessages)))

        compose.waitForIdle()
        compose.onNodeWithText("Cliente SP").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("2 messages", substring = true).performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Copied").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/odoo-jid-copied.png")
    }


    fun showsEmptyState() {

        render(FakeRepo(Result.success(emptyList()), Result.success(emptyList())))



        compose.waitForIdle()

        compose.onNodeWithText("No chats returned").assertExists()

    }



    @Test

    fun showsErrorAndRetry() {

        render(FakeRepo(Result.failure(IllegalStateException("HTTP 500")), Result.success(emptyList())))



        compose.waitForIdle()

        compose.onNodeWithText("HTTP 500").assertExists()

        compose.onNodeWithText("Retry").assertExists()

    }



}


