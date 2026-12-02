package com.salarytracker.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit

/**
 * Amount text whose digits all use the same width, so the number does not wobble sideways while it
 * counts up (proportional fonts make "1" narrower than "8").
 */
@Composable
fun StableAmountText(
    text: String,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    color: Color,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = LocalTextStyle.current.copy(fontSize = fontSize, fontWeight = fontWeight, color = color)
    val digitWidth = remember(style, density) {
        with(density) { measurer.measure("0", style).size.width.toDp() }
    }
    Row(modifier = modifier) {
        text.forEach { ch ->
            if (ch.isDigit()) {
                Box(modifier = Modifier.width(digitWidth), contentAlignment = Alignment.Center) {
                    Text(ch.toString(), style = style, maxLines = 1, softWrap = false)
                }
            } else {
                Text(ch.toString(), style = style, maxLines = 1, softWrap = false)
            }
        }
    }
}
