package com.wa.beastclient.ui.components

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The /models payload shapes real providers return. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AiModelListTest {

    @Test
    fun readsTheDataEnvelope() {
        val json = """{"object":"list","data":[{"id":"gpt-4o-mini"},{"id":"gpt-4.1"}]}"""
        assertEquals(listOf("gpt-4o-mini", "gpt-4.1"), GlassxAi.parseModelIds(json))
    }

    @Test
    fun readsABareArrayOfObjects() {
        val json = """[{"id":"llama-3.3-70b"},{"id":"qwen2.5-72b"}]"""
        assertEquals(listOf("llama-3.3-70b", "qwen2.5-72b"), GlassxAi.parseModelIds(json))
    }

    @Test
    fun readsABareArrayOfStrings() {
        val json = """["a-model","b-model"]"""
        assertEquals(listOf("a-model", "b-model"), GlassxAi.parseModelIds(json))
    }

    @Test
    fun ignoresGarbageAndDuplicates() {
        assertEquals(emptyList<String>(), GlassxAi.parseModelIds("<html>oops</html>"))
        val dupes = """{"data":[{"id":"x"},{"id":"x"},{"name":"y"}]}"""
        assertEquals(listOf("x", "y"), GlassxAi.parseModelIds(dupes))
    }
}