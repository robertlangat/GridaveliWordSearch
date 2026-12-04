package com.gridaveli.wordsearch.ui

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gridaveli.wordsearch.R
import com.gridaveli.wordsearch.core.Achievement
import com.gridaveli.wordsearch.ui.theme.Ink
import com.gridaveli.wordsearch.ui.theme.TrailGold

enum class Screen { HOME, PLAY, SETTINGS, LEADERBOARDS, ACHIEVEMENTS }

@StringRes
fun Achievement.titleRes(): Int = when (this) {
    Achievement.FIRST_WORD -> R.string.ach_first_word
    Achievement.FIRST_PUZZLE -> R.string.ach_first_puzzle
    Achievement.FIVE_PUZZLES -> R.string.ach_five_puzzles
    Achievement.TWENTY_FIVE_PUZZLES -> R.string.ach_twenty_five_puzzles
    Achievement.FIFTY_PUZZLES -> R.string.ach_fifty_puzzles
    Achievement.ONE_HUNDRED_PUZZLES -> R.string.ach_one_hundred_puzzles
    Achievement.FIFTY_WORDS -> R.string.ach_fifty_words
    Achievement.FIVE_HUNDRED_WORDS -> R.string.ach_five_hundred_words
    Achievement.PUZZLE_WITHOUT_HINTS -> R.string.ach_no_hints
    Achievement.FIRST_15X15 -> R.string.ach_first_15x15
}

@StringRes
fun Achievement.descRes(): Int = when (this) {
    Achievement.FIRST_WORD -> R.string.ach_first_word_desc
    Achievement.FIRST_PUZZLE -> R.string.ach_first_puzzle_desc
    Achievement.FIVE_PUZZLES -> R.string.ach_five_puzzles_desc
    Achievement.TWENTY_FIVE_PUZZLES -> R.string.ach_twenty_five_puzzles_desc
    Achievement.FIFTY_PUZZLES -> R.string.ach_fifty_puzzles_desc
    Achievement.ONE_HUNDRED_PUZZLES -> R.string.ach_one_hundred_puzzles_desc
    Achievement.FIFTY_WORDS -> R.string.ach_fifty_words_desc
    Achievement.FIVE_HUNDRED_WORDS -> R.string.ach_five_hundred_words_desc
    Achievement.PUZZLE_WITHOUT_HINTS -> R.string.ach_no_hints_desc
    Achievement.FIRST_15X15 -> R.string.ach_first_15x15_desc
}

/** The GRIDAVELI wordmark as a strip of letter tiles; the "A" sits on the gold trail. */
@Composable
fun Wordmark(tile: Dp = 30.dp, modifier: Modifier = Modifier) {
    Row(modifier.clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        "GRIDAVELI".forEachIndexed { i, ch ->
            val gold = i in 3..5
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (gold) TrailGold else Ink,
                modifier = Modifier.size(tile),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        ch.toString(),
                        color = if (gold) Ink else androidx.compose.ui.graphics.Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = (tile.value * 0.55f).sp,
                    )
                }
            }
        }
    }
}

/** Short system tones; no audio assets needed. Silently disabled if the device refuses. */
class SoundFeedback {
    private val tone: ToneGenerator? = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 60) }.getOrNull()
    fun found() { tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 90) }
    fun complete() { tone?.startTone(ToneGenerator.TONE_PROP_ACK, 220) }
    fun miss() { tone?.startTone(ToneGenerator.TONE_PROP_NACK, 60) }
    fun hint() { tone?.startTone(ToneGenerator.TONE_PROP_PROMPT, 120) }
    fun release() { tone?.release() }
}
