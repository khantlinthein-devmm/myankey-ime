package com.myankey.ime

data class UnicodeEditResult(
    val deleteBeforeCount: Int,
    val insertText: String
)

object BurmeseUnicodeHelper {

    private fun isConsonant(c: Char): Boolean = c in '\u1000'..'\u1021' || c == '\u103F'

    /**
     * Reorders Myanmar Unicode visual-order input cleanly (e.g. if user types ေ or ြ before
     * typing the base consonant, or types tone/vowel signs out of canonical order).
     */
    fun computeSmartInsert(beforeCursor: String, newChar: String): UnicodeEditResult {
        if (newChar.length != 1) return UnicodeEditResult(0, newChar)
        val ch = newChar[0]

        // 1. Visual-order habit: user typed ေ (\u1031) or ြ (\u103C) before base consonant
        if (isConsonant(ch) && beforeCursor.isNotEmpty()) {
            val tailMatch = Regex("(?:^|[^\\u1000-\\u1021\\u103F])(\\u1031\\u103C?|\\u103C\\u1031?)$")
                .find(beforeCursor)
            if (tailMatch != null) {
                val prefixMarks = tailMatch.groupValues[1]
                val hasE = '\u1031' in prefixMarks
                val hasYaYit = '\u103C' in prefixMarks
                val reordered = buildString {
                    append(ch)
                    if (hasYaYit) append('\u103C')
                    if (hasE) append('\u1031')
                }
                return UnicodeEditResult(prefixMarks.length, reordered)
            }
        }

        // 2. Canonical ordering for vowel/medial/tone signs when typed in wrong order
        if (beforeCursor.isNotEmpty()) {
            val last = beforeCursor.last()
            // Medial typed after ေ (\u1031) -> move medial before \u1031
            if (ch in '\u103B'..'\u103E' && last == '\u1031') {
                return UnicodeEditResult(1, "${ch}\u1031")
            }
            // Dot-below (\u1037) typed before asat (\u103A) -> keep asat after or normal order:
            // Canonical order: \u102F/\u1030 before \u1036, \u102D before \u1036
            if (ch in listOf('\u102D', '\u102F', '\u1030') && last == '\u1036') {
                return UnicodeEditResult(1, "${ch}\u1036")
            }
            // Dot-below (\u1037) before visarga (\u1038)
            if (ch == '\u1037' && last == '\u1038') {
                return UnicodeEditResult(1, "\u1037\u1038")
            }
        }

        return UnicodeEditResult(0, newChar)
    }
}
