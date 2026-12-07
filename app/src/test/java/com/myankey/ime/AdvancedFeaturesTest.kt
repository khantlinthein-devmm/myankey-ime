package com.myankey.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdvancedFeaturesTest {

    @Test
    fun zawgyiDetectionWorks() {
        // Unicode text should not be flagged as Zawgyi
        assertFalse(ZawgyiConverter.isLikelyZawgyi("မင်္ဂလာပါ နေကောင်းလား"))
        // Zawgyi-exclusive codepoints (\u1031 before consonant, \u1033/\u1034, \u1060-\u1097, \u1039 asat)
        assertTrue(ZawgyiConverter.isLikelyZawgyi("\u1019\u1002\u1064\u101C\u102C\u1015\u102B"))
        assertTrue(ZawgyiConverter.isLikelyZawgyi("\u1031\u1014\u1031\u1000\u102C\u1004\u1039\u1038\u101C\u102C\u1038"))
    }

    @Test
    fun zawgyiConverterFixesEVowelAndAsat() {
        // Zawgyi "နေ" (\u1031\u1014) -> Unicode "နေ" (\u1014\u1031)
        val converted = ZawgyiConverter.zg2uni("\u1031\u1014")
        assertEquals("နေ", converted)

        // Zawgyi "ကု" with \u1033 -> Unicode \u1000\u102F
        val uConverted = ZawgyiConverter.zg2uni("\u1000\u1033")
        assertEquals("ကု", uConverted)
    }

    @Test
    fun contextEmojiSuggestionsWork() {
        assertTrue(EmojiData.suggestForText("ချစ်တယ်").contains("❤️"))
        assertTrue(EmojiData.suggestForText("ကျေးဇူး").contains("🙏"))
        assertTrue(EmojiData.suggestForText("hello").contains("👋"))
    }

    @Test
    fun burmeseUnicodeHelperReordersVisualOrder() {
        // User typed ေ (\u1031) first, then က (\u1000) -> should reorder to ကေ (\u1000\u1031)
        val res = BurmeseUnicodeHelper.computeSmartInsert("\u1031", "\u1000")
        assertEquals(1, res.deleteBeforeCount)
        assertEquals("ကေ", res.insertText)

        // User typed ေ\u103C then ပ -> should reorder to ပြေ
        val resMedial = BurmeseUnicodeHelper.computeSmartInsert("\u1031\u103C", "ပ")
        assertEquals(2, resMedial.deleteBeforeCount)
        assertEquals("ပြေ", resMedial.insertText)
    }

    @Test
    fun swipeDecoderMatchesEnglishAndMyanglish() {
        val en = SwipeDecoder.decode("helo".toList(), KeyboardMode.ENGLISH)
        assertTrue("Expected hello in $en", en.contains("hello"))

        val my = SwipeDecoder.decode("mingalaba".toList(), KeyboardMode.MYANGLISH)
        assertTrue("Expected မင်္ဂလာပါ in $my", my.contains("မင်္ဂလာပါ"))
    }
}
