package com.salarytracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.ui.unit.dp
import com.salarytracker.data.Reconciliation
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.ArrowButton
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.MonthlyTrendChart
import com.salarytracker.ui.components.ScreenHeader
import com.salarytracker.ui.formatRupees
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** "Yearly Overview": calendar-year totals, monthly bar chart, average / highest / lowest. */
@Composable
fun ReportsScreen(viewModel: SalaryViewModel, onBack: () -> Unit) {
    val entries by viewModel.entries.collectAsState()
    val breakup by viewModel.breakup.collectAsState()
    val zone = remember { ZoneId.systemDefault() }
    val nowYear = remember { YearMonth.now(zone).year }
    val years = remember(entries) {
        val ys = entries.map { Reconciliation.monthOf(it.timestamp, zone).year }
        val first = ys.minOrNull() ?: nowYear
        val last = maxOf(ys.maxOrNull() ?: nowYear, nowYear)
        (first..last).toList()
    }
    var picked by remember { mutableStateOf<Int?>(null) }
    val year = picked?.takeIf { it in years } ?: nowYear
    val idx = years.indexOf(year)

    val months = remember(entries, breakup, year) {
        (1..12).map { Reconciliation.summarize(entries, breakup, YearMonth.of(year, it), zone) }
    }
    val withData = months.filter { it.count > 0 }
    val totalEarnings = withData.sumOf { it.received }
    val totalDeductions = if (breakup.gross > 0.0) withData.sumOf { it.itemized } else 0.0
    val values: List<Double?> = months.map { if (it.count > 0) it.received else null }
    val labels = (1..12).map { Month.of(it).getDisplayName(TextStyle.SHORT, Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader(title = "Yearly Overview", onBack = onBack)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArrowButton(Icons.Rounded.ChevronLeft, "Previous year", idx > 0) {
                if (idx > 0) picked = years[idx - 1]
            }
            Text(
                year.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            ArrowButton(Icons.Rounded.ChevronRight, "Next year", idx in 0 until years.size - 1) {
                if (idx in 0 until years.size - 1) picked = years[idx + 1]
            }
        }

        if (withData.isEmpty()) {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "No salary recorded in " + year + ".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Total Earnings", formatRupees(totalEarnings), Modifier.weight(1f))
                StatTile(
                    "Total Deductions",
                    if (breakup.gross > 0.0) formatRupees(totalDeductions) else "-",
                    Modifier.weight(1f)
                )
            }
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Monthly Trend",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    MonthlyTrendChart(
                        values = values,
                        labels = labels,
                        description = "Money received per month in " + year
                    )
                }
            }
            val received = withData.map { it.received }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Avg Monthly", formatRupees(received.average()), Modifier.weight(1f))
                StatTile("Highest", formatRupees(received.max()), Modifier.weight(1f))
                StatTile("Lowest", formatRupees(received.min()), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    BentoCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1
            )
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
