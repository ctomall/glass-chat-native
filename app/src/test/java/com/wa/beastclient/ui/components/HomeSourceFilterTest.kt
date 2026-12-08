package com.wa.beastclient.ui.components

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The shared home filter keeps the choice and remembers it on disk. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class HomeSourceFilterTest {

    @Test
    fun defaultsToAllBeforeAnythingIsPicked() {
        assertEquals(SourceFilter.ALL, HomeSourceFilter.read(RuntimeEnvironment.getApplication()))
    }

    @Test
    fun selectionIsPublishedAndPersisted() {
        val ctx = RuntimeEnvironment.getApplication()

        HomeSourceFilter.set(ctx, SourceFilter.ODOO)

        assertEquals(SourceFilter.ODOO, HomeSourceFilter.current())
        assertEquals(SourceFilter.ODOO, HomeSourceFilter.read(ctx))

        HomeSourceFilter.set(ctx, SourceFilter.LOCAL)
        assertEquals(SourceFilter.LOCAL, HomeSourceFilter.read(ctx))
    }
}