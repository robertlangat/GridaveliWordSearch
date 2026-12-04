package com.gridaveli.wordsearch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.gridaveli.wordsearch.ads.AdsManager
import com.gridaveli.wordsearch.games.GamesConfig
import com.gridaveli.wordsearch.games.PlayGamesManager
import com.gridaveli.wordsearch.ui.AchievementsScreen
import com.gridaveli.wordsearch.ui.GameEvent
import com.gridaveli.wordsearch.ui.GameViewModel
import com.gridaveli.wordsearch.ui.HomeScreen
import com.gridaveli.wordsearch.ui.LeaderboardsScreen
import com.gridaveli.wordsearch.ui.PlayScreen
import com.gridaveli.wordsearch.ui.Screen
import com.gridaveli.wordsearch.ui.SettingsScreen
import com.gridaveli.wordsearch.ui.SoundFeedback
import com.gridaveli.wordsearch.ui.theme.GridaveliTheme
import com.gridaveli.wordsearch.ui.titleRes
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: GameViewModel by viewModels()
    private lateinit var games: PlayGamesManager
    private lateinit var ads: AdsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        games = PlayGamesManager(this, GamesConfig(this))
        ads = AdsManager(this)
        ads.gatherConsentAndInit()
        setContent {
            GridaveliTheme(vm.settings.theme) {
                AppRoot(vm, games, ads, onSync = ::sync, onSignIn = { games.signIn { sync() } })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Retains offline progress: anything earned while signed out or offline is pushed now.
        games.refreshSignIn { sync() }
    }

    private fun sync() = games.sync(vm.currentProfile(), vm::markScoreSynced, vm::markAchievementSynced)
}

@Composable
private fun AppRoot(vm: GameViewModel, games: PlayGamesManager, ads: AdsManager, onSync: () -> Unit, onSignIn: () -> Unit) {
    // Saved across rotation and process death; the puzzle itself is restored from disk by the ViewModel.
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    val snackbar = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sound = remember { SoundFeedback() }
    DisposableEffect(Unit) { onDispose { sound.release() } }

    fun notify(text: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text, duration = SnackbarDuration.Short)
        }
    }

    LaunchedEffect(vm) {
        vm.events.collect { e ->
            val s = vm.settings
            when (e) {
                is GameEvent.WordFound -> {
                    if (s.sound) sound.found()
                    if (s.haptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    notify(context.getString(R.string.word_found, e.word))
                }
                GameEvent.AlreadyFound -> notify(context.getString(R.string.already_found))
                GameEvent.Miss -> if (s.sound) sound.miss()
                is GameEvent.PuzzleCompleted -> if (s.sound) sound.complete()
                is GameEvent.AchievementUnlocked ->
                    notify(context.getString(R.string.achievement_unlocked, context.getString(e.achievement.titleRes())))
                is GameEvent.Hint -> {
                    if (s.sound) sound.hint()
                    notify(
                        context.getString(
                            when {
                                e.free -> R.string.hint_replay
                                e.stage == 1 -> R.string.hint_start_shown
                                else -> R.string.hint_direction_shown
                            }
                        )
                    )
                }
                GameEvent.NoHintsLeft -> notify(context.getString(R.string.no_hints_left))
                GameEvent.HintRewarded -> {
                    if (s.sound) sound.hint()
                    notify(context.getString(R.string.hint_reward_earned))
                }
                GameEvent.AdUnavailable -> notify(context.getString(R.string.ad_not_ready))
                GameEvent.SyncRequested -> onSync()
            }
        }
    }

    BackHandler(enabled = screen != Screen.HOME) { screen = Screen.HOME }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            val home = { screen = Screen.HOME }
            when (screen) {
                Screen.HOME -> HomeScreen(vm, games, ads, onNavigate = { screen = it }, onSignIn = onSignIn)
                Screen.PLAY -> PlayScreen(
                    vm, ads, onHome = home,
                    onSelectionStep = { if (vm.settings.haptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                )
                Screen.SETTINGS -> SettingsScreen(vm, games, ads, onBack = home, onSignIn = onSignIn)
                Screen.LEADERBOARDS -> LeaderboardsScreen(vm, games, onBack = home, onSignIn = onSignIn)
                Screen.ACHIEVEMENTS -> AchievementsScreen(vm, games, onBack = home, onSignIn = onSignIn)
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp))
        }
    }
}
