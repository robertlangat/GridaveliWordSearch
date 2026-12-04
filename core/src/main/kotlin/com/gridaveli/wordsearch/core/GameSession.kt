package com.gridaveli.wordsearch.core

/**
 * The full state of one puzzle in progress. Immutable; every action returns a new state.
 * This is exactly what is auto-saved, so restoring it restores the exact puzzle.
 *
 * @property found word index → the cells the player selected for it.
 * @property hintStages word index → Letter Trail stage reached (1 = start cell, 2 = direction).
 */
data class GameState(
    val puzzle: Puzzle,
    val found: Map<Int, List<Cell>> = emptyMap(),
    val hintStages: Map<Int, Int> = emptyMap(),
    val hintsUsed: Int = 0,
    /** Points awarded when completed; 0 until then. */
    val pointsAwarded: Int = 0,
) {
    val isComplete get() = found.size == puzzle.placements.size
    fun isFound(index: Int) = index in found
}

sealed interface SelectionOutcome {
    data class Found(val state: GameState, val wordIndex: Int, val completedPuzzle: Boolean) : SelectionOutcome
    data class AlreadyFound(val wordIndex: Int) : SelectionOutcome
    data object NoMatch : SelectionOutcome
}

/** Letter Trail hint result. */
sealed interface HintOutcome {
    /** [stage] 1 = flash the start cell, 2 = flash the direction. [cost] is 0 for a free replay. */
    data class Shown(val state: GameState, val wordIndex: Int, val stage: Int, val cost: Int) : HintOutcome
    data object NoHintsLeft : HintOutcome
    data object NothingToHint : HintOutcome
}

object GameRules {
    fun select(state: GameState, cells: List<Cell>): SelectionOutcome {
        val p = state.puzzle
        if (cells.size < 2 || cells.any { !p.inBounds(it) }) return SelectionOutcome.NoMatch
        val text = Selection.read(p, cells)
        val rev = text.reversed()
        val matches = p.placements.indices.filter { p.placements[it].word == text || p.placements[it].word == rev }
        val unfound = matches.firstOrNull { !state.isFound(it) }
        if (unfound == null) {
            return matches.firstOrNull()?.let { SelectionOutcome.AlreadyFound(it) } ?: SelectionOutcome.NoMatch
        }
        val next = state.copy(found = state.found + (unfound to cells))
        return if (next.isComplete) {
            val points = Scoring.levelPoints(p, next.hintsUsed)
            SelectionOutcome.Found(next.copy(pointsAwarded = points), unfound, true)
        } else {
            SelectionOutcome.Found(next, unfound, false)
        }
    }

    /**
     * Letter Trail:
     *  - If an unfound word has had its first hint (start cell), the next hint shows its direction.
     *  - Otherwise the first unfound word (list order) without a hint gets its start cell shown.
     *  - If every unfound word already has both hints, the trail for the first one replays free.
     * Each new stage costs one hint and is counted in [GameState.hintsUsed].
     */
    fun requestHint(state: GameState, hintsAvailable: Int): HintOutcome {
        if (state.isComplete) return HintOutcome.NothingToHint
        val unfound = state.puzzle.placements.indices.filter { !state.isFound(it) }
        val stageOf = { i: Int -> state.hintStages[i] ?: 0 }
        val target = unfound.firstOrNull { stageOf(it) == 1 } ?: unfound.firstOrNull { stageOf(it) == 0 }
        if (target == null) {
            val replay = unfound.first()
            return HintOutcome.Shown(state, replay, 2, 0)
        }
        if (hintsAvailable <= 0) return HintOutcome.NoHintsLeft
        val stage = stageOf(target) + 1
        val next = state.copy(hintStages = state.hintStages + (target to stage), hintsUsed = state.hintsUsed + 1)
        return HintOutcome.Shown(next, target, stage, 1)
    }
}

/**
 * Scoring rule (identical on every device, no time component):
 *   base       = 10 × (total letters of all listed words)
 *   multiplier = 150% with no hints,
 *                otherwise max(50%, 100% − 15% × hints used)
 *   points     = base × multiplier, rounded down
 * A (language, level) pair can award points only once — see [PlayerProfile.recordCompletion].
 */
object Scoring {
    fun multiplierPercent(hintsUsed: Int): Int = if (hintsUsed == 0) 150 else maxOf(50, 100 - 15 * hintsUsed)
    fun levelPoints(puzzle: Puzzle, hintsUsed: Int): Int {
        val base = 10 * puzzle.placements.sumOf { it.word.length }
        return base * multiplierPercent(hintsUsed) / 100
    }
}
