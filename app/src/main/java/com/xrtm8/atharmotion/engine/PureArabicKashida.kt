package com.xrtm8.atharmotion.engine

/**
 * Lightweight Arabic kashida (tatweel) engine inspired by Athar-Studio's PureArabicKashidaEngine.
 * Inserts tatweel ('\u0640') after valid right-and-left connecting Arabic letters according to level (0..3).
 */
object PureArabicKashida {
    private const val TATWEEL = '\u0640'

    private val NON_LEFT_CONNECTING = setOf(
        'ا', 'أ', 'إ', 'آ', 'د', 'ذ', 'ر', 'ز', 'و', 'ؤ', 'ة', 'ى', 'ء',
    )

    private val HIGH_PRIORITY_LETTERS = setOf(
        'ب', 'ت', 'ث', 'ج', 'ح', 'خ', 'س', 'ش', 'ص', 'ض', 'ط', 'ظ', 'ع', 'غ', 'ف', 'ق', 'ك', 'ل', 'م', 'ن', 'ه', 'ي', 'ئ',
    )

    fun apply(text: String, level: Int): String {
        val cleanLevel = level.coerceIn(0, 3)
        if (cleanLevel == 0 || text.isBlank()) return text
        return text.split('\n').joinToString("\n") { line ->
            line.split(' ').joinToString(" ") { word ->
                applyToWord(word, cleanLevel)
            }
        }
    }

    private fun applyToWord(word: String, level: Int): String {
        if (word.length < 3) return word
        var candidateInsertAfter = -1
        for (idx in word.length - 2 downTo 0) {
            val ch = word[idx]
            if (!isArabicLetter(ch) || ch in NON_LEFT_CONNECTING || ch !in HIGH_PRIORITY_LETTERS) continue
            var nextIdx = idx + 1
            while (nextIdx < word.length && isArabicDiacritic(word[nextIdx])) {
                nextIdx++
            }
            if (nextIdx >= word.length) continue
            val next = word[nextIdx]
            if (!isArabicLetter(next)) continue
            if (ch == 'ل' && (next == 'ا' || next == 'أ' || next == 'إ' || next == 'آ')) continue
            candidateInsertAfter = nextIdx - 1
            break
        }
        if (candidateInsertAfter < 0) return word

        val repeatCount = level.coerceIn(1, 3)
        val sb = StringBuilder(word.length + repeatCount)
        sb.append(word, 0, candidateInsertAfter + 1)
        repeat(repeatCount) { sb.append(TATWEEL) }
        sb.append(word, candidateInsertAfter + 1, word.length)
        return sb.toString()
    }

    private fun isArabicLetter(ch: Char): Boolean = ch in '\u0621'..'\u064A'

    private fun isArabicDiacritic(ch: Char): Boolean = ch in '\u064B'..'\u065F' || ch == '\u0670'
}
