package com.gridaveli.wordsearch.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordBankAndGeneratorTest {

    @Test
    fun allSixteenLanguagesHaveBanks() {
        assertEquals(16, Language.entries.size)
        for (lang in Language.entries) {
            val bank = WordBank.load(lang)
            assertTrue("${lang.code}: only ${bank.words.size} words", bank.words.size >= 140)
            for (w in bank.words) assertEquals("${lang.code} '$w' not normalized", w, TextNormalizer.normalizeWord(w))
        }
    }

    @Test
    fun banksSupportEveryDifficulty() {
        for (lang in Language.entries) {
            val bank = WordBank.load(lang)
            for (size in PuzzleSpec.MIN_SIZE..PuzzleSpec.MAX_SIZE) {
                val spec = Difficulty.specForSize(size)
                val n = bank.wordsOfLength(spec.minWordLength..spec.maxWordLength).size
                assertTrue("${lang.code} size $size: $n candidates for ${spec.wordCount} words", n >= spec.wordCount * 3)
            }
        }
    }

    @Test
    fun generatesValidPuzzlesForAllLanguagesAndSizes() {
        for (lang in Language.entries) {
            val bank = WordBank.load(lang)
            for (size in PuzzleSpec.MIN_SIZE..PuzzleSpec.MAX_SIZE) {
                for (seed in 1L..3L) {
                    val spec = Difficulty.specForSize(size)
                    val p = PuzzleGenerator.generate(lang, 1, spec, bank, seed * 7919 + size)
                    assertEquals(size, p.size)
                    assertEquals(spec.wordCount, p.placements.size)
                    val problems = PuzzleValidator.validate(p, spec.directions)
                    assertTrue("${lang.code} $size×$size: $problems", problems.isEmpty())
                    val alphabet = bank.words.flatMap { it.toList() }.toSet()
                    assertTrue("${lang.code}: foreign filler letter", p.letters.all { it in alphabet })
                }
            }
        }
    }

    @Test
    fun levelProgressionFirst150LevelsAllLanguages() {
        for (lang in Language.entries) {
            for (level in 1..150) {
                val p = PuzzleGenerator.generateLevel(lang, level)
                val spec = Difficulty.specFor(level)
                assertEquals(spec.size, p.size)
                assertTrue("${lang.code} L$level", PuzzleValidator.validate(p, spec.directions).isEmpty())
            }
        }
    }

    @Test
    fun progressionIsGradual() {
        assertEquals(5, Difficulty.sizeFor(1)); assertEquals(5, Difficulty.sizeFor(3)); assertEquals(6, Difficulty.sizeFor(4))
        assertEquals(15, Difficulty.sizeFor(31)); assertEquals(15, Difficulty.sizeFor(500))
        assertEquals(4, Difficulty.wordCountFor(5)); assertEquals(18, Difficulty.wordCountFor(15))
        assertEquals(setOf(Direction.E, Direction.S), Difficulty.directionsFor(1))
        assertTrue(Difficulty.directionsFor(4).contains(Direction.SE))
        assertTrue(Difficulty.directionsFor(9).none { it.isBackward })
        assertTrue(Difficulty.directionsFor(10).contains(Direction.W))
        assertEquals(8, Difficulty.directionsFor(13).size)
        // Early levels really contain no diagonal or backward words.
        for (lang in Language.entries) for (level in 1..3) {
            val p = PuzzleGenerator.generateLevel(lang, level)
            assertTrue(p.placements.none { it.direction.isDiagonal || it.direction.isBackward })
        }
    }

    @Test
    fun generationIsReproducible() {
        for (lang in listOf(Language.ENGLISH, Language.RUSSIAN, Language.CZECH)) {
            val a = PuzzleGenerator.generateLevel(lang, 17)
            val b = PuzzleGenerator.generateLevel(lang, 17)
            assertEquals(a, b)
            assertNotEquals(a.letters, PuzzleGenerator.generateLevel(lang, 18).letters)
        }
        assertEquals(SeededRandom.seedFor(Language.ENGLISH, 5), SeededRandom.seedFor(Language.ENGLISH, 5))
        assertNotEquals(SeededRandom.seedFor(Language.ENGLISH, 5), SeededRandom.seedFor(Language.SPANISH, 5))
    }

    @Test
    fun accentedAndCyrillicWordsArePlacedIntact() {
        val checks = mapOf(
            Language.CZECH to "Ř", Language.SLOVAK to "Ô", Language.POLISH to "Ż", Language.RUSSIAN to "Ё",
            Language.UKRAINIAN to "Ї", Language.SWEDISH to "Å", Language.DANISH to "Ø", Language.FINNISH to "Ä",
            Language.FRENCH to "É", Language.SPANISH to "Ñ", Language.PORTUGUESE to "Ã", Language.GERMAN to "Ü",
            Language.DUTCH to "Ï", Language.ITALIAN to "À", Language.NORWEGIAN_BOKMAL to "Æ",
        )
        for ((lang, letter) in checks) {
            val bank = WordBank.load(lang)
            assertTrue("${lang.code} bank lacks $letter", bank.words.any { it.contains(letter) })
            var seen = false
            for (level in 1..60) {
                val p = PuzzleGenerator.generateLevel(lang, level, bank)
                for (pl in p.placements.filter { it.word.contains(letter) }) {
                    seen = true
                    val cells = pl.cells()
                    val st = GameState(p)
                    val forward = GameRules.select(st, cells)
                    val backward = GameRules.select(st, cells.reversed())
                    assertTrue(forward is SelectionOutcome.Found)
                    assertTrue(backward is SelectionOutcome.Found)
                }
            }
            assertTrue("${lang.code}: no word with $letter placed in 60 levels", seen)
        }
    }
}
