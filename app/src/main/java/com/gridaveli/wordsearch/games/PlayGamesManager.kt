package com.gridaveli.wordsearch.games

import android.app.Activity
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.games.PlayGames
import com.google.android.gms.games.leaderboard.LeaderboardVariant
import com.gridaveli.wordsearch.core.Achievement
import com.gridaveli.wordsearch.core.PlayerProfile

/**
 * Thin wrapper over Play Games Services v2. All calls are optional: when the build
 * is not configured or the player is not signed in, every method is a no-op and the
 * game continues offline. Scores and achievements earned offline stay in the local
 * [PlayerProfile] as "pending" and are pushed by [sync] after sign-in.
 */
class PlayGamesManager(private val activity: Activity, val config: GamesConfig) {

    var signedIn by mutableStateOf(false)
        private set
    var playerName by mutableStateOf<String?>(null)
        private set
    var lastError by mutableStateOf<String?>(null)
        private set

    val configured get() = config.isConfigured

    /** Silent check on start/resume (v2 signs in automatically when it can). */
    fun refreshSignIn(onSignedIn: () -> Unit) {
        if (!configured) return
        PlayGames.getGamesSignInClient(activity).isAuthenticated().addOnCompleteListener { task ->
            val ok = task.isSuccessful && task.result.isAuthenticated()
            signedIn = ok
            if (ok) { loadPlayer(); onSignedIn() }
        }
    }

    /** Explicit, user-initiated sign-in. */
    fun signIn(onSignedIn: () -> Unit) {
        if (!configured) return
        PlayGames.getGamesSignInClient(activity).signIn().addOnCompleteListener { task ->
            val ok = task.isSuccessful && task.result.isAuthenticated()
            signedIn = ok
            lastError = if (ok) null else task.exception?.localizedMessage
            if (ok) { loadPlayer(); onSignedIn() }
        }
    }

    private fun loadPlayer() {
        PlayGames.getPlayersClient(activity).currentPlayer.addOnSuccessListener { playerName = it.displayName }
    }

    /**
     * Push pending progress. Leaderboards keep the best submitted score and
     * achievement unlocks are idempotent, so repeating a sync never double counts.
     */
    fun sync(profile: PlayerProfile, onScoreSynced: (Long) -> Unit, onAchievementSynced: (Achievement) -> Unit) {
        if (!configured || !signedIn) return
        if (profile.scorePending) {
            val score = profile.totalScore
            PlayGames.getLeaderboardsClient(activity)
                .submitScoreImmediate(config.leaderboardId, score)
                .addOnSuccessListener { onScoreSynced(score) }
                .addOnFailureListener { Log.w(TAG, "Score submit failed; will retry", it) }
        }
        val achievements = PlayGames.getAchievementsClient(activity)
        for (a in profile.pendingAchievements) {
            val id = config.achievementId(a) ?: continue
            achievements.unlockImmediate(id)
                .addOnSuccessListener { onAchievementSynced(a) }
                .addOnFailureListener { Log.w(TAG, "Unlock ${a.key} failed; will retry", it) }
        }
    }

    /** Global ("everyone") or friends leaderboard, for all time or this week. */
    fun showLeaderboard(friends: Boolean, weekly: Boolean) {
        if (!configured || !signedIn) return
        val span = if (weekly) LeaderboardVariant.TIME_SPAN_WEEKLY else LeaderboardVariant.TIME_SPAN_ALL_TIME
        val collection = if (friends) LeaderboardVariant.COLLECTION_FRIENDS else LeaderboardVariant.COLLECTION_PUBLIC
        val client = PlayGames.getLeaderboardsClient(activity)
        if (friends) {
            // Friends rankings need the player's consent to share their friends list.
            PlayGames.getPlayersClient(activity).loadFriends(1, false)
                .addOnSuccessListener { open(client.getLeaderboardIntent(config.leaderboardId, span, collection)) }
                .addOnFailureListener { e ->
                    if (e is ResolvableApiException) {
                        runCatching { e.startResolutionForResult(activity, RC_FRIENDS) }
                    } else {
                        lastError = e.localizedMessage
                    }
                }
        } else {
            open(client.getLeaderboardIntent(config.leaderboardId, span, collection))
        }
    }

    fun showAllLeaderboards() {
        if (!configured || !signedIn) return
        open(PlayGames.getLeaderboardsClient(activity).allLeaderboardsIntent)
    }

    fun showAchievements() {
        if (!configured || !signedIn) return
        open(PlayGames.getAchievementsClient(activity).achievementsIntent)
    }

    @Suppress("DEPRECATION")
    private fun open(task: com.google.android.gms.tasks.Task<android.content.Intent>) {
        task.addOnSuccessListener { activity.startActivityForResult(it, RC_UI) }
            .addOnFailureListener { lastError = it.localizedMessage }
    }

    companion object {
        private const val TAG = "PlayGames"
        const val RC_UI = 9001
        const val RC_FRIENDS = 9002
    }
}
