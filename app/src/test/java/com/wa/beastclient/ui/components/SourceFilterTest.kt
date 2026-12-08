package com.wa.beastclient.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.wa.beastclient.data.db.ChatEntity
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WuppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Home-list source filter: the rule, the row, and narrow-screen scrolling. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class SourceFilterTest {

    @get:Rule
    val compose = createComposeRule()

    private val local = ChatEntity(jid = "5511@s.whatsapp.net", name = "Cliente local")
    private val odoo = ChatEntity(jid = "odoo:5511@s.whatsapp.net", name = "Cliente Odoo", provider = "odoo")

    @Test
    fun filterKeepsTheRightChats() {
        val all = listOf(local, odoo)
        assertEquals(all, filterBySource(all, SourceFilter.ALL))
        assertEquals(listOf(local), filterBySource(all, SourceFilter.LOCAL))
        assertEquals(listOf(odoo), filterBySource(all, SourceFilter.ODOO))
    }

    @Test
    fun rowShowsCountsAndReportsTaps() {
        var picked: SourceFilter? = null
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    SourceFilterRow(
                        selected = SourceFilter.ALL,
                        onSelect = { picked = it },
                        allCount = 12,
                        localCount = 9,
                        odooCount = 3,
                    )
                }
            }
        }

        compose.onNodeWithText("All · 12").assertExists()
        compose.onNodeWithText("On-phone bridge · 9").assertExists()
        compose.onNodeWithText("Odoo bridge · 3").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/source-filter-row.png")

        compose.onNodeWithText("Odoo bridge · 3").performClick()
        assertEquals(SourceFilter.ODOO, picked)
    }

    @Test
    fun narrowScreensCanScrollToTheLastChip() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    Box(modifier = Modifier.width(170.dp).padding(top = 16.dp)) {
                        SourceFilterRow(
                            selected = SourceFilter.ALL,
                            onSelect = {},
                            allCount = 12,
                            localCount = 9,
                            odooCount = 3,
                        )
                    }
                }
            }
        }

        // The row itself is the scrollable element, so long chips never get squeezed.
        compose.onNode(hasScrollAction()).assertExists()
        compose.onNodeWithText("Odoo bridge · 3").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/source-filter-scrolled.png")
    }

    @Test
    fun odooSelectedShowsTheSyncedSide() {
        compose.setContent {
            WuppTheme(assetManager = RuntimeEnvironment.getApplication().assets) {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalWaColors.current.appSurface) {
                    SourceFilterRow(
                        selected = SourceFilter.ODOO,
                        onSelect = {},
                        allCount = 12,
                        localCount = 9,
                        odooCount = 3,
                    )
                }
            }
        }

        compose.onNodeWithText("Odoo bridge · 3").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/home-source-odoo.png")
    }
}
