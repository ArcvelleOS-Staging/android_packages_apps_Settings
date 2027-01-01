// SPDX-License-Identifier: Apache-2.0
package com.android.settings.custom

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp

/**
 * A short group of buttons or chips. Use complete rows only, including when a button
 * is conditional. Measure the longest word at the current font scale before choosing
 * columns so a translated label can wrap without splitting the last action off.
 */
@Composable
internal fun BalancedActions(
    modifier: Modifier = Modifier,
    minCellWidth: Dp = 96.dp,
    spacing: Dp = 6.dp,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier.fillMaxWidth()) { children, constraints ->
        if (children.isEmpty()) {
            return@Layout layout(constraints.minWidth, constraints.minHeight) {}
        }

        val gap = spacing.roundToPx()
        val count = children.size
        val width = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            children.maxOf { it.maxIntrinsicWidth(Constraints.Infinity) }
                .coerceAtLeast(constraints.minWidth)
        }
        val minWidth = maxOf(
            (minCellWidth * fontScale.coerceAtLeast(1f)).roundToPx(),
            children.maxOf { it.minIntrinsicWidth(Constraints.Infinity) },
        )
        val columns = (minOf(count, 4) downTo 2).firstOrNull {
            count % it == 0 && minWidth <= (width - gap * (it - 1)) / it
        } ?: 1
        val rows = count / columns
        val cellWidth = (width - gap * (columns - 1)) / columns
        val start = (width - (cellWidth * columns + gap * (columns - 1))) / 2
        val minHeight = 48.dp.roundToPx()
        val heights = IntArray(rows) { row ->
            val first = row * columns
            (first until first + columns).maxOf {
                children[it].maxIntrinsicHeight(cellWidth)
            }.coerceAtLeast(minHeight)
        }
        val cells = children.mapIndexed { index, child ->
            child.measure(Constraints.fixed(cellWidth, heights[index / columns]))
        }
        val height = heights.sum() + gap * (rows - 1)
        layout(width, constraints.constrainHeight(height)) {
            var y = 0
            for (row in 0 until rows) {
                for (column in 0 until columns) {
                    cells[row * columns + column].placeRelative(
                        start + column * (cellWidth + gap), y
                    )
                }
                y += heights[row] + gap
            }
        }
    }
}
