package com.gridaveli.wordsearch.core

/** Row/column direction. Order matters only for display; codes are stable for saves. */
enum class Direction(val dr: Int, val dc: Int, val code: String) {
    E(0, 1, "E"), S(1, 0, "S"), SE(1, 1, "SE"), NE(-1, 1, "NE"),
    W(0, -1, "W"), N(-1, 0, "N"), NW(-1, -1, "NW"), SW(1, -1, "SW");

    val isDiagonal get() = dr != 0 && dc != 0
    val isBackward get() = dc < 0 || (dc == 0 && dr < 0)

    companion object {
        fun fromCode(code: String) = entries.first { it.code == code }
        fun fromDelta(dr: Int, dc: Int) = entries.firstOrNull { it.dr == dr && it.dc == dc }
    }
}

data class Cell(val row: Int, val col: Int)

data class Placement(val word: String, val start: Cell, val direction: Direction) {
    val length get() = word.length
    val end get() = Cell(start.row + direction.dr * (length - 1), start.col + direction.dc * (length - 1))
    fun cells(): List<Cell> = List(length) { i -> Cell(start.row + direction.dr * i, start.col + direction.dc * i) }
}

/**
 * A generated board. [letters] is row-major, size*size characters, every one a
 * normalized upper-case letter. [placements] are in word-list display order.
 */
data class Puzzle(
    val language: Language,
    val level: Int,
    val seed: Long,
    val size: Int,
    val letters: String,
    val placements: List<Placement>,
) {
    init {
        require(letters.length == size * size) { "letters length ${letters.length} != $size²" }
    }

    fun letterAt(r: Int, c: Int): Char = letters[r * size + c]
    fun letterAt(cell: Cell): Char = letterAt(cell.row, cell.col)
    fun inBounds(cell: Cell) = cell.row in 0 until size && cell.col in 0 until size
    val words: List<String> get() = placements.map { it.word }
}
