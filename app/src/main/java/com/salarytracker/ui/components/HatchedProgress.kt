package com.salarytracker.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * A rounded progress track filled with a 45-degree hatch pattern in neon-lime,
 * animated on value change. Flat design - no shadows.
 */
@Composable
fun HatchedProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    trackColor: Color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
    fillColor: Color? = null,
    height: Dp = 18.dp
) {
    val actualFillColor = fillColor ?: MaterialTheme.colorScheme.primary
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 700),
        label = "hatchedProgress"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val radius = CornerRadius(size.height / 2, size.height / 2)
        val trackPath = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    rect = androidx.compose.ui.geometry.Rect(Offset.Zero, size),
                    cornerRadius = radius
                )
            )
        }

        drawPath(trackPath, color = trackColor)

        val fillWidth = size.width * animatedProgress
        if (fillWidth > 0f) {
            clipPath(trackPath) {
                // solid base so the hatch reads clearly
                drawRect(color = actualFillColor.copy(alpha = 0.22f), size = size.copy(width = fillWidth))

                val spacing = 8.dp.toPx()
                val strokeWidth = 3.dp.toPx()
                var x = -size.height
                while (x < fillWidth) {
                    drawLine(
                        color = actualFillColor,
                        start = Offset(x, size.height),
                        end = Offset(x + size.height, 0f),
                        strokeWidth = strokeWidth
                    )
                    x += spacing
                }
            }
        }
    }
}
