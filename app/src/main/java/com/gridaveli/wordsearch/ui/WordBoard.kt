package com.gridaveli.wordsearch.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.gridaveli.wordsearch.core.Cell
import com.gridaveli.wordsearch.core.GameState
import com.gridaveli.wordsearch.core.Selection
import com.gridaveli.wordsearch.ui.theme.LocalBoardColors
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private data class Geo(val cell: Float, val offset: Offset)

/**
 * The letter grid.
 *  - One finger: drag in a straight line (snapped to 8 directions) to select.
 *  - Two fingers: pinch to zoom and pan (needed for 13×13–15×15 on small phones).
 *  - Found words: filled capsule + solid outline. Current selection: dashed outline.
 *  - Letter Trail: pulsing ring on the start cell; stage 2 adds a direction arrow.
 * Shapes and outlines differ, so feedback never relies on colour alone.
 */
@Composable
fun WordBoard(
    state: GameState,
    hintFlash: HintFlash?,
    description: String,
    onSelect: (List<Cell>) -> Unit,
    onSelectionStep: () -> Unit,
    onHintDone: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val puzzle = state.puzzle
    val n = puzzle.size
    val colors = LocalBoardColors.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val letterCache = remember(puzzle.seed, colors.letter) { HashMap<Pair<Char, Int>, TextLayoutResult>() }

    var selection by remember(puzzle.seed) { mutableStateOf<List<Cell>>(emptyList()) }
    var scale by rememberSaveable(puzzle.seed) { mutableFloatStateOf(1f) }
    var offsetX by rememberSaveable(puzzle.seed) { mutableFloatStateOf(Float.NaN) }
    var offsetY by rememberSaveable(puzzle.seed) { mutableFloatStateOf(Float.NaN) }
    val onSelectState = rememberUpdatedState(onSelect)
    val onStepState = rememberUpdatedState(onSelectionStep)

    val pulse = remember { Animatable(0f) }
    LaunchedEffect(hintFlash?.id) {
        val flash = hintFlash ?: return@LaunchedEffect
        pulse.snapTo(0.3f)
        repeat(5) {
            pulse.animateTo(1f, tween(420))
            pulse.animateTo(0.35f, tween(420))
        }
        pulse.snapTo(0f)
        onHintDone(flash.id)
    }

    BoxWithConstraints(modifier) {
        val viewW = constraints.maxWidth.toFloat()
        val viewH = constraints.maxHeight.toFloat()
        val minCellPx = with(density) { 34.dp.toPx() }
        val fitCell = min(viewW, viewH) / n
        val baseCell = max(fitCell, minCellPx)
        val needsPan = baseCell > fitCell + 0.5f
        val maxScale = 3f

        fun geometry(): Geo {
            val cell = baseCell * scale
            val board = cell * n
            fun axis(o: Float, view: Float): Float =
                if (board <= view) (view - board) / 2f
                else (if (o.isNaN()) 0f else o).coerceIn(view - board, 0f)
            return Geo(cell, Offset(axis(offsetX, viewW), axis(offsetY, viewH)))
        }

        fun zoomBy(factor: Float, focus: Offset) {
            val g = geometry()
            val newScale = (scale * factor).coerceIn(1f, maxScale)
            val f = newScale / scale
            val o = (g.offset - focus) * f + focus
            scale = newScale
            offsetX = o.x; offsetY = o.y
        }

        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = description }
                .pointerInput(n, baseCell, viewW, viewH) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val g0 = geometry()
                        val r0 = ((down.position.y - g0.offset.y) / g0.cell).toInt()
                        val c0 = ((down.position.x - g0.offset.x) / g0.cell).toInt()
                        val inside = down.position.x >= g0.offset.x && down.position.y >= g0.offset.y &&
                            r0 in 0 until n && c0 in 0 until n
                        val start = if (inside) Cell(r0, c0) else null
                        var multi = false
                        var current: List<Cell> = listOfNotNull(start)
                        selection = current
                        if (start != null) onStepState.value()
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.count { it.pressed }
                            if (pressed == 0) break
                            if (pressed >= 2 || multi) {
                                if (!multi) { multi = true; current = emptyList(); selection = emptyList() }
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = true)
                                if (zoom != 1f && centroid != Offset.Unspecified) zoomBy(zoom, centroid)
                                val g = geometry()
                                offsetX = g.offset.x + pan.x
                                offsetY = g.offset.y + pan.y
                                event.changes.forEach { it.consume() }
                            } else if (start != null) {
                                val ch = event.changes.first { it.pressed }
                                val g = geometry()
                                val row = (ch.position.y - g.offset.y) / g.cell
                                val col = (ch.position.x - g.offset.x) / g.cell
                                val snapped = Selection.snap(start, row, col, n)
                                if (snapped != current) {
                                    current = snapped
                                    selection = snapped
                                    onStepState.value()
                                }
                                ch.consume()
                            }
                        }
                        if (!multi && current.size >= 2) onSelectState.value(current)
                        selection = emptyList()
                    }
                }
        ) {
            val g = geometry()
            val board = g.cell * n
            val corner = CornerRadius(8.dp.toPx())
            drawRoundRect(colors.background, topLeft = g.offset, size = Size(board, board), cornerRadius = corner)
            // Grid lines
            for (i in 1 until n) {
                val p = i * g.cell
                drawLine(colors.gridLine, Offset(g.offset.x + p, g.offset.y), Offset(g.offset.x + p, g.offset.y + board), 1f)
                drawLine(colors.gridLine, Offset(g.offset.x, g.offset.y + p), Offset(g.offset.x + board, g.offset.y + p), 1f)
            }
            drawRoundRect(colors.gridLine, topLeft = g.offset, size = Size(board, board), cornerRadius = corner, style = Stroke(2f))

            // Found words
            for ((idx, cells) in state.found) {
                val c = colors.found[idx % colors.found.size]
                capsule(cells.first(), cells.last(), g, c.copy(alpha = 0.6f), Fill)
                capsule(cells.first(), cells.last(), g, colors.letter.copy(alpha = 0.55f), Stroke(1.5.dp.toPx()))
            }

            // Letter Trail
            val flash = hintFlash
            if (flash != null && pulse.value > 0f && flash.wordIndex in puzzle.placements.indices) {
                val pl = puzzle.placements[flash.wordIndex]
                val center = cellCenter(pl.start, g)
                val a = pulse.value
                drawCircle(colors.hint.copy(alpha = 0.22f * a), radius = g.cell * 0.5f, center = center)
                drawCircle(colors.hint.copy(alpha = a), radius = g.cell * (0.36f + 0.12f * a), center = center, style = Stroke(3.dp.toPx()))
                if (flash.stage >= 2) {
                    val dir = Offset(pl.direction.dc.toFloat(), pl.direction.dr.toFloat())
                    val unit = dir / hypot(dir.x, dir.y)
                    val tip = center + unit * (g.cell * 1.7f)
                    val w = 4.dp.toPx()
                    drawLine(colors.hint.copy(alpha = a), center + unit * (g.cell * 0.45f), tip, w, StrokeCap.Round)
                    val back = tip - unit * (g.cell * 0.4f)
                    val perp = Offset(-unit.y, unit.x) * (g.cell * 0.28f)
                    drawLine(colors.hint.copy(alpha = a), tip, back + perp, w, StrokeCap.Round)
                    drawLine(colors.hint.copy(alpha = a), tip, back - perp, w, StrokeCap.Round)
                }
            }

            // Live selection
            if (selection.isNotEmpty()) {
                capsule(selection.first(), selection.last(), g, colors.selection.copy(alpha = 0.18f), Fill)
                capsule(
                    selection.first(), selection.last(), g, colors.selection,
                    Stroke(2.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))),
                )
            }

            // Letters
            val fontPx = (g.cell * 0.56f).toInt().coerceAtLeast(6)
            val style = TextStyle(
                color = colors.letter,
                fontSize = with(density) { fontPx.toFloat().toSp() },
                fontWeight = FontWeight.SemiBold,
            )
            val selected = selection.toHashSet()
            for (r in 0 until n) for (c in 0 until n) {
                val ch = puzzle.letterAt(r, c)
                val layout = letterCache.getOrPut(ch to fontPx) { measurer.measure(ch.toString(), style) }
                val cx = g.offset.x + (c + 0.5f) * g.cell
                val cy = g.offset.y + (r + 0.5f) * g.cell
                if (cx < -g.cell || cy < -g.cell || cx > size.width + g.cell || cy > size.height + g.cell) continue
                val topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f)
                if (Cell(r, c) in selected) {
                    // Extra non-colour cue: selected letters are underlined.
                    drawLine(colors.selection, Offset(cx - g.cell * 0.22f, cy + g.cell * 0.32f), Offset(cx + g.cell * 0.22f, cy + g.cell * 0.32f), 2.dp.toPx())
                }
                drawText(layout, topLeft = topLeft)
            }
        }

        if (n >= 9 || needsPan) {
            Row(
                Modifier.align(Alignment.BottomEnd).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val center = Offset(viewW / 2f, viewH / 2f)
                ZoomButton("−") { zoomBy(1f / 1.4f, center) }
                ZoomButton("+") { zoomBy(1.4f, center) }
                ZoomButton("1×") { scale = 1f; offsetX = Float.NaN; offsetY = Float.NaN }
            }
        }
    }
}

@Composable
private fun ZoomButton(label: String, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

private fun cellCenter(cell: Cell, g: Geo) =
    Offset(g.offset.x + (cell.col + 0.5f) * g.cell, g.offset.y + (cell.row + 0.5f) * g.cell)

private fun DrawScope.capsule(a: Cell, b: Cell, g: Geo, color: Color, style: DrawStyle) {
    val ca = cellCenter(a, g)
    val cb = cellCenter(b, g)
    val len = hypot(cb.x - ca.x, cb.y - ca.y)
    val angle = Math.toDegrees(atan2((cb.y - ca.y).toDouble(), (cb.x - ca.x).toDouble())).toFloat()
    val r = g.cell * 0.42f
    rotate(angle, pivot = ca) {
        drawRoundRect(color, topLeft = Offset(ca.x - r, ca.y - r), size = Size(len + 2 * r, 2 * r), cornerRadius = CornerRadius(r), style = style)
    }
}
