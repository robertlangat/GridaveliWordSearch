package com.gridaveli.wordsearch.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gridaveli.wordsearch.R
import com.gridaveli.wordsearch.core.Achievement
import com.gridaveli.wordsearch.games.PlayGamesManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleScaffold(title: String, onBack: () -> Unit, content: @Composable (Modifier) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { pad -> content(Modifier.padding(pad).fillMaxSize()) }
}

@Composable
fun LeaderboardsScreen(vm: GameViewModel, games: PlayGamesManager, onBack: () -> Unit, onSignIn: () -> Unit) {
    SimpleScaffold(stringResource(R.string.leaderboards), onBack) { mod ->
        LazyColumn(mod, horizontalAlignment = Alignment.CenterHorizontally, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            item {
                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.local_stats), style = MaterialTheme.typography.titleMedium)
                            val p = vm.profile
                            Text(stringResource(R.string.total_score, p.totalScore))
                            Text(stringResource(R.string.puzzles_solved, p.puzzlesCompleted))
                            Text(stringResource(R.string.words_found_total, p.wordsFound))
                            Text(stringResource(R.string.hint_free_total, p.hintFreePuzzles))
                            Spacer(Modifier.size(4.dp))
                            Text(stringResource(R.string.scoring_rule), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    PlayGamesStatus(games, vm.profile.scorePending, onSignIn)
                    val enabled = games.configured && games.signedIn
                    Button(onClick = { games.showLeaderboard(friends = false, weekly = false) }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.leaderboard_everyone))
                    }
                    OutlinedButton(onClick = { games.showLeaderboard(friends = false, weekly = true) }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.leaderboard_everyone_week))
                    }
                    OutlinedButton(onClick = { games.showLeaderboard(friends = true, weekly = false) }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.leaderboard_friends))
                    }
                    Text(stringResource(R.string.friends_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    games.lastError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable
fun AchievementsScreen(vm: GameViewModel, games: PlayGamesManager, onBack: () -> Unit, onSignIn: () -> Unit) {
    SimpleScaffold(stringResource(R.string.achievements), onBack) { mod ->
        LazyColumn(mod, horizontalAlignment = Alignment.CenterHorizontally, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            item {
                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayGamesStatus(games, vm.profile.pendingAchievements.isNotEmpty(), onSignIn)
                    Button(
                        onClick = games::showAchievements, enabled = games.configured && games.signedIn,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.open_play_games_achievements)) }
                }
            }
            items(Achievement.entries) { a ->
                val unlocked = a in vm.profile.unlocked
                Card(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (unlocked) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                            contentDescription = null,
                            tint = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(stringResource(a.titleRes()), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(a.descRes()), style = MaterialTheme.typography.bodySmall)
                            Text(
                                stringResource(if (unlocked) R.string.unlocked else R.string.locked) +
                                    if (unlocked && a !in vm.profile.syncedAchievements && games.configured) " · " + stringResource(R.string.not_synced) else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
