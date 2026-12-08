package com.myankey.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnglishDictionaryTest {
    @Test
    fun completesWordsAndPreservesTypedCase() {
        assertTrue("hello" in EnglishDictionary.suggest("hel"))
        assertTrue("Hello" in EnglishDictionary.suggest("Hel"))
        assertTrue("HELLO" in EnglishDictionary.suggest("HEL"))
        assertTrue("keyboard" in EnglishDictionary.suggest("key"))
    }

    @Test
    fun completionListIsBoundedAndDoesNotRepeatTypedWord() {
        val matches = EnglishDictionary.suggest("thank")
        assertTrue(matches.isNotEmpty())
        assertTrue(matches.size <= 5)
        assertFalse("thank" in matches)
        assertEquals(matches.distinct(), matches)
    }

    @Test
    fun extractsOnlyAnOrdinaryEnglishPrefixAtTheCursor() {
        assertEquals("hel", EnglishDictionary.trailingPrefix("Good morning, hel"))
        assertNull(EnglishDictionary.trailingPrefix("hello "))
        assertNull(EnglishDictionary.trailingPrefix("name@exam"))
        assertNull(EnglishDictionary.trailingPrefix("first_name"))
        assertNull(EnglishDictionary.trailingPrefix("a".repeat(33)))
    }
}
