// Copyright (c) 2026 elecloud9. Licensed under the PolyForm Noncommercial License 1.0.0 - see LICENSE.
package app.kvetinka.ui.recipe

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kvetinka.chart.RecipeChart
import kotlin.math.roundToInt

/** An ingredient as the chart shows it; [changed] lines use the "my change" colour. */
internal class ChartLine(val text: String, val changed: Boolean)

/**
 * The recipe as one table: ingredients down the left, and to the right a box for each thing you
 * do, as tall as the ingredients it covers. Wide charts scroll sideways while the ingredients
 * stay in place.
 */
@Composable
internal fun RecipeChartTable(chart: RecipeChart, lines: List<ChartLine>, changedColor: Color, onStep: (Int) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val line = cs.primary.copy(alpha = 0.55f)
    val scroll = rememberScrollState()
    Column(modifier.fillMaxWidth().border(1.dp, line)) {
        chart.prep.forEach { p ->
            Box(
                Modifier.fillMaxWidth().border(0.5.dp, line).background(cs.secondaryContainer).clickable { onStep(p.step) }.padding(8.dp),
                contentAlignment = Alignment.Center,
            ) { Text(p.text, style = MaterialTheme.typography.bodyMedium, color = cs.onBackground, textAlign = TextAlign.Center) }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth
            ChartGrid(chart, lines, changedColor, line, wide, scroll, onStep)
        }
    }
}

@Composable
private fun ChartGrid(chart: RecipeChart, lines: List<ChartLine>, changedColor: Color, line: Color, width: Dp, scroll: ScrollState, onStep: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    // Tighter than the rest of the app, so most recipes fit across the screen.
    val small = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp, letterSpacing = 0.sp)
    Layout(
        modifier = Modifier.clipToBounds().horizontalScroll(scroll),
        content = {
            chart.cells.forEach { c ->
                val label = c.label
                if (label == null) Box(Modifier.border(0.5.dp, line))
                else Column(
                    Modifier.border(0.5.dp, line).clickable { onStep(c.step) }.padding(horizontal = 3.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(label, style = small, fontWeight = FontWeight.SemiBold, color = cs.primary, textAlign = TextAlign.Center)
                    if (c.detail != null) Text(c.detail.replace(" · ", "\n"), style = small.copy(fontSize = 12.sp, lineHeight = 15.sp), color = cs.onBackground, textAlign = TextAlign.Center)
                }
            }
            // Drawn last and filled in, so the boxes slide underneath when the chart scrolls.
            chart.order.forEach { i ->
                Box(Modifier.background(cs.background).border(0.5.dp, line).padding(horizontal = 6.dp, vertical = 5.dp), contentAlignment = Alignment.CenterStart) {
                    Text(lines[i].text, style = small, color = if (lines[i].changed) changedColor else cs.onBackground)
                }
            }
        },
    ) { measurables, _ ->
        val full = width.roundToPx()
        val boxes = measurables.take(chart.cells.size)
        val names = measurables.drop(chart.cells.size)

        // Each column is as wide as its longest word needs.
        val col = IntArray(chart.columns) { 40.dp.roundToPx() }
        chart.cells.forEachIndexed { k, c ->
            if (c.label != null) col[c.col] = maxOf(col[c.col], boxes[k].minIntrinsicWidth(Constraints.Infinity).coerceAtMost(140.dp.roundToPx()))
        }
        val left = if (chart.columns == 0) full
        else (full - col.sum()).coerceIn((full * 0.33f).roundToInt(), (full * 0.55f).roundToInt())
        // Room to spare is shared out, so the chart always fills the screen.
        val spare = full - left - col.sum()
        if (spare > 0) for (k in col.indices) col[k] += spare / col.size + (if (k < spare % col.size) 1 else 0)
        val x = IntArray(chart.columns + 1)
        for (k in col.indices) x[k + 1] = x[k] + col[k]

        val row = IntArray(chart.order.size) { r -> maxOf(34.dp.roundToPx(), names[r].minIntrinsicHeight(left)) }
        chart.cells.forEachIndexed { k, c ->
            if (c.label == null) return@forEachIndexed
            val need = boxes[k].minIntrinsicHeight(x[c.col + c.colSpan] - x[c.col])
            val have = (c.row until c.row + c.rowSpan).sumOf { row[it] }
            val more = need - have
            if (more > 0) for (r in 0 until c.rowSpan) row[c.row + r] += more / c.rowSpan + (if (r < more % c.rowSpan) 1 else 0)
        }
        val y = IntArray(row.size + 1)
        for (r in row.indices) y[r + 1] = y[r] + row[r]

        val placedBoxes = chart.cells.mapIndexed { k, c ->
            boxes[k].measure(Constraints.fixed(x[c.col + c.colSpan] - x[c.col], y[c.row + c.rowSpan] - y[c.row]))
        }
        val placedNames = names.mapIndexed { r, m -> m.measure(Constraints.fixed(left, row[r])) }
        layout(left + x.last(), y.last()) {
            placedBoxes.forEachIndexed { k, p -> p.place(left + x[chart.cells[k].col], y[chart.cells[k].row]) }
            // Moves with the scroll, which keeps the ingredients in view.
            placedNames.forEachIndexed { r, p -> p.place(scroll.value, y[r], zIndex = 1f) }
        }
    }
}
