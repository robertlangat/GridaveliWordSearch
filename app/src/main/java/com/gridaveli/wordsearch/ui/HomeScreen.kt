package com.gridaveli.wordsearch.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gridaveli.wordsearch.R
import com.gridaveli.wordsearch.ads.AdBanner
import com.gridaveli.wordsearch.ads.AdsManager
import com.gridaveli.wordsearch.games.PlayGamesManager

@Composable
fun HomeScreen(vm: GameViewModel, games: PlayGamesManager, ads: AdsManager, onNavigate: (Screen) -> Unit, onSignIn: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
        val tile = if (maxWidth < 340.dp) 24.dp else 32.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(Modifier.widthIn(max = 460.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Wordmark(tile)
                Spacer(Modifier.size(10.dp))
                Text(stringResource(R.string.subtitle), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.tagline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.size(20.dp))

                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.puzzle_language_value, vm.language.nativeName), style = MaterialTheme.typography.titleMedium)
                        val g = vm.game
                        val level = if (g != null && !g.isComplete) g.puzzle.level else vm.progress.level
                        Text(stringResource(R.string.level_n, level) + " · " + stringResource(R.string.hints_left, vm.progress.hints))
                        if (g != null && !g.isComplete) {
                            Text(
                                stringResource(R.string.words_progress, g.found.size, g.puzzle.placements.size),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.size(16.dp))

                val g = vm.game
                when {
                    g != null && !g.isComplete -> {
                        Button(onClick = { onNavigate(Screen.PLAY) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.size(8.dp)); Text(stringResource(R.string.continue_game))
                        }
                        TextButton(onClick = { vm.restartLevel(); onNavigate(Screen.PLAY) }) {
                            Icon(Icons.Filled.Refresh, null); Spacer(Modifier.size(6.dp)); Text(stringResource(R.string.restart_level))
                        }
                    }
                    g != null && g.isComplete -> Button(onClick = { vm.nextLevel(); onNavigate(Screen.PLAY) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.size(8.dp)); Text(stringResource(R.string.next_level))
                    }
                    else -> Button(onClick = { vm.continueOrStart(); onNavigate(Screen.PLAY) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.size(8.dp)); Text(stringResource(R.string.play))
                    }
                }
                Spacer(Modifier.size(12.dp))
                NavButton(Icons.AutoMirrored.Filled.List, stringResource(R.string.leaderboards)) { onNavigate(Screen.LEADERBOARDS) }
                NavButton(Icons.Filled.Star, stringResource(R.string.achievements)) { onNavigate(Screen.ACHIEVEMENTS) }
                NavButton(Icons.Filled.Settings, stringResource(R.string.settings)) { onNavigate(Screen.SETTINGS) }

                Spacer(Modifier.size(16.dp))
                PlayGamesStatus(games, vm.profile.scorePending || vm.profile.pendingAchievements.isNotEmpty(), onSignIn)
            }
        }
    }
    AdBanner(ads)
    }
}

@Composable
private fun NavButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Icon(icon, null); Spacer(Modifier.size(8.dp)); Text(label)
    }
}

/** Shared sign-in status line used on Home, Settings and the online screens. */
@Composable
fun PlayGamesStatus(games: PlayGamesManager, pending: Boolean, onSignIn: () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                !games.configured -> Text(
                    stringResource(R.string.pg_not_configured),
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                games.signedIn -> Text(
                    games.playerName?.let { stringResource(R.string.signed_in_as, it) } ?: stringResource(R.string.signed_in),
                    style = MaterialTheme.typography.bodySmall,
                )
                else -> {
                    Text(stringResource(R.string.not_signed_in), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    TextButton(onClick = onSignIn) { Text(stringResource(R.string.sign_in)) }
                }
            }
            if (pending && games.configured) {
                Text(stringResource(R.string.sync_pending), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        }
    }
}
