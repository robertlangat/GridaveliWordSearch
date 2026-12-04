package com.gridaveli.wordsearch.games

import android.content.Context
import com.gridaveli.wordsearch.R
import com.gridaveli.wordsearch.core.Achievement

/**
 * Play Games IDs come from res/values/games-ids.xml (replace it with the file
 * exported from Play Console). Placeholders mean "not configured": the app then
 * skips all Play Games calls and runs fully offline.
 */
class GamesConfig(context: Context) {
    private val res = context.resources

    val projectId: String = res.getString(R.string.game_services_project_id)
    val leaderboardId: String = res.getString(R.string.leaderboard_total_score)

    private val achievementIds: Map<Achievement, String> = mapOf(
        Achievement.FIRST_WORD to R.string.achievement_first_word,
        Achievement.FIRST_PUZZLE to R.string.achievement_first_puzzle,
        Achievement.FIVE_PUZZLES to R.string.achievement_five_puzzles,
        Achievement.TWENTY_FIVE_PUZZLES to R.string.achievement_twenty_five_puzzles,
        Achievement.FIFTY_PUZZLES to R.string.achievement_fifty_puzzles,
        Achievement.ONE_HUNDRED_PUZZLES to R.string.achievement_one_hundred_puzzles,
        Achievement.FIFTY_WORDS to R.string.achievement_fifty_words_found,
        Achievement.FIVE_HUNDRED_WORDS to R.string.achievement_five_hundred_words_found,
        Achievement.PUZZLE_WITHOUT_HINTS to R.string.achievement_puzzle_without_hints,
        Achievement.FIRST_15X15 to R.string.achievement_first_15x15_puzzle,
    ).mapValues { res.getString(it.value) }

    fun achievementId(a: Achievement): String? = achievementIds[a]?.takeIf { isRealId(it) }

    val isConfigured: Boolean =
        projectId.isNotBlank() && projectId.all { it.isDigit() } && projectId.any { it != '0' } && isRealId(leaderboardId)

    /** Which IDs are still placeholders, for the in-app configuration notice and logs. */
    val missing: List<String> = buildList {
        if (!(projectId.all { it.isDigit() } && projectId.any { it != '0' })) add("game_services_project_id")
        if (!isRealId(leaderboardId)) add("leaderboard_total_score")
        achievementIds.filterValues { !isRealId(it) }.keys.forEach { add("achievement_${it.key}") }
    }

    private fun isRealId(id: String) = id.isNotBlank() && !id.startsWith("REPLACE")
}
