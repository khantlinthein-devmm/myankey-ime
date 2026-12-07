package com.myankey.ime

object BigramPredictor {

    private val burmeseBigrams: Map<String, List<String>> = mapOf(
        "မင်္ဂလာပါ" to listOf("နေကောင်းလား", "ခင်ဗျာ", "ရှင်", "ဘာကူညီပေးရမလဲ"),
        "နေ" to listOf("ကောင်းလား", "ကောင်းပါတယ်", "ကောင်းတယ်", "မကောင်းဘူး"),
        "နေကောင်းလား" to listOf("ကောင်းပါတယ်", "ဟုတ်ကဲ့", "အေးဆေးပါပဲ"),
        "ကျေးဇူး" to listOf("တင်ပါတယ်", "အများကြီးတင်ပါတယ်", "ပါ"),
        "ကျေးဇူးတင်ပါတယ်" to listOf("ရပါတယ်", "ကိစ္စမရှိပါဘူး", "ဟုတ်ကဲ့"),
        "ဟုတ်ကဲ့" to listOf("ပါ", "ခင်ဗျာ", "ရှင်", "ရပါတယ်"),
        "ဘာ" to listOf("လုပ်နေလဲ", "ဖြစ်လို့လဲ", "စားမလဲ"),
        "ဘယ်" to listOf("သွားမလို့လဲ", "မှာလဲ", "သူလဲ", "လိုလဲ"),
        "စား" to listOf("ပြီးပြီလား", "ပြီးပြီ", "ချင်တယ်", "မယ်"),
        "သွား" to listOf("မယ်", "တော့မယ်", "ချင်တယ်", "ပြီးပြီ"),
        "အခု" to listOf("ဘယ်မှာလဲ", "လာနေပြီ", "လုပ်နေတယ်"),
        "ဒီနေ့" to listOf("အားလား", "အလုပ်ရှိတယ်")
    )

    private val englishBigrams: Map<String, List<String>> = mapOf(
        "hello" to listOf("how", "there", "friend"),
        "how" to listOf("are", "is", "about"),
        "thank" to listOf("you", "so"),
        "good" to listOf("morning", "evening", "luck"),
        "see" to listOf("you", "soon", "tomorrow")
    )

    private val allBurmeseBigrams: Map<String, List<String>> by lazy {
        val merged = LinkedHashMap<String, List<String>>(burmeseBigrams)
        for ((k, v) in MyanglishLexicon.extraBigrams) {
            val existing = merged[k]
            merged[k] = if (existing == null) v else (existing + v).distinct()
        }
        merged
    }

    private fun isBurmeseWord(word: String): Boolean {
        return word.any { it in '\u1000'..'\u109F' }
    }

    fun predictNext(
        prevWord: String,
        mode: KeyboardMode,
        learnedBigrams: Map<String, Map<String, Int>>,
        learnedUnigrams: Map<String, Int>
    ): List<String> {
        val out = LinkedHashSet<String>()
        val cleanPrev = prevWord.trim()

        if (mode == KeyboardMode.ENGLISH) {
            learnedBigrams[cleanPrev]?.entries
                ?.filter { !isBurmeseWord(it.key) }
                ?.sortedByDescending { it.value }
                ?.take(3)
                ?.forEach { out.add(it.key) }
            englishBigrams[cleanPrev.lowercase()]?.forEach { out.add(it) }
            learnedUnigrams.entries
                .filter { !isBurmeseWord(it.key) }
                .sortedByDescending { it.value }
                .take(2)
                .forEach { out.add(it.key) }
            listOf("Hello", "Thank you", "Yangon", "Myanmar").forEach { out.add(it) }
            return out.take(6)
        }

        if (cleanPrev.isNotEmpty()) {
            learnedBigrams[cleanPrev]?.entries
                ?.filter { isBurmeseWord(it.key) }
                ?.sortedByDescending { it.value }
                ?.take(4)
                ?.forEach { out.add(it.key) }
            allBurmeseBigrams[cleanPrev]?.forEach { out.add(it) }
        }

        learnedUnigrams.entries
            .filter { isBurmeseWord(it.key) }
            .sortedByDescending { it.value }
            .take(3)
            .forEach { out.add(it.key) }

        listOf("မင်္ဂလာပါ", "နေကောင်းလား", "ကျေးဇူးတင်ပါတယ်", "ဟုတ်ကဲ့", "မြန်မာ")
            .forEach { out.add(it) }

        return out.take(6)
    }
}
