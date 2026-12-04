package com.gridaveli.wordsearch.core

/**
 * A curated word list for one language, loaded from
 * `gridaveli/wordbanks/<code>.txt` on the classpath.
 *
 * File format: UTF-8, words separated by whitespace (any number per line); blank
 * lines and lines starting with '#' are ignored. Every word is passed through [TextNormalizer]; invalid entries
 * fail loading so a bad edit is caught by the unit tests.
 */
class WordBank(val language: Language, val words: List<String>) {

    /** Letter frequencies across the bank, used for natural-looking filler letters. */
    val letterWeights: List<Pair<Char, Int>> by lazy {
        val counts = HashMap<Char, Int>()
        for (w in words) for (ch in w) counts[ch] = (counts[ch] ?: 0) + 1
        counts.entries.sortedBy { it.key }.map { it.key to it.value }
    }

    fun wordsOfLength(range: IntRange) = words.filter { it.length in range }

    companion object {
        private val cache = HashMap<Language, WordBank>()

        fun resourcePath(language: Language) = "/gridaveli/wordbanks/${language.code}.txt"

        @Synchronized
        fun load(language: Language): WordBank = cache.getOrPut(language) {
            val stream = WordBank::class.java.getResourceAsStream(resourcePath(language))
                ?: error("Missing word bank ${resourcePath(language)}")
            val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parse(language, text)
        }

        fun parse(language: Language, text: String): WordBank {
            val seen = LinkedHashSet<String>()
            text.lineSequence().forEachIndexed { i, line ->
                val t = line.trim()
                if (t.isEmpty() || t.startsWith("#")) return@forEachIndexed
                for (token in t.split(Regex("\\s+"))) {
                    val w = TextNormalizer.normalizeWord(token)
                        ?: throw IllegalArgumentException("${language.code}.txt line ${i + 1}: invalid word '$token'")
                    seen += w
                }
            }
            return WordBank(language, seen.toList())
        }
    }
}
