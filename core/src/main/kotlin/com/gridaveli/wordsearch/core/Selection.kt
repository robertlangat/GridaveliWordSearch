package com.gridaveli.wordsearch.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

/** Straight-line selection geometry and matching. */
object Selection {

    /**
     * Snap a drag to a straight line. [start] is the cell where the finger went down;
     * ([endRow], [endCol]) is the current finger position in fractional cell units
     * (cell centres are at r+0.5, c+0.5). The result never leaves the board.
     */
    fun snap(start: Cell, endRow: Float, endCol: Float, size: Int): List<Cell> {
        val dy = endRow - (start.row + 0.5f)
        val dx = endCol - (start.col + 0.5f)
        if (abs(dx) < 0.5f && abs(dy) < 0.5f) return listOf(start)
        // 8 sectors of 45°, centred on each direction.
        val angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) // 0 = east, 90 = south
        val sector = (((angle + 360.0 + 22.5) % 360.0) / 45.0).toInt()
        val dir = when (sector) {
            0 -> Direction.E; 1 -> Direction.SE; 2 -> Direction.S; 3 -> Direction.SW
            4 -> Direction.W; 5 -> Direction.NW; 6 -> Direction.N; else -> Direction.NE
        }
        val steps = when {
            dir.dr == 0 -> abs(dx)
            dir.dc == 0 -> abs(dy)
            else -> (abs(dx) + abs(dy)) / 2f
        }.roundToInt()
        var len = steps
        while (len > 0) {
            val r = start.row + dir.dr * len
            val c = start.col + dir.dc * len
            if (r in 0 until size && c in 0 until size) break
            len--
        }
        return List(len + 1) { i -> Cell(start.row + dir.dr * i, start.col + dir.dc * i) }
    }

    /** Cells from [a] to [b] inclusive if they lie on one of the 8 lines, else null. */
    fun cellsBetween(a: Cell, b: Cell): List<Cell>? {
        val dr = b.row - a.row
        val dc = b.col - a.col
        if (dr == 0 && dc == 0) return listOf(a)
        if (dr != 0 && dc != 0 && abs(dr) != abs(dc)) return null
        val steps = maxOf(abs(dr), abs(dc))
        val sr = Integer.signum(dr)
        val sc = Integer.signum(dc)
        return List(steps + 1) { i -> Cell(a.row + sr * i, a.col + sc * i) }
    }

    fun read(puzzle: Puzzle, cells: List<Cell>): String = cells.joinToString("") { puzzle.letterAt(it).toString() }

    /**
     * Which word (index into puzzle.placements) does this selection spell?
     * Matches forwards or backwards, so a word can be selected from either end.
     *
     * Consistent rule for duplicates: any straight-line occurrence of a listed word counts.
     * The generator makes each word occur exactly once, so in practice the selection
     * is always the placed occurrence; the rule just keeps behaviour well defined.
     */
    fun match(puzzle: Puzzle, cells: List<Cell>): Int? {
        if (cells.size < 2) return null
        val text = read(puzzle, cells)
        val rev = text.reversed()
        val idx = puzzle.placements.indexOfFirst { it.word == text || it.word == rev }
        return idx.takeIf { it >= 0 }
    }
}
