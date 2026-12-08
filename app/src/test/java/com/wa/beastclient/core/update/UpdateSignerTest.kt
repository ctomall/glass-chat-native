package com.wa.beastclient.core.update

import android.app.Application
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/**
 * The updater must refuse an APK that is not signed like the running app,
 * because Android would fail the install with a much less helpful message.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class UpdateSignerTest {

    @Test
    fun refusesAnApkWithADifferentOrMissingSigner() {
        val ctx = RuntimeEnvironment.getApplication()
        val fake = File(ctx.cacheDir, "not-really.apk").apply {
            writeText("GIF89a not an apk")
        }

        val result = WuppUpdater.installApk(ctx, fake)

        assertTrue("expected a failure, got $result", result.isFailure)
        val message = result.exceptionOrNull()?.message.orEmpty()
        assertTrue(
            "expected the signature hint, got: $message",
            message.contains("different key") || message.contains("签名"),
        )
    }
}
