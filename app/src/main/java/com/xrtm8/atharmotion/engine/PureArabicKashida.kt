package com.xrtm8.atharmotion.engine

import android.graphics.Paint
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Calligraphic Arabic kashida (tatweel) and paragraph block-balancing engine
 * ported from Athar-Studio's PureArabicKashidaEngine & ArabicParagraphJustifier.
 *
 * Implements:
 * - Calligraphic letter priority (Seen/Sheen, Saad/Daad, Taa/Zaa, Jeem/Haa/Khaa, etc.)
 * - Golden Pre-Final rule (+10 priority before the final glyph)
 * - Disallowed Lam-Alef ligature & discouraged Meem-before-Jeem/Haa/Khaa
 * - Full Tashkeel / Harakat preservation attached directly to base glyphs
 * - Optional multiline optical block balancing (`balanceLines`)
 */
object PureArabicKashida {
    private const val TATWEEL = '\u0640'

    data class ArabicToken(
        val char: Char,
        val suffix: String = "",
    )

    data class KashidaOpportunity(
        val baseChar: Char,
        val nextChar: Char,
        val priority: Int,
    )

    private val DUAL_JOINING = setOf(
        'ب', 'ت', 'ث', 'ج', 'ح', 'خ', 'س', 'ش', 'ص', 'ض', 'ط', 'ظ',
        'ع', 'غ', 'ف', 'ق', 'ك', 'ل', 'م', 'ن', 'ه', 'ي', 'ئ',
    )

    private val RIGHT_JOINING = setOf(
        'ا', 'أ', 'إ', 'آ', 'ٱ', 'د', 'ذ', 'ر', 'ز', 'و', 'ؤ', 'ة', 'ى',
    )

    private fun isArabicMark(c: Char): Boolean =
        (c in '\u0600'..'\u06FF' || c in '\u08A0'..'\u08FF') &&
            Character.getType(c) == Character.NON_SPACING_MARK.toInt()

    private fun getCalligraphicPriority(currChar: Char, nextChar: Char, isPreFinal: Boolean): Int {
        if (currChar == 'ل' && nextChar in setOf('ا', 'أ', 'إ', 'آ', 'ٱ')) {
            return -1
        }
        if (currChar == 'م' && nextChar in setOf('ج', 'ح', 'خ')) {
            return 1
        }
        var score = when (currChar) {
            'س', 'ش' -> 15
            'ص', 'ض' -> 14
            'ط', 'ظ' -> 13
            'ج', 'ح', 'خ' -> 12
            'ف', 'ق' -> 11
            'ع', 'غ' -> 10
            'ب', 'ت', 'ث', 'ن', 'ي', 'ئ' -> 9
            'ك', 'ل' -> 7
            'م' -> 5
            'ه' -> 3
            else -> 4
        }
        if (isPreFinal) {
            score += 10
        }
        return score
    }

    fun tokenizeWord(word: String): List<ArabicToken> {
        val tokens = ArrayList<ArabicToken>()
        var i = 0
        while (i < word.length) {
            val base = word[i++]
            val start = i
            while (i < word.length && (isArabicMark(word[i]) || word[i] == TATWEEL)) i++
            tokens.add(ArabicToken(base, word.substring(start, i)))
        }
        return tokens
    }

    fun apply(
        text: String,
        level: Int,
        balanceLines: Boolean = false,
        mode: com.xrtm8.atharmotion.model.KashidaMode = com.xrtm8.atharmotion.model.KashidaMode.SMART,
    ): String {
        val cleanLevel = level.coerceIn(0, 3)
        var out = text
        if (cleanLevel > 0 && out.isNotBlank()) {
            val tatweel = TATWEEL.toString().repeat(cleanLevel)
            out = out.split('\n').joinToString("\n") { line ->
                line.split(' ').joinToString(" ") { word ->
                    stretchWordByMode(word, tatweel, mode)
                }
            }
        }
        if (balanceLines && out.contains('\n')) {
            out = balanceArabicBlock(out)
        }
        return out
    }

    private fun stretchWordByMode(
        word: String,
        tatweel: String,
        mode: com.xrtm8.atharmotion.model.KashidaMode,
    ): String {
        if (word.length < 2) return word
        val tokens = tokenizeWord(word)
        if (tokens.size < 2) return word

        val cands = ArrayList<Pair<Int, Int>>()
        for (idx in 0 until tokens.size - 1) {
            val currC = tokens[idx].char
            val nextC = tokens[idx + 1].char
            if (currC in DUAL_JOINING && (nextC in DUAL_JOINING || nextC in RIGHT_JOINING)) {
                val p = getCalligraphicPriority(currC, nextC, idx == tokens.size - 2)
                if (p > 0) cands.add(idx to p)
            }
        }
        if (cands.isEmpty()) return word

        val selected = HashSet<Int>()
        when (mode) {
            com.xrtm8.atharmotion.model.KashidaMode.SMART -> {
                cands.maxByOrNull { it.second }?.first?.let { selected.add(it) }
            }
            com.xrtm8.atharmotion.model.KashidaMode.PRE_FINAL -> {
                val pf = cands.find { it.first == tokens.size - 2 }?.first ?: cands.last().first
                selected.add(pf)
            }
            com.xrtm8.atharmotion.model.KashidaMode.TEETH -> {
                val teeth = setOf('س', 'ش', 'ص', 'ض', 'ب', 'ت', 'ث', 'ن', 'ي', 'ئ')
                val matches = cands.filter { tokens[it.first].char in teeth }
                if (matches.isNotEmpty()) {
                    matches.forEach { selected.add(it.first) }
                } else {
                    cands.maxByOrNull { it.second }?.first?.let { selected.add(it) }
                }
            }
            com.xrtm8.atharmotion.model.KashidaMode.ALL -> {
                cands.forEach { selected.add(it.first) }
            }
        }

        val sb = StringBuilder(word.length + tatweel.length * selected.size)
        for (idx in tokens.indices) {
            sb.append(tokens[idx].char)
            sb.append(tokens[idx].suffix)
            if (idx in selected) sb.append(tatweel)
        }
        return sb.toString()
    }

    fun balanceArabicBlock(text: String, paint: Paint? = null): String {
        val lines = text.split('\n')
        if (lines.size <= 1) return text
        val cleanedLines = lines.map { it.replace(TATWEEL.toString(), "") }
        val weights = cleanedLines.map { line ->
            val measured = if (paint != null) runCatching { paint.measureText(line) }.getOrDefault(0f) else 0f
            if (measured > 0f) measured else computeAnatomicalWeight(line)
        }
        val maxWeight = weights.maxOrNull() ?: return text
        if (maxWeight <= 0f) return text

        val unitWeight = if (paint != null) {
            val tw = runCatching { paint.measureText(TATWEEL.toString()) }.getOrDefault(0f)
            if (tw <= 0.01f) return text
            tw
        } else {
            0.85f
        }
        val maxPerLine = if (paint != null) 45 else 25

        return cleanedLines.mapIndexed { i, line ->
            val deficit = maxWeight - weights[i]
            if (deficit <= unitWeight * 0.5f || line.trim().isEmpty()) {
                line
            } else {
                val needed = (deficit / unitWeight).roundToInt().coerceIn(1, maxPerLine)
                distributeKashidas(line, needed)
            }
        }.joinToString("\n")
    }

    private fun computeAnatomicalWeight(line: String): Float {
        var w = 0f
        for (c in line) {
            w += when (c) {
                'س', 'ش', 'ص', 'ض', 'ط', 'ظ', 'ك', 'ف', 'ق' -> 1.35f
                'ب', 'ت', 'ث', 'ج', 'ح', 'خ', 'ع', 'غ', 'ل', 'م', 'ن', 'ه', 'ي', 'ى' -> 1.0f
                'ا', 'أ', 'إ', 'آ', 'ٱ', 'د', 'ذ', 'ر', 'ز', 'و', 'ؤ', 'ء' -> 0.60f
                ' ' -> 0.50f
                in '\u064B'..'\u065F' -> 0f
                else -> 0.85f
            }
        }
        return w
    }

    private fun findOpportunities(line: String): List<KashidaOpportunity> {
        val opps = ArrayList<KashidaOpportunity>()
        for (word in line.split(' ')) {
            val tokens = tokenizeWord(word)
            if (tokens.size < 2) continue
            for (idx in 0 until tokens.size - 1) {
                val currC = tokens[idx].char
                val nextC = tokens[idx + 1].char
                if (currC in DUAL_JOINING && (nextC in DUAL_JOINING || nextC in RIGHT_JOINING)) {
                    val p = getCalligraphicPriority(currC, nextC, idx == tokens.size - 2)
                    if (p > 0) opps.add(KashidaOpportunity(currC, nextC, p))
                }
            }
        }
        return opps
    }

    private fun distributeKashidas(line: String, totalKashidas: Int): String {
        val opps = findOpportunities(line)
        if (opps.isEmpty()) return line
        val countPerOpp = IntArray(opps.size)
        val sortedIndices = opps.indices.sortedByDescending { opps[it].priority }
        var remaining = totalKashidas
        var round = 0
        val maxPerOpp = max(8, (totalKashidas / opps.size) + 4)
        while (remaining > 0 && round < 30) {
            var allocated = 0
            for (idx in sortedIndices) {
                if (remaining <= 0) break
                if (countPerOpp[idx] < maxPerOpp) {
                    countPerOpp[idx]++
                    remaining--
                    allocated++
                }
            }
            if (allocated == 0) break
            round++
        }

        val words = line.split(' ')
        val resultWords = ArrayList<String>(words.size)
        var oppCounter = 0
        for (word in words) {
            val tokens = tokenizeWord(word)
            if (tokens.size < 2) {
                resultWords.add(word)
                continue
            }
            val sb = StringBuilder()
            for (i in tokens.indices) {
                sb.append(tokens[i].char)
                sb.append(tokens[i].suffix)
                if (i < tokens.size - 1 &&
                    oppCounter < opps.size &&
                    opps[oppCounter].baseChar == tokens[i].char &&
                    opps[oppCounter].nextChar == tokens[i + 1].char
                ) {
                    val kCount = countPerOpp[oppCounter]
                    if (kCount > 0) sb.append(TATWEEL.toString().repeat(kCount))
                    oppCounter++
                }
            }
            resultWords.add(sb.toString())
        }
        return resultWords.joinToString(" ")
    }
}
