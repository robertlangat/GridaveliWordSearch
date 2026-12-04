package com.gridaveli.wordsearch.core

/**
 * Seeded puzzle generator. Same (language, spec, word bank, seed) → identical puzzle.
 *
 * Guarantees (checked by [PuzzleValidator] before returning):
 *  - every listed word lies on the board in a straight line in an allowed direction;
 *  - words may overlap only where their letters agree;
 *  - no listed word is a substring of another listed word (or of its reverse),
 *    so finding one word can never be confused with part of another;
 *  - every listed word occurs exactly once on the board, in any of the 8 directions.
 *    Filler letters that accidentally spell a listed word a second time are re-rolled.
 */
object PuzzleGenerator {
    const val EMPTY = '\u0000'
    private const val MAX_ATTEMPTS = 400
    private const val MAX_REFILLS = 40

    class GenerationException(msg: String) : RuntimeException(msg)

    fun generateLevel(language: Language, level: Int, bank: WordBank = WordBank.load(language)): Puzzle =
        generate(language, level, Difficulty.specFor(level), bank, SeededRandom.seedFor(language, level))

    fun generate(language: Language, level: Int, spec: PuzzleSpec, bank: WordBank, seed: Long): Puzzle {
        val rng = SeededRandom(seed)
        val candidates = bank.wordsOfLength(spec.minWordLength..spec.maxWordLength).toMutableList()
        if (candidates.size < spec.wordCount) {
            throw GenerationException("${language.code}: only ${candidates.size} words for spec $spec")
        }
        val dirs = Direction.entries.filter { it in spec.directions } // stable order
        repeat(MAX_ATTEMPTS) {
            val result = attempt(language, level, spec, bank, seed, rng, candidates, dirs)
            if (result != null) return result
        }
        throw GenerationException("${language.code}: could not build puzzle for $spec seed=$seed")
    }

    private fun attempt(
        language: Language, level: Int, spec: PuzzleSpec, bank: WordBank, seed: Long,
        rng: SeededRandom, candidates: List<String>, dirs: List<Direction>,
    ): Puzzle? {
        val n = spec.size
        val pool = candidates.toMutableList()
        rng.shuffle(pool)
        val grid = CharArray(n * n) { EMPTY }
        val placed = ArrayList<Placement>()
        val chosen = ArrayList<String>()

        // Prefer longer words first on big boards so they fit, but keep variety.
        for (word in pool) {
            if (chosen.size == spec.wordCount) break
            if (chosen.any { conflicts(it, word) }) continue
            val p = place(word, grid, n, dirs, rng) ?: continue
            for ((i, cell) in p.cells().withIndex()) grid[cell.row * n + cell.col] = word[i]
            placed += p
            chosen += word
        }
        if (placed.size < spec.wordCount) return null

        val weights = bank.letterWeights
        val total = weights.sumOf { it.second }
        repeat(MAX_REFILLS) {
            val board = grid.copyOf()
            for (i in board.indices) if (board[i] == EMPTY) board[i] = weightedLetter(weights, total, rng)
            val letters = String(board)
            if (placed.all { countOccurrences(letters, n, it.word) == 1 }) {
                // Display order: alphabetical, so the list doesn't hint at placement order.
                val ordered = placed.sortedWith(compareBy<Placement> { it.word }.thenBy { it.start.row })
                val puzzle = Puzzle(language, level, seed, n, letters, ordered)
                val problems = PuzzleValidator.validate(puzzle, spec.directions)
                if (problems.isEmpty()) return puzzle
            }
        }
        return null
    }

    /** True if one word contains the other forwards or backwards (incl. equal). */
    fun conflicts(a: String, b: String): Boolean {
        val (s, l) = if (a.length <= b.length) a to b else b to a
        return l.contains(s) || l.contains(s.reversed())
    }

    private fun place(word: String, grid: CharArray, n: Int, dirs: List<Direction>, rng: SeededRandom): Placement? {
        val options = ArrayList<Placement>()
        var overlapOptions = ArrayList<Placement>()
        for (d in dirs) for (r in 0 until n) for (c in 0 until n) {
            val endR = r + d.dr * (word.length - 1)
            val endC = c + d.dc * (word.length - 1)
            if (endR !in 0 until n || endC !in 0 until n) continue
            var ok = true
            var overlaps = 0
            for (i in word.indices) {
                val g = grid[(r + d.dr * i) * n + (c + d.dc * i)]
                if (g == EMPTY) continue
                if (g != word[i]) { ok = false; break }
                overlaps++
            }
            if (!ok) continue
            // A word lying entirely on top of others would be invisible as a separate find.
            if (overlaps == word.length) continue
            val p = Placement(word, Cell(r, c), d)
            if (overlaps > 0) overlapOptions.add(p) else options.add(p)
        }
        // Use an overlap a third of the time when one exists: makes boards denser.
        if (overlapOptions.isNotEmpty() && (options.isEmpty() || rng.nextInt(3) == 0)) {
            return overlapOptions[rng.nextInt(overlapOptions.size)]
        }
        if (options.isEmpty()) return null
        return options[rng.nextInt(options.size)]
    }

    private fun weightedLetter(weights: List<Pair<Char, Int>>, total: Int, rng: SeededRandom): Char {
        var x = rng.nextInt(total)
        for ((ch, w) in weights) {
            if (x < w) return ch
            x -= w
        }
        return weights.last().first
    }

    /**
     * Number of distinct straight-line occurrences of [word] on the board, any of the
     * 8 directions. A palindrome read both ways over the same cells counts once.
     */
    fun countOccurrences(letters: String, n: Int, word: String): Int {
        val seen = HashSet<Long>()
        for (d in Direction.entries) for (r in 0 until n) for (c in 0 until n) {
            val endR = r + d.dr * (word.length - 1)
            val endC = c + d.dc * (word.length - 1)
            if (endR !in 0 until n || endC !in 0 until n) continue
            var ok = true
            for (i in word.indices) {
                if (letters[(r + d.dr * i) * n + (c + d.dc * i)] != word[i]) { ok = false; break }
            }
            if (ok) {
                val a = r * n + c
                val b = endR * n + endC
                seen += minOf(a, b).toLong() * 100_000 + maxOf(a, b)
            }
        }
        return seen.size
    }
}

object PuzzleValidator {
    /** Returns a list of human-readable problems; empty means the puzzle is valid. */
    fun validate(p: Puzzle, allowed: Set<Direction> = Direction.entries.toSet()): List<String> {
        val problems = ArrayList<String>()
        if (p.size !in PuzzleSpec.MIN_SIZE..PuzzleSpec.MAX_SIZE) problems += "size ${p.size} out of range"
        for ((i, ch) in p.letters.withIndex()) {
            if (TextNormalizer.normalizeWord(ch.toString()) != ch.toString()) problems += "cell $i '$ch' not a normalized letter"
        }
        val words = p.words
        if (words.toSet().size != words.size) problems += "duplicate words in list"
        for (i in words.indices) for (j in i + 1 until words.size) {
            if (PuzzleGenerator.conflicts(words[i], words[j])) problems += "'${words[i]}' and '${words[j]}' contain each other"
        }
        for (pl in p.placements) {
            if (pl.word.length < 2) problems += "'${pl.word}' too short"
            if (pl.direction !in allowed) problems += "'${pl.word}' uses disallowed ${pl.direction}"
            if (!p.inBounds(pl.start) || !p.inBounds(pl.end)) { problems += "'${pl.word}' out of bounds"; continue }
            val read = pl.cells().map { p.letterAt(it) }.joinToString("")
            if (read != pl.word) problems += "'${pl.word}' reads '$read' on board"
            // Selectable: the straight segment between its ends must match via the selection rules.
            val sel = Selection.cellsBetween(pl.start, pl.end)
            if (sel != pl.cells()) problems += "'${pl.word}' not selectable as a straight line"
            val occ = PuzzleGenerator.countOccurrences(p.letters, p.size, pl.word)
            if (occ != 1) problems += "'${pl.word}' occurs $occ times"
        }
        return problems
    }
}
