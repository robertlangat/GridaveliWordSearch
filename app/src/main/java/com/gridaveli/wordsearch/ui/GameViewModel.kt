package com.gridaveli.wordsearch.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.gridaveli.wordsearch.core.Achievement
import com.gridaveli.wordsearch.core.Cell
import com.gridaveli.wordsearch.core.GameRules
import com.gridaveli.wordsearch.core.GameState
import com.gridaveli.wordsearch.core.HintOutcome
import com.gridaveli.wordsearch.core.Language
import com.gridaveli.wordsearch.core.LanguageProgress
import com.gridaveli.wordsearch.core.PlayerProfile
import com.gridaveli.wordsearch.core.PuzzleGenerator
import com.gridaveli.wordsearch.core.SelectionOutcome
import com.gridaveli.wordsearch.data.SaveStore
import com.gridaveli.wordsearch.data.Settings
import com.gridaveli.wordsearch.data.SettingsStore
import com.gridaveli.wordsearch.data.ThemeMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** A Letter Trail effect currently on screen. [id] changes for every request so repeats re-animate. */
data class HintFlash(val id: Long, val wordIndex: Int, val stage: Int)

sealed interface GameEvent {
    data class WordFound(val word: String) : GameEvent
    data object AlreadyFound : GameEvent
    data object Miss : GameEvent
    data class PuzzleCompleted(val points: Int, val hintsUsed: Int, val hintEarned: Boolean) : GameEvent
    data class AchievementUnlocked(val achievement: Achievement) : GameEvent
    data class Hint(val stage: Int, val free: Boolean) : GameEvent
    data object NoHintsLeft : GameEvent
    data object HintRewarded : GameEvent
    data object AdUnavailable : GameEvent
    /** Something worth pushing to Play Games changed. */
    data object SyncRequested : GameEvent
}

/**
 * Holds the game for the selected puzzle language. Survives rotation (ViewModel);
 * after process death it reloads the exact puzzle from [SaveStore], which is written
 * after every valid word, hint and level transition.
 */
class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SaveStore(app.filesDir)
    private val settingsStore = SettingsStore(app)

    var settings by mutableStateOf(settingsStore.load())
        private set
    var progress by mutableStateOf(store.loadProgress(settings.puzzleLanguage))
        private set
    var profile by mutableStateOf(store.loadProfile())
        private set
    var game by mutableStateOf(store.loadGame(settings.puzzleLanguage))
        private set
    var hintFlash by mutableStateOf<HintFlash?>(null)
        private set

    private val _events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<GameEvent> = _events

    val language: Language get() = settings.puzzleLanguage
    val hasGameInProgress: Boolean get() = game?.isComplete == false

    // ---------------- Play ----------------

    /** Continue the saved puzzle, or start the current level if there is none. */
    fun continueOrStart() {
        val g = game
        if (g == null) startLevel(progress.level)
        else if (g.isComplete && g.puzzle.level < progress.level) startLevel(progress.level)
    }

    /** Regenerates the current level from its seed (same board, found words reset). */
    fun restartLevel() {
        val level = game?.takeIf { !it.isComplete }?.puzzle?.level ?: progress.level
        startLevel(level)
    }

    fun nextLevel() = startLevel(progress.level)

    private fun startLevel(level: Int) {
        val puzzle = PuzzleGenerator.generateLevel(language, level)
        val state = GameState(puzzle)
        game = state
        hintFlash = null
        store.saveGame(state) // level transition
    }

    fun onSelection(cells: List<Cell>) {
        val g = game ?: return
        if (g.isComplete) return
        when (val out = GameRules.select(g, cells)) {
            is SelectionOutcome.Found -> onWordFound(out)
            is SelectionOutcome.AlreadyFound -> _events.tryEmit(GameEvent.AlreadyFound)
            SelectionOutcome.NoMatch -> if (cells.size > 1) _events.tryEmit(GameEvent.Miss)
        }
    }

    private fun onWordFound(out: SelectionOutcome.Found) {
        val state = out.state
        val before = profile.unlocked
        var prof = profile.recordWordFound()
        var prog = progress
        var hintEarned = false
        if (out.completedPuzzle) {
            val (p2, counted) = prof.recordCompletion(state.puzzle, state.hintsUsed, state.pointsAwarded)
            prof = p2
            if (counted) {
                hintEarned = prog.hints < LanguageProgress.MAX_HINTS
                prog = prog.copy(
                    level = maxOf(prog.level, state.puzzle.level + 1),
                    hints = minOf(LanguageProgress.MAX_HINTS, prog.hints + LanguageProgress.HINTS_PER_LEVEL),
                    puzzlesCompleted = prog.puzzlesCompleted + 1,
                    score = prog.score + state.pointsAwarded,
                )
            }
        }
        // Persist everything before announcing it.
        game = state
        profile = prof
        progress = prog
        hintFlash = null
        store.saveGame(state)
        store.saveProgress(prog)
        store.saveProfile(prof)

        _events.tryEmit(GameEvent.WordFound(state.puzzle.placements[out.wordIndex].word))
        if (out.completedPuzzle) _events.tryEmit(GameEvent.PuzzleCompleted(state.pointsAwarded, state.hintsUsed, hintEarned))
        (prof.unlocked - before).forEach { _events.tryEmit(GameEvent.AchievementUnlocked(it)) }
        _events.tryEmit(GameEvent.SyncRequested)
    }

    fun requestHint() {
        val g = game ?: return
        when (val out = GameRules.requestHint(g, progress.hints)) {
            is HintOutcome.Shown -> {
                if (out.cost > 0) {
                    progress = progress.copy(hints = progress.hints - out.cost)
                    game = out.state
                    store.saveGame(out.state)
                    store.saveProgress(progress)
                }
                hintFlash = HintFlash(System.nanoTime(), out.wordIndex, out.stage)
                _events.tryEmit(GameEvent.Hint(out.stage, out.cost == 0))
            }
            HintOutcome.NoHintsLeft -> _events.tryEmit(GameEvent.NoHintsLeft)
            HintOutcome.NothingToHint -> Unit
        }
    }

    /** Rewarded ad watched to the end: +1 Letter Trail hint for this language. */
    fun grantRewardHint() {
        progress = progress.copy(hints = minOf(LanguageProgress.MAX_HINTS, progress.hints + 1))
        store.saveProgress(progress)
        _events.tryEmit(GameEvent.HintRewarded)
    }

    fun adUnavailable() {
        _events.tryEmit(GameEvent.AdUnavailable)
    }

    fun clearHintFlash(id: Long) {
        if (hintFlash?.id == id) hintFlash = null
    }

    // ---------------- Settings ----------------

    fun setPuzzleLanguage(lang: Language) {
        if (lang == language) return
        updateSettings(settings.copy(puzzleLanguage = lang))
        progress = store.loadProgress(lang)
        game = store.loadGame(lang)
        hintFlash = null
    }

    fun setTheme(t: ThemeMode) = updateSettings(settings.copy(theme = t))
    fun setSound(on: Boolean) = updateSettings(settings.copy(sound = on))
    fun setHaptics(on: Boolean) = updateSettings(settings.copy(haptics = on))

    private fun updateSettings(s: Settings) {
        settings = s
        settingsStore.save(s)
    }

    fun progressFor(lang: Language): LanguageProgress = if (lang == language) progress else store.loadProgress(lang)

    // ---------------- Play Games sync bookkeeping ----------------

    fun markScoreSynced(score: Long) {
        if (score <= profile.syncedScore) return
        profile = profile.copy(syncedScore = score)
        store.saveProfile(profile)
    }

    fun markAchievementSynced(a: Achievement) {
        if (a in profile.syncedAchievements) return
        profile = profile.copy(syncedAchievements = profile.syncedAchievements + a)
        store.saveProfile(profile)
    }

    fun currentProfile(): PlayerProfile = profile
}
