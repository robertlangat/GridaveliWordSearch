package com.gridaveli.wordsearch.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.text.Normalizer

class GameplayTest {

    /**
     * Hand-built 5×5 board (not generator output, so uniqueness is not required):
     *   C A T S X
     *   O W L E Z
     *   W Q R A Y
     *   É E L K V
     *   Ü N Ö Q P
     */
    private fun board(): Puzzle {
        val rows = listOf("CATSX", "OWLEZ", "WQRAY", "ÉELKV", "ÜNÖQP")
        val placements = listOf(
            Placement("CAT", Cell(0, 0), Direction.E),
            Placement("COW", Cell(0, 0), Direction.S),        // overlaps CAT at C
            Placement("SEA", Cell(0, 3), Direction.S),        // vertical
            Placement("ÉEL", Cell(3, 0), Direction.E),        // accented first letter
            Placement("OWL", Cell(1, 0), Direction.E),        // overlaps COW at O
            Placement("ÖL", Cell(4, 2), Direction.N),         // backward (bottom-to-top), accented
            Placement("WRK", Cell(1, 1), Direction.SE),       // diagonal: W(1,1) R(2,2) K(3,3)
        )
        return Puzzle(Language.GERMAN, 1, 0L, 5, rows.joinToString(""), placements)
    }

    @Test
    fun boardSanity() {
        val p = board()
        for (pl in p.placements) assertEquals(pl.word, Selection.read(p, pl.cells()))
    }

    @Test
    fun selectsHorizontalVerticalDiagonalAndBackward() {
        val p = board()
        var s = GameState(p)
        for (pl in p.placements) {
            val out = GameRules.select(s, pl.cells())
            assertTrue("${pl.word} $out", out is SelectionOutcome.Found)
            s = (out as SelectionOutcome.Found).state
        }
        assertTrue(s.isComplete)
        assertTrue(s.pointsAwarded > 0)
    }

    @Test
    fun selectsFromEitherEnd() {
        val p = board()
        for (pl in p.placements) {
            val out = GameRules.select(GameState(p), pl.cells().reversed())
            assertTrue("reverse ${pl.word}", out is SelectionOutcome.Found)
        }
    }

    @Test
    fun overlappingWordsAreBothFindable() {
        val p = board()
        val cat = GameRules.select(GameState(p), p.placements[0].cells()) as SelectionOutcome.Found
        val cow = GameRules.select(cat.state, p.placements[1].cells())
        assertTrue(cow is SelectionOutcome.Found)
        assertEquals(1, (cow as SelectionOutcome.Found).wordIndex)
    }

    @Test
    fun alreadyFoundAndNoMatch() {
        val p = board()
        val s = (GameRules.select(GameState(p), p.placements[0].cells()) as SelectionOutcome.Found).state
        assertTrue(GameRules.select(s, p.placements[0].cells().reversed()) is SelectionOutcome.AlreadyFound)
        assertTrue(GameRules.select(s, listOf(Cell(4, 4), Cell(4, 3))) is SelectionOutcome.NoMatch)
        assertTrue(GameRules.select(s, listOf(Cell(0, 0))) is SelectionOutcome.NoMatch)
    }

    @Test
    fun accentsAreSignificantAndNormalized() {
        // NFD input normalizes to the same NFC letter.
        val nfd = Normalizer.normalize("café", Normalizer.Form.NFD)
        assertEquals("CAFÉ", TextNormalizer.normalizeWord(nfd))
        assertEquals("STRAẞE", TextNormalizer.normalizeWord("straße"))
        assertEquals("ЁЖИК", TextNormalizer.normalizeWord("ёжик"))
        assertEquals("ЇЖАҐ", TextNormalizer.normalizeWord("їжаґ"))
        assertEquals("ŘEKA", TextNormalizer.normalizeWord("řeka"))
        assertNull(TextNormalizer.normalizeWord("м'ясо"))
        assertNull(TextNormalizer.normalizeWord("arc-en-ciel"))
        assertNull(TextNormalizer.normalizeWord("two words"))
        assertFalse(TextNormalizer.normalizeWord("CAFE") == TextNormalizer.normalizeWord("CAFÉ"))
        // On the board, "ÉEL" is found only with the accented É cell; "EL" alone is not a word.
        val p = board()
        assertTrue(GameRules.select(GameState(p), listOf(Cell(3, 1), Cell(3, 2))) is SelectionOutcome.NoMatch)
        assertTrue(GameRules.select(GameState(p), listOf(Cell(3, 0), Cell(3, 1), Cell(3, 2))) is SelectionOutcome.Found)
    }

    @Test
    fun snapProducesStraightLinesWithinBounds() {
        val n = 5
        assertEquals(listOf(Cell(0, 0), Cell(0, 1), Cell(0, 2)), Selection.snap(Cell(0, 0), 0.5f, 2.6f, n))
        assertEquals(listOf(Cell(0, 0), Cell(1, 1), Cell(2, 2)), Selection.snap(Cell(0, 0), 2.4f, 2.6f, n))
        assertEquals(listOf(Cell(2, 2), Cell(1, 2), Cell(0, 2)), Selection.snap(Cell(2, 2), 0.4f, 2.6f, n))
        assertEquals(listOf(Cell(4, 0), Cell(3, 1), Cell(2, 2)), Selection.snap(Cell(4, 0), 2.5f, 2.5f, n))
        // Dragging far off the board clamps to the edge.
        assertEquals(5, Selection.snap(Cell(0, 0), 0.5f, 40f, n).size)
        assertEquals(listOf(Cell(3, 3)), Selection.snap(Cell(3, 3), 3.6f, 3.4f, n))
        assertNull(Selection.cellsBetween(Cell(0, 0), Cell(1, 2)))
    }

    @Test
    fun letterTrailHints() {
        val p = board()
        var s = GameState(p)
        val h1 = GameRules.requestHint(s, 2) as HintOutcome.Shown
        assertEquals(1, h1.stage); assertEquals(0, h1.wordIndex); assertEquals(1, h1.cost)
        s = h1.state
        val h2 = GameRules.requestHint(s, 1) as HintOutcome.Shown
        assertEquals(2, h2.stage); assertEquals(0, h2.wordIndex)
        s = h2.state
        assertEquals(2, s.hintsUsed)
        assertTrue(GameRules.requestHint(s, 0) is HintOutcome.NoHintsLeft)
        // Finding the hinted word moves the trail to the next word.
        s = (GameRules.select(s, p.placements[0].cells()) as SelectionOutcome.Found).state
        val h3 = GameRules.requestHint(s, 5) as HintOutcome.Shown
        assertEquals(1, h3.wordIndex); assertEquals(1, h3.stage)
        // Hints reduce the score multiplier.
        assertEquals(150, Scoring.multiplierPercent(0))
        assertEquals(70, Scoring.multiplierPercent(2))
        assertEquals(50, Scoring.multiplierPercent(10))
    }

    @Test
    fun hintReplayIsFreeWhenEveryWordHasBothStages() {
        val p = board()
        var s = GameState(p)
        repeat(p.placements.size * 2) { s = (GameRules.requestHint(s, 99) as HintOutcome.Shown).state }
        val replay = GameRules.requestHint(s, 0) as HintOutcome.Shown
        assertEquals(0, replay.cost)
        assertEquals(p.placements.size * 2, s.hintsUsed)
    }

    @Test
    fun exactRestoreAfterProcessRestart() {
        for (lang in listOf(Language.UKRAINIAN, Language.FRENCH, Language.SLOVAK)) {
            val p = PuzzleGenerator.generateLevel(lang, 34) // 15×15, all directions
            var s = GameState(p)
            s = (GameRules.requestHint(s, 3) as HintOutcome.Shown).state
            s = (GameRules.select(s, p.placements[3].cells().reversed()) as SelectionOutcome.Found).state
            s = (GameRules.select(s, p.placements[5].cells()) as SelectionOutcome.Found).state
            // Simulate the process dying: write to disk, drop everything, read back cold.
            val f = File.createTempFile("gridaveli", ".json")
            f.writeText(SaveCodec.encodeGame(s), Charsets.UTF_8)
            val restored = SaveCodec.decodeGame(f.readText(Charsets.UTF_8))
            f.delete()
            assertEquals(s, restored)
            assertTrue(PuzzleValidator.validate(restored.puzzle).isEmpty())
        }
    }

    @Test
    fun profileAndProgressRoundTrip() {
        val prog = LanguageProgress(Language.NORWEGIAN_BOKMAL, level = 12, hints = 7, puzzlesCompleted = 11, score = 4321)
        assertEquals(prog, SaveCodec.decodeProgress(SaveCodec.encodeProgress(prog)))
        val prof = PlayerProfile(
            wordsFound = 77, puzzlesCompleted = 6, hintFreePuzzles = 2, maxSizeCompleted = 9, totalScore = 999,
            completedKeys = setOf("en:1", "ru:2"), unlocked = setOf(Achievement.FIRST_WORD),
            syncedAchievements = setOf(Achievement.FIRST_WORD), syncedScore = 500,
        )
        assertEquals(prof, SaveCodec.decodeProfile(SaveCodec.encodeProfile(prof)))
        assertEquals(mapOf("a" to listOf(1L, "ё\"\\\n", true, null)), Json.parse(Json.write(mapOf("a" to listOf(1, "ё\"\\\n", true, null)))))
    }

    @Test
    fun completionCountsOnceAndUnlocksAchievements() {
        val p = PuzzleGenerator.generateLevel(Language.ENGLISH, 31)
        assertEquals(15, p.size)
        var prof = PlayerProfile().recordWordFound()
        assertTrue(Achievement.FIRST_WORD in prof.unlocked)
        val (afterFirst, counted) = prof.recordCompletion(p, 0, 100)
        assertTrue(counted)
        val (again, countedAgain) = afterFirst.recordCompletion(p, 0, 100)
        assertFalse(countedAgain)
        assertEquals(afterFirst, again)
        prof = afterFirst
        assertEquals(100L, prof.totalScore)
        assertTrue(Achievement.FIRST_PUZZLE in prof.unlocked)
        assertTrue(Achievement.PUZZLE_WITHOUT_HINTS in prof.unlocked)
        assertTrue(Achievement.FIRST_15X15 in prof.unlocked)
        assertFalse(Achievement.FIVE_PUZZLES in prof.unlocked)
        // Same level in another language is a separate completion.
        val es = PuzzleGenerator.generateLevel(Language.SPANISH, 31)
        assertTrue(prof.recordCompletion(es, 1, 10).second)
        // Thresholds
        val big = PlayerProfile(wordsFound = 500, puzzlesCompleted = 100).withEarnedAchievements()
        assertEquals(
            setOf(
                Achievement.FIRST_WORD, Achievement.FIRST_PUZZLE, Achievement.FIVE_PUZZLES, Achievement.TWENTY_FIVE_PUZZLES,
                Achievement.FIFTY_PUZZLES, Achievement.ONE_HUNDRED_PUZZLES, Achievement.FIFTY_WORDS, Achievement.FIVE_HUNDRED_WORDS,
            ),
            big.unlocked,
        )
        assertEquals(10, Achievement.entries.size)
    }

    @Test
    fun duplicateOccurrencesAreDetected() {
        // "ABA" appears twice in row "ABABA"; palindrome over the same cells counts once.
        val letters = "ABABAXXXXXXXXXXXXXXXXXXXX"
        assertEquals(2, PuzzleGenerator.countOccurrences(letters, 5, "ABA"))
        assertEquals(1, PuzzleGenerator.countOccurrences("ABCDE" + "X".repeat(20), 5, "ABC"))
        assertTrue(PuzzleGenerator.conflicts("CAT", "CATS"))
        assertTrue(PuzzleGenerator.conflicts("TAC", "CATS"))
        assertFalse(PuzzleGenerator.conflicts("DOG", "CATS"))
    }
}
