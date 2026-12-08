package com.myankey.ime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MyanglishTransliteratorTest {

    @Test
    fun exactDictionaryMatchesTop() {
        val res = MyanglishTransliterator.transliterate("mingalaba")
        assertTrue(res.firstOrNull()?.text == "မင်္ဂလာပါ")
    }

    @Test
    fun aliasesUseTheSamePreferredSpellingAndMeaning() {
        val greeting = MyanglishTransliterator.transliterate("mingalabar").first()
        val entry = MyanglishTransliterator.dictionaryEntry(greeting.text)
        assertTrue(entry == MyanglishTransliterator.DictionaryEntry("mingalaba", "Hello / Greetings"))
    }

    @Test
    fun ambiguousInputKeepsMeaningsForEachBurmeseCandidate() {
        val entries = MyanglishTransliterator.transliterate("kyaung").associate {
            it.text to MyanglishTransliterator.dictionaryEntry(it.text)?.englishMeaning
        }
        assertTrue(entries["ကျောင်း"] == "School / Monastery")
        assertTrue(entries["ကြောင်"] == "Cat")
        assertTrue(entries["ကြောင့်"] == "Because of")
    }

    @Test
    fun expandedRhymesWork() {
        assertTrue(MyanglishTransliterator.transliterate("mal").any { it.text == "မယ်" })
        assertTrue(MyanglishTransliterator.transliterate("sine").any { it.text == "ဆိုင်" })
        assertTrue(MyanglishTransliterator.transliterate("sate").any { it.text == "စိတ်" })
        assertTrue(MyanglishTransliterator.transliterate("loke").any { it.text == "လုပ်" })
    }

    @Test
    fun hybridMultiSyllableSegmentationWorks() {
        val kaungTalNaw = MyanglishTransliterator.transliterate("kaungtalnaw")
        assertTrue(
            "Expected ကောင်းတယ်နော် in $kaungTalNaw",
            kaungTalNaw.any { it.text == "ကောင်းတယ်နော်" }
        )

        val thwarMal = MyanglishTransliterator.transliterate("thwarmal")
        assertTrue(
            "Expected သွားမယ် in $thwarMal",
            thwarMal.any { it.text == "သွားမယ်" }
        )

        val aMyar = MyanglishTransliterator.transliterate("amyar")
        assertTrue(
            "Expected အများ or အမျာ in $aMyar",
            aMyar.any { it.text.startsWith("အ") }
        )
    }

    @Test
    fun fuzzyTypoToleranceFindsCloseMatch() {
        val res = MyanglishTransliterator.transliterate("minglaba")
        assertTrue(
            "Expected မင်္ဂလာပါ for typo minglaba in $res",
            res.any { it.text == "မင်္ဂလာပါ" }
        )
    }

    @Test
    fun keepEnglishPreservesCase() {
        val res = MyanglishTransliterator.transliterate("Yangon")
        assertTrue(res.any { it.text == "Yangon" && it.note == "Keep English" })
    }

    @Test
    fun bigramPredictorFiltersByModeScript() {
        val learnedUnigrams = mapOf("meeting" to 50, "ကောင်းပါတယ်" to 10)
        val burmeseNext = BigramPredictor.predictNext(
            prevWord = "",
            mode = KeyboardMode.MYANGLISH,
            learnedBigrams = emptyMap(),
            learnedUnigrams = learnedUnigrams
        )
        assertFalse(burmeseNext.contains("meeting"))
        assertTrue(burmeseNext.contains("ကောင်းပါတယ်"))

        val englishNext = BigramPredictor.predictNext(
            prevWord = "",
            mode = KeyboardMode.ENGLISH,
            learnedBigrams = emptyMap(),
            learnedUnigrams = learnedUnigrams
        )
        assertTrue(englishNext.contains("meeting"))
        assertFalse(englishNext.contains("ကောင်းပါတယ်"))
    }
}
