package com.gridaveli.wordsearch.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.gridaveli.wordsearch.data.ThemeMode

// Gridaveli identity: deep ink navy + trail gold.
val Ink = Color(0xFF14213D)
val InkDeep = Color(0xFF0B1426)
val TrailGold = Color(0xFFFCA311)
val Paper = Color(0xFFF7F5EF)

/** Colours for the board, kept separate so contrast stays high in both themes. */
@Immutable
data class BoardColors(
    val background: Color,
    val gridLine: Color,
    val letter: Color,
    val selection: Color,
    val hint: Color,
    val found: List<Color>,
)

private val FoundLight = listOf(
    Color(0xFF7FB3FF), Color(0xFFFFB86B), Color(0xFF8BE0A4), Color(0xFFF59AC9),
    Color(0xFFC3A6FF), Color(0xFF7FDBDA), Color(0xFFFFE07A), Color(0xFFFF9C8F),
)
private val FoundDark = listOf(
    Color(0xFF3366B8), Color(0xFFB06418), Color(0xFF2E8A4C), Color(0xFFA83A78),
    Color(0xFF6A4BB8), Color(0xFF1F8A88), Color(0xFF9C8417), Color(0xFFB2463A),
)

val LocalBoardColors = staticCompositionLocalOf {
    BoardColors(Color.White, Color.LightGray, Color.Black, Ink, TrailGold, FoundLight)
}

@Composable
fun GridaveliTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val scheme = if (dark) {
        darkColorScheme(
            primary = TrailGold, onPrimary = InkDeep,
            secondary = Color(0xFF9DB4E0), onSecondary = InkDeep,
            background = InkDeep, onBackground = Color(0xFFF1F1F1),
            surface = Color(0xFF121C30), onSurface = Color(0xFFF1F1F1),
            surfaceVariant = Color(0xFF1E2A44), onSurfaceVariant = Color(0xFFD5DAE6),
        )
    } else {
        lightColorScheme(
            primary = Ink, onPrimary = Color.White,
            secondary = Color(0xFFB36B00), onSecondary = Color.White,
            background = Paper, onBackground = Color(0xFF111111),
            surface = Color.White, onSurface = Color(0xFF111111),
            surfaceVariant = Color(0xFFE9E6DC), onSurfaceVariant = Color(0xFF33322E),
        )
    }
    val board = if (dark) {
        BoardColors(Color(0xFF0F1830), Color(0xFF26324D), Color.White, TrailGold, TrailGold, FoundDark)
    } else {
        BoardColors(Color.White, Color(0xFFDAD6CA), Color(0xFF0A0A0A), Ink, Color(0xFFD9480F), FoundLight)
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalBoardColors provides board) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
