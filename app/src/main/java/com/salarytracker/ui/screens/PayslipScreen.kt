package com.salarytracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salarytracker.data.Attendance
import com.salarytracker.data.Reconciliation
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.PillTabs
import com.salarytracker.ui.components.ScreenHeader
import com.salarytracker.ui.formatRupees
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Read-only "Salary Breakdown" for one month: earnings, deductions (the typed breakup, plus one
 * "Other Deductions" line for whatever the user has itemized on that month's payouts - e.g. a Loss
 * of Pay adjustment applied from the leave calendar or the discrepancy resolver), and Net Pay.
 *
 * Net Pay here is the typed breakup's STANDARD monthly net pay (gross - configured deductions only) -
 * it is deliberately NOT reduced by "Other Deductions" or by attendance, so it always matches what
 * Settings -> Salary breakup shows; the actual bank credit is shown separately underneath so the gap
 * is never hidden (same "never silently classify" rule the rest of the app follows). Editing only
 * happens in Settings -> Salary breakup (the pencil here just opens it) - there is no second,
 * duplicate edit form on this screen.
 */
@Composable
fun PayslipScreen(
    viewModel: SalaryViewModel,
    month: YearMonth,
    onBack: () -> Unit,
    onEdit: () -> Unit
) {
    val breakup by viewModel.breakup.collectAsState()
    val entries by viewModel.entries.collectAsState()
    val attendance by viewModel.attendance.collectAsState()
    val zone = remember { ZoneId.systemDefault() }
    var tabIndex by remember { mutableIntStateOf(0) } // 0 = Monthly, 1 = Annually

    val summary = remember(entries, breakup, month) { Reconciliation.summarize(entries, breakup, month, zone) }
    val attendanceSummary = remember(attendance, breakup, month) {
        Attendance.summarizeMonth(attendance, month, breakup.gross)
    }
    val lopDays = attendanceSummary.lopUnits
    val monthLabel = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
    val hasBreakup = breakup.gross > 0.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScreenHeader("Salary Breakdown", onBack)
                    if (hasBreakup) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit salary breakup",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onEdit)
                                .padding(12.dp)
                        )
                    }
                }
            }

            item {
                PillTabs(
                    options = listOf("Monthly", "Annually"),
                    selectedIndex = tabIndex,
                    onSelected = { tabIndex = it }
                )
            }

            if (!hasBreakup) {
                item {
                    BentoCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No salary breakup typed yet. Add your earnings and deductions in Settings to see a breakdown here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            } else if (tabIndex == 0) {
                item {
                    BentoCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(monthLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)

                            SectionTotal("Earnings", formatRupees(breakup.gross))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                breakup.earnings.forEach { LineRow(it.name, formatRupees(it.monthly)) }
                            }

                            SectionTotal("Deductions", formatRupees(summary.itemized))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                breakup.deductions.forEach { LineRow(it.name, "-" + formatRupees(it.monthly)) }
                                if (summary.categorised > 0.0) {
                                    LineRow("Other Deductions", "-" + formatRupees(summary.categorised))
                                }
                            }

                            BentoCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Net Pay", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Text(formatRupees(breakup.netPay), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                            }

                            if (lopDays > 0.0) {
                                Text(
                                    "Loss of Pay (" + (if (lopDays == lopDays.toLong().toDouble()) lopDays.toLong().toString() else lopDays.toString()) +
                                        " days) included in deductions.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Text(
                                if (summary.count > 0) "Received in bank: " + formatRupees(summary.received)
                                else "No payout recorded for " + monthLabel + " yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            } else {
                // Annual tab: nominal yearly figures = each typed monthly amount x 12. Read-only,
                // same as Settings -> Salary breakup's own Annual tab - no new calculation here.
                item {
                    BentoCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            SectionTotal("Earnings", formatRupees(breakup.gross * 12))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                breakup.earnings.forEach { LineRow(it.name, formatRupees(it.monthly * 12)) }
                            }
                            SectionTotal("Deductions", formatRupees(breakup.totalDeductions * 12))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                breakup.deductions.forEach { LineRow(it.name, "-" + formatRupees(it.monthly * 12)) }
                            }
                            BentoCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Net Pay (Annual)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Text(formatRupees(breakup.netPay * 12), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTotal(label: String, total: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(total, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun LineRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
