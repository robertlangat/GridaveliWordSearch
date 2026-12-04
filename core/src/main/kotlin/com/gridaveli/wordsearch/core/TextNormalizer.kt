package com.gridaveli.wordsearch.core

import java.text.Normalizer

/**
 * One normalization rule used everywhere: word banks, grid letters and player
 * selections all pass through [normalizeWord] so they compare with plain equality.
 *
 * Rule:
 *  1. Unicode NFC (so "e" + U+0301 becomes the single letter "é").
 *  2. Upper-case each letter with the locale-independent Unicode mapping.
 *     German ß becomes capital ẞ (U+1E9E) so it stays one grid cell.
 *  3. Every letter must be a single UTF-16 char that is a Unicode letter.
 *     Spaces, hyphens, apostrophes and digits make the word invalid.
 *
 * Accents are significant: É and E are different letters, exactly as they are
 * displayed in the grid. Cyrillic is handled the same way (ё ≠ е, ї ≠ і).
 */
object TextNormalizer {
    private const val CAPITAL_SHARP_S = 'ẞ'

    /** Returns the normalized upper-case word, or null if it cannot be a grid word. */
    fun normalizeWord(raw: String): String? {
        val nfc = Normalizer.normalize(raw.trim(), Normalizer.Form.NFC)
        if (nfc.isEmpty()) return null
        val sb = StringBuilder(nfc.length)
        for (ch in nfc) {
            if (Character.isSurrogate(ch)) return null
            val type = Character.getType(ch)
            // Combining marks left after NFC have no precomposed form: reject.
            if (type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.COMBINING_SPACING_MARK.toInt() ||
                type == Character.ENCLOSING_MARK.toInt()
            ) return null
            if (!Character.isLetter(ch)) return null
            sb.append(upper(ch))
        }
        return sb.toString()
    }

    fun upper(ch: Char): Char = when (ch) {
        'ß' -> CAPITAL_SHARP_S
        else -> {
            val u = ch.uppercaseChar()
            // uppercaseChar never expands; guard against title-case-only letters.
            if (Character.isLetter(u)) u else ch
        }
    }
}
