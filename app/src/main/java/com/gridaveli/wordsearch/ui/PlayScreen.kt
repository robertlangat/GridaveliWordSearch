package com.gridaveli.wordsearch.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.gridaveli.wordsearch.R
import com.gridaveli.wordsearch.ads.AdBanner
import com.gridaveli.wordsearch.ads.AdsManager
import androidx.compose.foundation.layout.navigationBarsPadding
import com.gridaveli.wordsearch.core.GameState
import com.gridaveli.wordsearch.core.Scoring
import com.gridaveli.wordsearch.ui.theme.LocalBoardColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayScreen(vm: GameViewModel, ads: AdsManager, onHome: () -> Unit, onSelectionStep: () -> Unit) {
    val game = vm.game
    if (game == null) {
        LaunchedEffect(Unit) { vm.continueOrStart() }
        return
    }
    val p = game.puzzle
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.level_n, p.level), maxLines = 1)
                        Text(
                            stringResource(R.string.grid_size, p.size) + " · " + p.language.nativeName,
                            style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onHome) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
        bottomBar = { AdBanner(ads, Modifier.navigationBarsPadding()) },
    ) { pad ->
        BoxWithConstraints(Modifier.padding(pad).fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
            val wide = maxWidth > maxHeight * 1.05f
            val sideWidth = min(340.dp, maxWidth * 0.4f)
            val listMaxHeight = maxHeight * 0.32f
            val boardDesc = stringResource(R.string.board_description, p.size, p.size)
            val board = @Composable { m: Modifier ->
                WordBoard(
                    state = game,
                    hintFlash = vm.hintFlash,
                    description = boardDesc,
                    onSelect = vm::onSelection,
                    onSelectionStep = onSelectionStep,
                    onHintDone = vm::clearHintFlash,
                    modifier = m,
                )
            }
            if (wide) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    board(Modifier.weight(1f).fillMaxHeight())
                    Column(Modifier.width(sideWidth).fillMaxHeight()) {
                        ProgressHeader(vm, ads, game)
                        Spacer(Modifier.size(8.dp))
                        WordList(game, Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()))
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    ProgressHeader(vm, ads, game)
                    Spacer(Modifier.size(8.dp))
                    Box(Modifier.fillMaxWidth().weight(1f)) { board(Modifier.fillMaxSize()) }
                    Spacer(Modifier.size(8.dp))
                    WordList(
                        game,
                        Modifier.fillMaxWidth().heightIn(max = listMaxHeight).verticalScroll(rememberScrollState()),
                    )
                }
            }
        }
    }

    if (game.isComplete) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.puzzle_complete)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.points_earned, game.pointsAwarded), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.hints_used_n, game.hintsUsed))
                    if (game.hintsUsed == 0) Text(stringResource(R.string.solved_independently))
                    else Text(stringResource(R.string.multiplier_n, Scoring.multiplierPercent(game.hintsUsed)))
                    Text(stringResource(R.string.hints_left, vm.progress.hints))
                }
            },
            confirmButton = { Button(onClick = { ads.onLevelAdvance(p.level) { vm.nextLevel() } }) { Text(stringResource(R.string.next_level)) } },
            dismissButton = { TextButton(onClick = onHome) { Text(stringResource(R.string.home)) } },
        )
    }
}

@Composable
private fun ProgressHeader(vm: GameViewModel, ads: AdsManager, game: GameState) {
    val total = game.puzzle.placements.size
    val found = game.found.size
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.words_progress, found, total),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            val hintLabel = stringResource(R.string.hint_button_cd, vm.progress.hints)
            FilledTonalButton(
                onClick = vm::requestHint,
                enabled = !game.isComplete,
                modifier = Modifier.semantics { contentDescription = hintLabel },
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(stringResource(R.string.hint_button) + " · " + vm.progress.hints, maxLines = 1)
            }
        }
        if (vm.progress.hints == 0 && !game.isComplete && ads.canShowAds && ads.rewardedEnabled) {
            TextButton(onClick = { ads.showRewarded(onReward = vm::grantRewardHint, onUnavailable = vm::adUnavailable) }) {
                Text(stringResource(R.string.watch_ad_for_hint))
            }
        }
        Spacer(Modifier.size(6.dp))
        LinearProgressIndicator(progress = { found / total.toFloat() }, modifier = Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordList(game: GameState, modifier: Modifier) {
    val colors = LocalBoardColors.current
    val foundLabel = stringResource(R.string.word_found_cd)
    Column(modifier) {
        Text(stringResource(R.string.word_list), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.size(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            game.puzzle.placements.forEachIndexed { i, pl ->
                val isFound = game.isFound(i)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isFound) colors.found[i % colors.found.size].copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.semantics {
                        contentDescription = if (isFound) "${pl.word}, $foundLabel" else pl.word
                    },
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isFound) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                        }
                        Text(
                            pl.word,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isFound) FontWeight.Normal else FontWeight.SemiBold,
                            textDecoration = if (isFound) TextDecoration.LineThrough else null,
                        )
                    }
                }
            }
        }
    }
}
