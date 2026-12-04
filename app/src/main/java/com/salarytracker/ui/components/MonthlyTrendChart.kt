package com.salarytracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salarytracker.ui.theme.NeonLime

/**
 * Simple Canvas bar chart (no library). [values] has one entry per bar; null = no data, drawn as a
 * short dim stub. [labels] are the short captions under each bar (same size as [values]).
 */
@Composable
fun MonthlyTrendChart(
    values: List<Double?>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    chartHeight: androidx.compose.ui.unit.Dp = 90.dp,
    description: String = "Monthly trend bar chart"
) {
    val max = values.filterNotNull().maxOrNull()?.takeIf { it > 0.0 } ?: 1.0
    val dim = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(chartHeight)) {
            val n = values.size.coerceAtLeast(1)
            val slot = size.width / n
            val barW = slot * 0.34f
            values.forEachIndexed { i, v ->
                val h = if (v == null) 8.dp.toPx()
                else (size.height * (v / max).toFloat()).coerceAtLeast(8.dp.toPx())
                drawRoundRect(
                    color = if (v == null) dim else NeonLime,
                    topLeft = Offset(i * slot + (slot - barW) / 2f, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            labels.forEach { l ->
                Text(
                    text = l,
                    fontSize = 9.sp,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f).padding(horizontal = 0.dp)
                )
            }
        }
    }
}
