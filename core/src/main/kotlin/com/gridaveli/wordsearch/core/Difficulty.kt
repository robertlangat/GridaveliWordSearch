package com.gridaveli.wordsearch.core

/** Board parameters for one puzzle. */
data class PuzzleSpec(
    val size: Int,
    val wordCount: Int,
    val directions: Set<Direction>,
    val minWordLength: Int,
    val maxWordLength: Int,
) {
    init {
        require(size in MIN_SIZE..MAX_SIZE)
        require(wordCount >= 1)
        require(directions.isNotEmpty())
        require(minWordLength in 2..maxWordLength && maxWordLength <= size)
    }

    companion object {
        const val MIN_SIZE = 5
        const val MAX_SIZE = 15
    }
}

/**
 * Progression (documented in README):
 *  - Size grows by one every 3 levels: levels 1–3 are 5×5, level 31+ is 15×15.
 *  - Word count grows with size: 4 words at 5×5 up to 18 at 15×15.
 *  - Directions unlock gradually:
 *      levels 1–3   → left-to-right and top-to-bottom only
 *      levels 4–6   → + diagonal down-right
 *      levels 7–9   → + diagonal up-right
 *      levels 10–12 → + backwards (right-to-left, bottom-to-top)
 *      level 13+    → all 8 directions
 */
object Difficulty {
    fun sizeFor(level: Int): Int = (PuzzleSpec.MIN_SIZE + (level.coerceAtLeast(1) - 1) / 3).coerceAtMost(PuzzleSpec.MAX_SIZE)

    fun wordCountFor(size: Int): Int = 4 + (size - 5) * 14 / 10

    fun directionsFor(level: Int): Set<Direction> {
        val d = linkedSetOf(Direction.E, Direction.S)
        if (level >= 4) d += Direction.SE
        if (level >= 7) d += Direction.NE
        if (level >= 10) { d += Direction.W; d += Direction.N }
        if (level >= 13) { d += Direction.NW; d += Direction.SW }
        return d
    }

    fun specFor(level: Int): PuzzleSpec = specForSize(sizeFor(level), directionsFor(level))

    fun specForSize(size: Int, directions: Set<Direction> = Direction.entries.toSet()): PuzzleSpec =
        PuzzleSpec(
            size = size,
            wordCount = wordCountFor(size),
            directions = directions,
            minWordLength = if (size >= 10) 4 else 3,
            maxWordLength = minOf(size, 12),
        )
}
