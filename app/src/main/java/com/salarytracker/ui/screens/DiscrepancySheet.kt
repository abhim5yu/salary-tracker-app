package com.salarytracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.salarytracker.data.MonthSummary
import com.salarytracker.data.SalaryEntry
import com.salarytracker.ui.components.PillButton
import com.salarytracker.ui.components.SheetField
import com.salarytracker.ui.formatRupees
import com.salarytracker.ui.theme.NeonLime
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class AdjustmentCategory(val label: String, val sign: Int, val custom: Boolean = false)

private val CATEGORIES = listOf(
    AdjustmentCategory("Loss of Pay", sign = 1),
    AdjustmentCategory("Overtime / Bonus", sign = -1),
    AdjustmentCategory("Advance Recovery", sign = 1),
    AdjustmentCategory("Professional Tax", sign = 1),
    AdjustmentCategory("Custom Adjustment", sign = 1, custom = true)
)

/**
 * Reconciliation discrepancy resolver: categorise this month's Unexplained amount by adding ONE
 * itemized item to one of this month's payouts. Shows before-and-after and requires the user to tap
 * Apply; applies to the selected month only and never changes the salary breakup or any other month.
 */
@Composable
fun DiscrepancySheet(
    summary: MonthSummary,
    monthLabel: String,
    onApply: (entryId: String, name: String, signedAmount: Double) -> Unit,
    onDismiss: () -> Unit
) {
    val targets = summary.entries
    var targetId by remember(targets) { mutableStateOf(targets.firstOrNull()?.id) }
    var category by remember { mutableStateOf<AdjustmentCategory?>(null) }
    var customName by remember { mutableStateOf("") }
    var customNegative by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val magnitude = amountText.replace(",", "").trim().toDoubleOrNull()
    val sign = if (category?.custom == true) (if (customNegative) -1 else 1) else (category?.sign ?: 1)
    val signedAmount = if (magnitude != null) sign * magnitude else null
    val before = summary.unexplained
    val after = if (signedAmount != null) before - signedAmount else null
    val name = if (category?.custom == true) customName.trim() else category?.label.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .imePadding()
            .heightIn(max = 620.dp)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Review difference", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(monthLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onDismiss).padding(8.dp)
            )
        }

        if (targets.isEmpty()) {
            Text("No payout recorded this month.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            return@Column
        }

        if (targets.size > 1) {
            Text("Apply to", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                targets.forEach { e ->
                    PillButton(
                        text = formatRupees(e.amount) + " • " + e.sender,
                        filled = targetId == e.id,
                        onClick = { targetId = e.id },
                        horizontalPadding = 14.dp,
                        verticalPadding = 8.dp
                    )
                }
            }
        }

        Text("Category", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CATEGORIES.forEach { c ->
                PillButton(
                    text = c.label,
                    filled = category == c,
                    onClick = { category = c; error = null },
                    horizontalPadding = 14.dp,
                    verticalPadding = 8.dp
                )
            }
        }

        if (category?.custom == true) {
            SheetField(customName, { customName = it; error = null }, "Adjustment name")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(text = "Reduces received", filled = !customNegative, onClick = { customNegative = false }, horizontalPadding = 14.dp, verticalPadding = 8.dp)
                PillButton(text = "Adds to received", filled = customNegative, onClick = { customNegative = true }, horizontalPadding = 14.dp, verticalPadding = 8.dp)
            }
        }

        if (category != null) {
            SheetField(amountText, { amountText = it; error = null }, "Amount (₹)", KeyboardType.Decimal)
        }

        if (category != null && magnitude != null && magnitude > 0.0 && after != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Unexplained before", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                    Text(formatRupees(before), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Unexplained after", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                    Text(formatRupees(after), style = MaterialTheme.typography.bodyMedium, color = NeonLime)
                }
            }
        }

        if (error != null) {
            Text(error.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
        }

        PillButton(
            text = "Apply",
            onClick = {
                val id = targetId
                if (id == null) {
                    error = "Choose a payout"
                } else if (category == null) {
                    error = "Choose a category"
                } else if (category?.custom == true && name.isEmpty()) {
                    error = "Enter a name for the custom adjustment"
                } else if (magnitude == null || magnitude <= 0.0) {
                    error = "Enter an amount"
                } else {
                    onApply(id, name, (signedAmount ?: 0.0))
                    onDismiss()
                }
            },
            horizontalPadding = 22.dp,
            verticalPadding = 12.dp
        )
    }
}
