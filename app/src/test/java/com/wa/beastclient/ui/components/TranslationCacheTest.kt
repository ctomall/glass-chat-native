package com.wa.beastclient.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The bubble translation cache is small and reuses entries. */
class TranslationCacheTest {

    @Test
    fun remembersAndEvictsTheOldestEntry() {
        TranslationCache.put("a|oi", "hello")
        assertEquals("hello", TranslationCache.get("a|oi"))

        repeat(45) { TranslationCache.put("bulk|$it", "v$it") }
        // The first entry is gone once the cache is full.
        assertNull(TranslationCache.get("a|oi"))
        assertEquals("v44", TranslationCache.get("bulk|44"))
    }
}
