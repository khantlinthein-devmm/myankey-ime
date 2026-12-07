package com.myankey.ime

object ZawgyiConverter {

    private val zawgyiExclusiveRegex = Regex(
        "[\\u1033\\u1034\\u1060-\\u1097]|(?:^|\\s)\\u1031[\\u1000-\\u1021]|[\\u107E-\\u1084]|\\u1039(?![\\u1000-\\u1021])"
    )

    fun isLikelyZawgyi(text: String): Boolean {
        if (text.isBlank()) return false
        return zawgyiExclusiveRegex.containsMatchIn(text)
    }

    fun zg2uni(input: String): String {
        if (input.isEmpty()) return input
        var output = input

        // Normalize Zawgyi space/zero-width characters
        output = output.replace("\u200B", "")

        // Map Zawgyi specific characters to intermediate / Unicode forms
        val replacements = listOf(
            "\u106A" to " \u1009",
            "\u106B" to "\u100A",
            "\u106C" to "\u100B\u1039\u100B",
            "\u106D" to "\u100B\u1039\u100C",
            "\u106E" to "\u100D\u1039\u100D",
            "\u106F" to "\u100D\u1039\u100E",
            "\u1070" to "\u100F\u1039\u100D",
            "\u1071" to "\u1010\u1039\u1010",
            "\u1072" to "\u1010\u1039\u1010",
            "\u1073" to "\u1010\u1039\u1011",
            "\u1074" to "\u1010\u1039\u1011",
            "\u1075" to "\u1012\u1039\u1013",
            "\u1076" to "\u1012\u1039\u1013",
            "\u1077" to "\u1014\u1039\u1012",
            "\u1078" to "\u1014\u1039\u1013",
            "\u1079" to "\u1015\u1039\u1015",
            "\u107A" to "\u1016\u1039\u1016",
            "\u107B" to "\u1017\u1039\u1018",
            "\u107C" to "\u1018\u1039\u1018",
            "\u107D" to "\u103B",
            "\u1085" to "\u101C\u1039\u101C",
            "\u1086" to "\u103F",
            "\u1087" to "\u103E",
            "\u1088" to "\u103E\u102F",
            "\u1089" to "\u103E\u1030",
            "\u108A" to "\u103D\u103E",
            "\u108F" to "\u1014",
            "\u1090" to "\u101B",
            "\u1091" to "\u100F\u1039\u100D",
            "\u1092" to "\u100B\u1039\u100C",
            "\u1093" to "\u101B\u103E",
            "\u1094" to "\u1037",
            "\u1095" to "\u1037",
            "\u1096" to "\u1039\u1010\u103C",
            "\u1097" to "\u100B\u1039\u100B",
            "\u104E" to "\u104E\u1004\u103A\u1038",
            "\u1060" to "\u1039\u1000",
            "\u1061" to "\u1039\u1001",
            "\u1062" to "\u1039\u1002",
            "\u1063" to "\u1039\u1003",
            "\u1065" to "\u1039\u1005",
            "\u1066" to "\u1039\u1006",
            "\u1067" to "\u1039\u1006",
            "\u1068" to "\u1039\u1007",
            "\u1069" to "\u1039\u1008",
            "\u1033" to "\u102F",
            "\u1034" to "\u1030",
            "\u103A" to "\u103B",
            "\u1039" to "\u103A",
            "\u103B" to "\u103C", // temporary placeholder for ya-yit handled below
            "\u107E" to "\u103C",
            "\u107F" to "\u103C",
            "\u1080" to "\u103C",
            "\u1081" to "\u103C",
            "\u1082" to "\u103C",
            "\u1083" to "\u103C",
            "\u1084" to "\u103C"
        )
        // Use a careful two-step for 1039/103A/103B/103C
        // First mark Zawgyi asat (1039) & ya-pin (103A) & ya-yit (103B/107E-1084) & wa-swe (103C)
        output = output
            .replace("\u1039", "\uE001") // true asat
            .replace("\u103A", "\uE002") // ya-pin (Unicode 103B)
            .replace("\u103B", "\uE003") // ya-yit (Unicode 103C)
            .replace(Regex("[\\u107E-\\u1084]"), "\uE003")
            .replace("\u103C", "\uE004") // wa-swe (Unicode 103D)
            .replace("\u103D", "\uE005") // ha-hto (Unicode 103E)

        for ((k, v) in replacements) {
            if (k !in listOf("\u1039", "\u103A", "\u103B", "\u103C", "\u103D", "\u107E", "\u107F", "\u1080", "\u1081", "\u1082", "\u1083", "\u1084")) {
                output = output.replace(k, v)
            }
        }

        output = output
            .replace("\uE001", "\u103A")
            .replace("\uE002", "\u103B")
            .replace("\uE003", "\u103C")
            .replace("\uE004", "\u103D")
            .replace("\uE005", "\u103E")

        // Kinzi variants
        output = output
            .replace("\u1064", "\u1004\u103A\u1039")
            .replace("\u108B", "\u1004\u103A\u1039\u102D")
            .replace("\u108C", "\u1004\u103A\u1039\u102E")
            .replace("\u108D", "\u1004\u103A\u1039\u1036")
            .replace("\u108E", "\u102D\u1036")

        // Reorder e-vowel (\u1031) and ya-yit (\u103C) after base consonant (+ optional stacked consonant)
        val consonant = "[\u1000-\u1021\u1023-\u1027\u1029\u102A\u103F]"
        output = output.replace(
            Regex("(\u1031)?(\u103C)?($consonant(?:\u1039$consonant)?)")
        ) { m ->
            val eVowel = m.groupValues[1]
            val yaYit = m.groupValues[2]
            val base = m.groupValues[3]
            if (eVowel.isEmpty() && yaYit.isEmpty()) {
                base
            } else {
                base + yaYit + eVowel
            }
        }

        // Move Kinzi (\u1004\u103A\u1039) before the base consonant it follows if misplaced after vowels
        output = output.replace(
            Regex("($consonant)([\u103B-\u103E]*)\u1004\u103A\u1039"),
            "\u1004\u103A\u1039$1$2"
        )

        // Ensure standard vowel ordering: medials -> e-vowel -> i/ii -> u/uu -> anusvara -> visarga/dot below
        output = output
            .replace("\u1031\u103C", "\u103C\u1031")
            .replace("\u1031\u103B", "\u103B\u1031")
            .replace("\u1031\u103D", "\u103D\u1031")
            .replace("\u1031\u103E", "\u103E\u1031")
            .replace("\u103A\u1037", "\u1037\u103A")
            .replace("\u1036\u102F", "\u102F\u1036")
            .replace("\u1036\u102D", "\u102D\u1036")

        return output.trim()
    }
}
