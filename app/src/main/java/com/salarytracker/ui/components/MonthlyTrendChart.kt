package com.salarytracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.salarytracker.ui.theme.NeonLime

/**
 * A simple 12-bar monthly trend chart (no chart library - plain Compose Canvas, matching the
 * app's no-dependencies-where-avoidable rule). [values] is (short month label, amount); a month
 * with no data (0.0) draws as a faint flat bar so the owner can see which months aren't covered yet,
 * instead of a misleadingly tall bar.
 */
@Composable
fun MonthlyTrendChart(
    values: List<Pair<String, Double>>,
    modifier: Modifier = Modifier,
    barHeight: Dp = 120.dp
) {
    val maxVal = (values.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
    val barColor = NeonLime
    val emptyColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
    val labelColor = MaterialTheme.colorScheme.secondary

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
        ) {
            val n = values.size
            if (n == 0) return@Canvas
            val gap = 6.dp.toPx()
            val barWidth = ((size.width - gap * (n - 1)) / n).coerceAtLeast(1f)
            val minBarPx = 3.dp.toPx()
            values.forEachIndexed { i, (_, value) ->
                val fraction = (value / maxVal).toFloat().coerceIn(0f, 1f)
                val h = (fraction * size.height).coerceAtLeast(minBarPx)
                val x = i * (barWidth + gap)
                drawRoundRect(
                    color = if (value > 0.0) barColor else emptyColor,
                    topLeft = Offset(x, size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            values.forEach { (label, _) ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = labelColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}
