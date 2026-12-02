package com.salarytracker.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salarytracker.data.SalaryBreakup
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.PillTabs
import com.salarytracker.ui.components.ScreenHeader
import com.salarytracker.ui.formatRupees
import com.salarytracker.ui.theme.NeonLime

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { ScreenHeader(title = "Settings", onBack = onBack) }

        item {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        "Salary breakup",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    PillTabs(
                        options = listOf("Monthly", "Annually"),
                        selectedIndex = tab,
                        onSelected = { tab = it }
                    )
                    Crossfade(
                        targetState = tab,
                        animationSpec = tween(250),
                        label = "breakupTab"
                    ) { t ->
                        if (t == 0) MonthlyBreakup() else AnnualBreakup()
                    }
                }
            }
        }

        item {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Net pay does not include taxes or other deductions (if any).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        "Income and tax liability are computed as per the New Tax Regime.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyBreakup() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader("Earnings")
        SalaryBreakup.earnings.forEach { BreakupRow(it.name, formatRupees(it.monthly)) }
        BreakupDivider()
        BreakupRow("Sub Total", formatRupees(SalaryBreakup.monthlyGross), bold = true)
        Spacer(Modifier.height(6.dp))
        SectionHeader("Deductions")
        SalaryBreakup.deductions.forEach { BreakupRow(it.name, "-" + formatRupees(it.monthly)) }
        BreakupRow("Total Deductions", "-" + formatRupees(SalaryBreakup.totalDeductions), bold = true)
        BreakupDivider()
        BreakupRow("Net Pay", formatRupees(SalaryBreakup.netPay), bold = true, accent = true)
    }
}

@Composable
private fun AnnualBreakup() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader("Earnings")
        SalaryBreakup.earnings.forEach { BreakupRow(it.name, formatRupees(it.monthly * 12)) }
        BreakupRow("Others", formatRupees(0.0))
        BreakupDivider()
        BreakupRow("Regular salary", formatRupees(SalaryBreakup.annualRegular), bold = true)
        BreakupRow("Others (outside breakup)", formatRupees(SalaryBreakup.ANNUAL_OTHERS))
        BreakupRow("My Salary", formatRupees(SalaryBreakup.annualTotal), bold = true, accent = true)
    }
}

@Composable
private fun SectionHeader(title: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Amount (INR)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
private fun BreakupRow(
    label: String,
    amount: String,
    bold: Boolean = false,
    accent: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = amount,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = if (accent) NeonLime else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun BreakupDivider() {
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outline)
    )
}
