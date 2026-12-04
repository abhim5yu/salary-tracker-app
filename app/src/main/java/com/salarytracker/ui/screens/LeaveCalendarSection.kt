package com.salarytracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.salarytracker.data.Attendance
import com.salarytracker.data.Breakup
import com.salarytracker.data.DayStatus
import com.salarytracker.data.Reconciliation
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.PillButton
import com.salarytracker.ui.formatRupees
import com.salarytracker.ui.theme.NeonLime
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val LopTint = Color(0xFFFF6B5D)
private const val LOP_NAME = "Loss of Pay"

/**
 * Unpaid-leave calendar shown inside Settings -> Salary breakup (Monthly tab). Tap a date to mark or
 * unmark it as Unpaid Leave; Sundays are locked (grayed out, paid company holidays) and never count.
 * With no leave marked nothing is deducted: the breakup above (gross and the standard deductions)
 * stands as it is. With leave marked, per-day deduction = gross / calendar days in the month, times
 * the marked days (maths: [Attendance.summarizeMonth], shared with the Attendance screen and its
 * marks in [com.salarytracker.data.AttendanceRepository]). The amount can then be added to that
 * month's payout as ONE itemized "Loss of Pay" deduction, which is where Home's Itemized deductions
 * come from; it is never added automatically.
 */
@Composable
fun LeaveCalendarSection(viewModel: SalaryViewModel, breakup: Breakup) {
    val records by viewModel.attendance.collectAsState()
    val entries by viewModel.entries.collectAsState()
    val zone = remember { ZoneId.systemDefault() }
    var month by remember { mutableStateOf(YearMonth.now()) }

    // Sundays are paid holidays: even a stale mark saved on a Sunday elsewhere is not counted here.
    val counted = remember(records) { records.filterKeys { it.dayOfWeek != DayOfWeek.SUNDAY } }
    val summary = remember(counted, month, breakup) {
        Attendance.summarizeMonth(counted, month, breakup.gross)
    }
    val target = remember(entries, month) {
        entries.filter { Reconciliation.monthOf(it.timestamp, zone) == month }.maxByOrNull { it.timestamp }
    }
    val label = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
    val hasLeave = summary.lopUnits > 0.0

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outline)
        )
        Text(
            "Unpaid leave",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = "Previous month",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { month = month.minusMonths(1) }
                    .padding(12.dp)
            )
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Next month",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { month = month.plusMonths(1) }
                    .padding(12.dp)
            )
        }

        LeaveGrid(
            month = month,
            records = records,
            onToggle = { date ->
                val next = if (records[date] == DayStatus.UNPAID_LEAVE) null else DayStatus.UNPAID_LEAVE
                viewModel.setAttendance(date, next)
            }
        )
        Text(
            "Tap a date to mark Unpaid Leave, tap again to clear it. Sundays are paid company holidays.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary
        )

        if (!hasLeave) {
            Text(
                "No leave marked for " + label + ": salary uses the gross and standard deductions above only.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        } else if (breakup.gross <= 0.0) {
            LeaveRow("Unpaid leave days", summary.unpaidLeaveDays.toString())
            Text(
                "Add your earnings above to see the per-day deduction.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        } else {
            LeaveRow("Per-day deduction", formatRupees(summary.dailyRate))
            LeaveRow("Unpaid leave days", summary.unpaidLeaveDays.toString())
            if (summary.halfDays > 0) {
                LeaveRow("Half days (from Attendance)", summary.halfDays.toString())
            }
            LeaveRow(LOP_NAME, "-" + formatRupees(summary.lopAmount), accent = true, bold = true)
            LeaveRow("Net pay after leave", formatRupees(breakup.netPay - summary.lopAmount), bold = true)
            Text(
                "Per day = gross \u00f7 " + summary.totalDaysInMonth + " days in " + label +
                    ". Some employers divide by working days only - check your payslip.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            when {
                target == null -> Text(
                    "No payout recorded for " + label + " yet. Add it on Home, then add the Loss of Pay here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                target.deductions.any { it.name.equals(LOP_NAME, ignoreCase = true) } -> Text(
                    "Loss of Pay is already in this payout's itemized deductions. Change it from View details on Home.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NeonLime
                )
                else -> PillButton(
                    text = "Add to itemized deductions",
                    onClick = { viewModel.applyAdjustment(target.id, LOP_NAME, summary.lopAmount) },
                    horizontalPadding = 20.dp,
                    verticalPadding = 12.dp
                )
            }
        }
    }
}

@Composable
private fun LeaveGrid(
    month: YearMonth,
    records: Map<LocalDate, DayStatus>,
    onToggle: (LocalDate) -> Unit
) {
    val totalDays = month.lengthOfMonth()
    // Monday=1..Sunday=7; % 7 makes Sunday=0, so the grid starts on Sunday.
    val leadingBlanks = month.atDay(1).dayOfWeek.value % 7
    val rows = (leadingBlanks + totalDays + 6) / 7

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                Text(
                    d,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        for (r in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (c in 0 until 7) {
                    val dayNum = r * 7 + c - leadingBlanks + 1
                    if (dayNum in 1..totalDays) {
                        val date = month.atDay(dayNum)
                        LeaveDayCell(
                            day = dayNum,
                            date = date,
                            unpaid = records[date] == DayStatus.UNPAID_LEAVE,
                            onClick = { onToggle(date) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Box(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaveDayCell(
    day: Int,
    date: LocalDate,
    unpaid: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sunday = date.dayOfWeek == DayOfWeek.SUNDAY
    val base = modifier
        .aspectRatio(1f)
        .clip(RoundedCornerShape(10.dp))
    if (sunday) {
        Box(
            modifier = base
                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.03f))
                .semantics { contentDescription = "Sunday $day, paid holiday" },
            contentAlignment = Alignment.Center
        ) {
            Text(
                day.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
            )
        }
    } else {
        Box(
            modifier = base
                .background(
                    if (unpaid) LopTint.copy(alpha = 0.28f)
                    else MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)
                )
                .semantics {
                    contentDescription = "Day $day, " + (if (unpaid) "unpaid leave" else "not marked")
                }
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                day.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (unpaid) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun LeaveRow(label: String, value: String, accent: Boolean = false, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = if (accent) LopTint else MaterialTheme.colorScheme.onSurface
        )
    }
}
