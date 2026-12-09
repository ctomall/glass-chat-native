package com.wa.beastclient.ui.components



import android.app.Application

import androidx.compose.foundation.layout.Column

import androidx.compose.foundation.layout.Spacer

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



/** The standalone chip row used above the on-phone chat composer. */

@RunWith(RobolectricTestRunner::class)

@GraphicsMode(GraphicsMode.Mode.NATIVE)

@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")

class ComposerAiChipsTest {



    @get:Rule

    val compose = createComposeRule()



    private fun render(visible: Boolean) {

        compose.setContent {

            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {

                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {

                    Column {

                        Spacer(Modifier.weight(1f))

                        ComposerAiChips(visible = visible, onAction = {})

                    }

                }

            }

        }

    }



    @Test

    fun chipsShowWhenTheComposerIsActive() {

        render(true)



        compose.onNodeWithText("Summarise").assertExists()

        compose.onNodeWithText("Suggest").assertExists()

        // Translate moved to the composer button, so the chip row no longer repeats it.
        compose.onNodeWithText("Translate").assertDoesNotExist()

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/composer-chips.png")

    }



    @Test

    fun chipsHideWhenIdle() {

        render(false)



        compose.onNodeWithText("Summarise").assertDoesNotExist()

    }


    @Test
    fun polishChipOnlyShowsWhenThereIsADraft() {
        val hasDraft = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                androidx.compose.material3.Surface(color = LocalWaColors.current.appSurface) {
                    androidx.compose.foundation.layout.Column {
                        ComposerAiChips(visible = true, onAction = {}, hasDraft = hasDraft.value)
                    }
                }
            }
        }

        compose.onNodeWithText("Polish").assertDoesNotExist()

        hasDraft.value = true
        compose.waitForIdle()
        compose.onNodeWithText("Polish").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/composer-chips-polish.png")
    }


    @Test
    fun withoutAnEndpointOnlyTheOnDeviceChipsShow() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                androidx.compose.material3.Surface(color = LocalWaColors.current.appSurface) {
                    androidx.compose.foundation.layout.Column {
                        ComposerAiChips(visible = true, onAction = {}, hasDraft = true, configured = false)
                    }
                }
            }
        }

        compose.onNodeWithText("Summarise").assertExists()
        compose.onNodeWithText("Suggest").assertExists()
        compose.onNodeWithText("Translate").assertDoesNotExist()
        compose.onNodeWithText("Polish").assertDoesNotExist()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/composer-chips-local-only.png")
    }
}
