package com.gridaveli.wordsearch.core

/** Per-language progress. Each puzzle language keeps its own level and hint balance. */
data class LanguageProgress(
    val language: Language,
    /** The level the player is on (next to play, or currently playing). */
    val level: Int = 1,
    val hints: Int = STARTING_HINTS,
    val puzzlesCompleted: Int = 0,
    val score: Long = 0,
) {
    companion object {
        const val STARTING_HINTS = 3
        const val HINTS_PER_LEVEL = 1
        const val MAX_HINTS = 99
    }
}

enum class Achievement(val key: String) {
    FIRST_WORD("first_word"),
    FIRST_PUZZLE("first_puzzle"),
    FIVE_PUZZLES("five_puzzles"),
    TWENTY_FIVE_PUZZLES("twenty_five_puzzles"),
    FIFTY_PUZZLES("fifty_puzzles"),
    ONE_HUNDRED_PUZZLES("one_hundred_puzzles"),
    FIFTY_WORDS("fifty_words"),
    FIVE_HUNDRED_WORDS("five_hundred_words"),
    PUZZLE_WITHOUT_HINTS("puzzle_without_hints"),
    FIRST_15X15("first_15x15");

    fun isEarned(p: PlayerProfile): Boolean = when (this) {
        FIRST_WORD -> p.wordsFound >= 1
        FIRST_PUZZLE -> p.puzzlesCompleted >= 1
        FIVE_PUZZLES -> p.puzzlesCompleted >= 5
        TWENTY_FIVE_PUZZLES -> p.puzzlesCompleted >= 25
        FIFTY_PUZZLES -> p.puzzlesCompleted >= 50
        ONE_HUNDRED_PUZZLES -> p.puzzlesCompleted >= 100
        FIFTY_WORDS -> p.wordsFound >= 50
        FIVE_HUNDRED_WORDS -> p.wordsFound >= 500
        PUZZLE_WITHOUT_HINTS -> p.hintFreePuzzles >= 1
        FIRST_15X15 -> p.maxSizeCompleted >= 15
    }

    companion object {
        fun fromKey(k: String) = entries.firstOrNull { it.key == k }
    }
}

/**
 * Player-wide totals across all languages: drives achievements and the leaderboard.
 * [completedKeys] ("<lang>:<level>") makes completion idempotent, so the same level
 * can never award points or puzzle counts twice, even after a crash and replay.
 */
data class PlayerProfile(
    val wordsFound: Long = 0,
    val puzzlesCompleted: Int = 0,
    val hintFreePuzzles: Int = 0,
    val maxSizeCompleted: Int = 0,
    val totalScore: Long = 0,
    val completedKeys: Set<String> = emptySet(),
    val unlocked: Set<Achievement> = emptySet(),
    /** Achievements confirmed by Play Games; the rest are pending sync. */
    val syncedAchievements: Set<Achievement> = emptySet(),
    /** Highest total score confirmed submitted to the leaderboard. */
    val syncedScore: Long = 0,
) {
    val pendingAchievements get() = unlocked - syncedAchievements
    val scorePending get() = totalScore > syncedScore

    fun withEarnedAchievements(): PlayerProfile =
        copy(unlocked = unlocked + Achievement.entries.filter { it.isEarned(this) })

    fun recordWordFound(): PlayerProfile = copy(wordsFound = wordsFound + 1).withEarnedAchievements()

    /** Returns the updated profile and whether this completion counted (false if already counted). */
    fun recordCompletion(puzzle: Puzzle, hintsUsed: Int, points: Int): Pair<PlayerProfile, Boolean> {
        val key = completionKey(puzzle.language, puzzle.level)
        if (key in completedKeys) return this to false
        val next = copy(
            puzzlesCompleted = puzzlesCompleted + 1,
            hintFreePuzzles = hintFreePuzzles + if (hintsUsed == 0) 1 else 0,
            maxSizeCompleted = maxOf(maxSizeCompleted, puzzle.size),
            totalScore = totalScore + points,
            completedKeys = completedKeys + key,
        ).withEarnedAchievements()
        return next to true
    }

    companion object {
        fun completionKey(language: Language, level: Int) = "${language.code}:$level"
    }
}
