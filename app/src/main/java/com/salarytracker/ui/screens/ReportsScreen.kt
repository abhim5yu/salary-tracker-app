package com.salarytracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salarytracker.data.AnnualAuditor
import com.salarytracker.data.MonthState
import com.salarytracker.data.Reconciliation
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.ArrowButton
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.MonthlyTrendChart
import com.salarytracker.ui.components.ScreenHeader
import com.salarytracker.ui.formatRupees
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * "Yearly Overview": one financial year's totals (Received, itemized Deductions) and a 12-month
 * trend chart, built entirely from [AnnualAuditor.audit] - the FY audit this app already computes
 * for every month (gross/received/deductions), so there is no second calculation path to keep in
 * sync. Uses the app's existing Financial Year (1 Apr - 31 Mar) convention, same as All History,
 * rather than a plain calendar year - a month with no payout contributes nothing (no invented data).
 */
@Composable
fun ReportsScreen(viewModel: SalaryViewModel, onBack: () -> Unit) {
    val entries by viewModel.entries.collectAsState()
    val breakup by viewModel.breakup.collectAsState()
    val zone = remember { ZoneId.systemDefault() }
    val nowMonth = remember { YearMonth.now(zone) }
    val years = remember(entries) { Reconciliation.financialYearRange(entries, nowMonth, zone) }
    var pickedYear by remember { mutableStateOf<Int?>(null) }
    val fyYear = pickedYear?.takeIf { it in years } ?: years.lastOrNull() ?: Reconciliation.financialYearOf(nowMonth)
    val yearIndex = years.indexOf(fyYear)

    val audit = remember(entries, breakup, fyYear) { AnnualAuditor.audit(entries, breakup, fyYear, nowMonth, zone) }
    val covered = audit.months.filter { it.state == MonthState.COVERED }
    val receivedValues = covered.map { it.received }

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
            item { ScreenHeader("Yearly Overview", onBack) }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArrowButton(Icons.Rounded.ChevronLeft, "Previous financial year", yearIndex > 0) {
                        if (yearIndex > 0) pickedYear = years[yearIndex - 1]
                    }
                    Text(
                        "FY " + audit.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    ArrowButton(
                        Icons.Rounded.ChevronRight,
                        "Next financial year",
                        yearIndex in 0 until years.size - 1
                    ) {
                        if (yearIndex in 0 until years.size - 1) pickedYear = years[yearIndex + 1]
                    }
                }
            }

            if (covered.isEmpty()) {
                item {
                    BentoCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No salary recorded in FY " + audit.label + " yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TotalTile(
                            icon = Icons.Rounded.BarChart,
                            label = "Total Earnings",
                            value = formatRupees(audit.received),
                            modifier = Modifier.weight(1f)
                        )
                        TotalTile(
                            icon = Icons.Rounded.PieChart,
                            label = "Total Deductions",
                            value = formatRupees(audit.expectedDeductions + audit.categorised),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    BentoCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "Monthly Trend",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val chartValues = audit.months.map { m ->
                                val label = m.month.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                                label to (if (m.state == MonthState.COVERED) m.received else 0.0)
                            }
                            MonthlyTrendChart(values = chartValues, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }

                item {
                    val avg = Reconciliation.round2(audit.received / covered.size)
                    val highest = receivedValues.max()
                    val lowest = receivedValues.min()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatTile("Avg Monthly", formatRupees(avg), Modifier.weight(1f))
                        StatTile("Highest", formatRupees(highest), Modifier.weight(1f))
                        StatTile("Lowest", formatRupees(lowest), Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TotalTile(icon: ImageVector, label: String, value: String, modifier: Modifier = Modifier) {
    BentoCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    BentoCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary, maxLines = 1)
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
