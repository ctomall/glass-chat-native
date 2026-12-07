package com.wa.beastclient.ui.components

import android.app.Application
import android.content.res.Configuration
import com.wa.beastclient.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * The day labels are translated. This checks the translated resources on a
 * localized context instead of flipping the JVM's default locale, which used to
 * leak into every later test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class OdooDayLocalizationTest {

    @Test
    fun chineseResourcesCarryTheDayLabels() {
        val app = RuntimeEnvironment.getApplication()
        val config = Configuration(app.resources.configuration).apply {
            setLocale(Locale.SIMPLIFIED_CHINESE)
        }
        val zh = app.createConfigurationContext(config)
        assertEquals("今天", zh.getString(R.string.odoo_day_today))
        assertEquals("昨天", zh.getString(R.string.odoo_day_yesterday))
    }
}
