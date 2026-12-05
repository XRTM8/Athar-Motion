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
        'ب', 'ت', 'ث', 'س', 'ش', 'ص', 'ض', 'ط', 'ظ', 'ع', 'غ', 'ف', 'ق', 'ك', 'م', 'ن', 'ه', 'ي', 'ئ',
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
        val candidateIdx = (0 until word.length - 1).lastOrNull { idx ->
            val ch = word[idx]
            val next = word[idx + 1]
            isArabicLetter(ch) &&
                ch !in NON_LEFT_CONNECTING &&
                isArabicLetter(next) &&
                ch in HIGH_PRIORITY_LETTERS &&
                !(ch == 'ل' && (next == 'ا' || next == 'أ' || next == 'إ' || next == 'آ'))
        } ?: return word

        val repeatCount = level.coerceIn(1, 3)
        val sb = StringBuilder(word.length + repeatCount)
        sb.append(word, 0, candidateIdx + 1)
        repeat(repeatCount) { sb.append(TATWEEL) }
        sb.append(word, candidateIdx + 1, word.length)
        return sb.toString()
    }

    private fun isArabicLetter(ch: Char): Boolean = ch in '\u0621'..'\u064A'
}
