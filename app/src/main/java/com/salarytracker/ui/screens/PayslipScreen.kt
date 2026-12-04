package com.salarytracker.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salarytracker.data.Attendance
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.PillTabs
import com.salarytracker.ui.components.ScreenHeader
import com.salarytracker.ui.formatRupees
import com.salarytracker.ui.theme.NeonLime
import java.time.YearMonth

/** "Salary Breakdown": the typed breakup, Monthly / Annual, with Net Pay. Pencil opens Settings to edit. */
@Composable
fun PayslipScreen(viewModel: SalaryViewModel, onBack: () -> Unit, onEdit: () -> Unit) {
    val breakup by viewModel.breakup.collectAsState()
    val attendance by viewModel.attendance.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    val mult = if (tab == 0) 1.0 else 12.0
    val nowMonth = remember { YearMonth.now() }
    val lop = remember(attendance, breakup) { Attendance.summarizeMonth(attendance, nowMonth, breakup.gross) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScreenHeader(title = "Salary Breakdown", onBack = onBack)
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

        PillTabs(
            options = listOf("Monthly", "Annually"),
            selectedIndex = tab,
            onSelected = { tab = it }
        )

        if (breakup.gross <= 0.0) {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "No salary breakup yet. Tap the pencil to add it in Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        } else {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LineHeader("Earnings", formatRupees(breakup.gross * mult))
                    breakup.earnings.forEach { Line(it.name, formatRupees(it.monthly * mult)) }
                }
            }
            if (breakup.deductions.isNotEmpty()) {
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LineHeader("Deductions", "-" + formatRupees(breakup.totalDeductions * mult))
                        breakup.deductions.forEach { Line(it.name, "-" + formatRupees(it.monthly * mult)) }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NeonLime, RoundedCornerShape(20.dp))
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Net Pay", style = MaterialTheme.typography.titleMedium, color = NeonLime)
                Text(
                    formatRupees(breakup.netPay * mult),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = NeonLime
                )
            }
            if (tab == 0 && lop.lopUnits > 0.0) {
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            "Loss of Pay (" + lopDaysText(lop.lopUnits) + ") this month: -" +
                                formatRupees(lop.lopAmount) + ". Expected pay after LOP: " +
                                formatRupees(Attendance.expectedPay(attendance, nowMonth, breakup)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LineHeader(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun Line(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
