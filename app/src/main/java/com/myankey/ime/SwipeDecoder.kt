package com.myankey.ime

object SwipeDecoder {

    private val commonEnglishWords = listOf(
        "the", "and", "that", "have", "for", "not", "with", "you", "this", "but",
        "his", "from", "they", "say", "her", "she", "will", "one", "all", "would",
        "there", "their", "what", "out", "about", "who", "get", "which", "when", "make",
        "can", "like", "time", "just", "him", "know", "take", "people", "into", "year",
        "your", "good", "some", "could", "them", "see", "other", "than", "then", "now",
        "look", "only", "come", "its", "over", "think", "also", "back", "after", "use",
        "two", "how", "our", "work", "first", "well", "way", "even", "new", "want",
        "because", "any", "these", "give", "day", "most", "hello", "thanks", "thank",
        "sorry", "please", "love", "friend", "home", "phone", "meeting", "today",
        "tomorrow", "morning", "night", "happy", "great", "nice", "food", "water",
        "coffee", "school", "office", "myanmar", "yangon", "mandalay", "okay"
    )

    private val myanglishSwipeWords: List<Pair<String, String>> by lazy {
        val out = LinkedHashMap<String, String>()
        // Pull from MyanglishTransliterator phrase keys via transliterate or lexicon
        val seeds = listOf(
            "mingalaba", "naykaunglar", "kyayzu", "kyayzutinpartal", "hotekae",
            "mahotebu", "kaung", "kaungtal", "kaunglar", "sarpeep", "sarpyibi",
            "thwar", "thwarmal", "pyan", "pyanmal", "pyaw", "chittay", "lote",
            "loke", "nay", "par", "mal", "tal", "bu", "shi", "mashi", "bar",
            "balmharle", "akhu", "dinae", "manaephan", "manayka", "yangon",
            "mandalay", "myanmar", "aite", "thauk", "phonsat", "pikesan"
        )
        for (s in seeds) {
            val top = MyanglishTransliterator.transliterate(s).firstOrNull()?.text
            if (top != null && top != s) {
                out[s] = top
            }
        }
        for ((k, v) in MyanglishLexicon.extraPhrases) {
            if (k.all { it in 'a'..'z' } && v.isNotEmpty()) {
                out.putIfAbsent(k, v.first().first)
            }
        }
        out.entries.map { it.key to it.value }
    }

    /**
     * Decodes a swipe key sequence (e.g. "m-i-n-g-a-l-b-a" or "h-e-l-o") into ranked words.
     */
    fun decode(keySequence: List<Char>, mode: KeyboardMode): List<String> {
        if (keySequence.size < 2) return emptyList()
        val path = keySequence.map { it.lowercaseChar() }
        val first = path.first()
        val last = path.last()
        val pathStr = path.joinToString("")

        if (mode == KeyboardMode.ENGLISH) {
            return commonEnglishWords
                .asSequence()
                .filter { w ->
                    w.first() == first && w.last() == last && isSubsequenceWithSkip(w, pathStr)
                }
                .sortedBy { kotlin.math.abs(it.length - path.size) }
                .take(5)
                .toList()
        }

        // In MYANGLISH mode: match both Myanglish lexicon words (returning Myanmar) & English words
        val scored = mutableListOf<Pair<String, Int>>()
        for ((roman, myanmar) in myanglishSwipeWords) {
            if (roman.length < 2) continue
            if (roman.first() == first && roman.last() == last && isSubsequenceWithSkip(roman, pathStr)) {
                val lenDiff = kotlin.math.abs(roman.length - path.size)
                scored.add(myanmar to (100 - lenDiff * 5))
            }
        }

        // Also allow English swipe matches as fallback options
        for (w in commonEnglishWords) {
            if (w.first() == first && w.last() == last && isSubsequenceWithSkip(w, pathStr)) {
                val lenDiff = kotlin.math.abs(w.length - path.size)
                scored.add(w to (65 - lenDiff * 5))
            }
        }

        return scored
            .sortedByDescending { it.second }
            .map { it.first }
            .distinct()
            .take(5)
    }

    /**
     * Checks whether [word] (collapsing repeated adjacent letters like "ll" -> "l")
     * is a subsequence of the swiped [pathStr].
     */
    private fun isSubsequenceWithSkip(word: String, pathStr: String): Boolean {
        val collapsed = buildString {
            for (ch in word) {
                if (isEmpty() || last() != ch) append(ch)
            }
        }
        var wi = 0
        var pi = 0
        while (wi < collapsed.length && pi < pathStr.length) {
            if (collapsed[wi] == pathStr[pi]) {
                wi++
            }
            pi++
        }
        return wi == collapsed.length
    }
}
