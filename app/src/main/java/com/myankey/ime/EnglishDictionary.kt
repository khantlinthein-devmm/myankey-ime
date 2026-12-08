package com.myankey.ime

internal object EnglishDictionary {
    val commonWords = listOf(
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

    private val completions by lazy {
        val everydayWords = """
            hello help helpful helping welcome everyone everything everyday nothing something
            thank thanks thankful good goodbye goodness morning afternoon evening tonight tomorrow yesterday
            please pleasant pleasure sorry apologize excuse ready really remember forget
            message messages messaging messenger meet meeting meetings conversation communicate community
            computer computers computing keyboard keyboards typing typed type translate translation
            translate translator english englishman dictionary dictionaries suggest suggestion suggestions
            language languages word words writing write written read reading book books study learning learn
            student students teacher class classes homework lesson lessons practice exam
            email emails address contact contacts account accounts password username profile
            send sent sending receive received reply replied respond response answer answers
            work working worked worker job jobs business company project projects team teams office
            schedule appointment plan plans planning calendar time times minute minutes hour hours
            monday tuesday wednesday thursday friday saturday sunday weekend weeks week month months
            january february march april may june july august september october november december
            travel traveling trip vacation hotel ticket tickets restaurant airport train bus station
            city country place places visit visiting location locations direction directions map
            breakfast lunch dinner eat eating drink drinking tea milk coffee sugar rice noodles
            shopping shop shops buy buying bought price prices money cost pay payment order orders
            create created creating edit edited editing update updated updating save saved delete deleted
            start started starting finish finished end ending open opened close closed check checked
            issue issues problem problems question questions solution solutions change changed changes
            download downloads uploaded upload install installed installation application applications
            android windows mobile laptop desktop device devices internet network website browser
            performance improve improvement fast faster slow slower quick quickly easy easier difficult
            available availability unable possible probably maybe actually exactly certainly sure
            information details important include including example examples different difference
            together family mother father brother sister friends children parent parents
            school university hospital doctor health healthy beautiful wonderful amazing better best
            going coming getting making having doing looking thinking speaking calling called
            allowed allow choose chosen choice select selected replace replacement correct correction
            message please after again already always never sometimes often later early before during
            upstairs downstairs left right next last middle around across above below under near far
            connect connected connection support supported service services system settings setting
        """.trim().split(Regex("""\s+"""))
        val byPrefix = mutableMapOf<String, MutableList<String>>()
        for (word in (commonWords + everydayWords).distinct()) {
            for (length in 2 until word.length) {
                val matches = byPrefix.getOrPut(word.substring(0, length)) { mutableListOf() }
                if (matches.size < 5) matches.add(word)
            }
        }
        byPrefix
    }

    fun trailingPrefix(before: CharSequence): String? {
        val prefix = before.takeLastWhile(::isAsciiLetter).toString()
        val preceding = before.getOrNull(before.length - prefix.length - 1)
        return prefix.takeIf {
            it.length in 2..32 && (preceding == null ||
                !preceding.isLetterOrDigit() && preceding !in "_-'’@")
        }
    }

    private fun isAsciiLetter(char: Char) = char in 'a'..'z' || char in 'A'..'Z'

    fun suggest(prefix: String): List<String> {
        return completions[prefix.lowercase()].orEmpty().map { word ->
            val suffix = word.substring(prefix.length)
            prefix + if (prefix.all { it in 'A'..'Z' }) suffix.uppercase() else suffix
        }
    }
}
