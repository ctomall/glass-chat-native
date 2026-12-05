package com.wa.beastclient.ui.screens

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.wa.beastclient.R
import com.wa.beastclient.core.service.BridgeStatus
import com.wa.beastclient.ui.theme.WuppTheme
import org.junit.Rule
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The link screen must stay usable before any account is linked: the QR and phone
 * tabs are the only way in, and the diagnostics entry has to be reachable even
 * while the bridge is still connecting.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class LinkDeviceScreenUiTest {

    @get:Rule
    val compose = createComposeRule()

    private fun text(resId: Int): String = RuntimeEnvironment.getApplication().getString(resId)

    private var refreshCount = 0

    private fun render(status: BridgeStatus = BridgeStatus()) {
        refreshCount = 0
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                LinkDeviceScreen(
                    bridgeStatus = status,
                    onPairPhone = { _, _ -> },
                    onRefreshConnection = { refreshCount++ }
                )
            }
        }
    }

    @Test
    fun showsTabsAndDiagnosticsEntry() {
        render()

        compose.onNodeWithText(text(R.string.link_mode_qr)).assertExists()
        compose.onNodeWithText(text(R.string.link_mode_phone)).assertExists()
        compose.onNodeWithText(text(R.string.link_device_view_diagnostics)).assertExists()
    }

    @Test
    fun phoneTabRevealsNumberField() {
        render()

        compose.onNodeWithText(text(R.string.link_mode_phone)).performClick()

        compose.onNodeWithText(text(R.string.ui_link_device_enter_your_phone_number)).assertExists()
        compose.onNodeWithText(text(R.string.ui_link_device_get_linking_code)).assertExists()
    }

    @Test
    fun slowConnectHintStaysHiddenBeforeTheThreshold() {
        render()

        compose.mainClock.advanceTimeBy((LINK_SLOW_CONNECT_SECONDS - 5) * 1_000L)
        compose.waitForIdle()

        compose.onNodeWithText(text(R.string.link_device_connection_hint)).assertDoesNotExist()
    }

    @Test
    fun slowConnectHintAppearsWhileWaitingForQr() {
        render()

        compose.mainClock.advanceTimeBy((LINK_SLOW_CONNECT_SECONDS + 1) * 1_000L)
        compose.waitForIdle()

        compose.onNodeWithText(text(R.string.link_device_connection_hint)).assertExists()
    }

    @Test
    fun retriesOnItsOwnWhenTheQrDoesNotArrive() {
        render()

        compose.mainClock.advanceTimeBy((LINK_SLOW_CONNECT_SECONDS + 2) * 1_000L)
        compose.waitForIdle()

        assertEquals(1, refreshCount)
        compose.onNodeWithText(text(R.string.link_device_connection_hint)).assertExists()
    }

    @Test
    fun stopsRetryingAfterTheLimit() {
        render()

        repeat(LINK_MAX_AUTO_RETRIES + 1) {
            compose.mainClock.advanceTimeBy((LINK_SLOW_CONNECT_SECONDS + 2) * 1_000L)
            compose.waitForIdle()
        }

        assertEquals(LINK_MAX_AUTO_RETRIES, refreshCount)
    }

    fun hardErrorIsShownInsteadOfHint() {
        render(BridgeStatus(connectionState = "ERROR", lastError = "persisted role mismatch"))

        compose.onNodeWithText("persisted role mismatch").assertExists()
    }
}
