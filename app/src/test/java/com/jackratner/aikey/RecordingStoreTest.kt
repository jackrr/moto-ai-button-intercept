package com.jackratner.aikey

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordingStoreTest {
    @Test
    fun sanitizeReplacesPathCharacters() {
        assertEquals("a_b_c", RecordingStore.sanitize("a/b:c"))
    }

    @Test
    fun sanitizeTrimsSpeechPunctuation() {
        assertEquals("grocery list", RecordingStore.sanitize("  grocery list. "))
        assertEquals("hello", RecordingStore.sanitize("hello!"))
    }

    @Test
    fun sanitizeRejectsBlank() {
        assertNull(RecordingStore.sanitize(null))
        assertNull(RecordingStore.sanitize("  "))
        assertNull(RecordingStore.sanitize("..."))
    }

    @Test
    fun sanitizeCapsLength() {
        assertEquals(100, RecordingStore.sanitize("x".repeat(150))!!.length)
    }
}
