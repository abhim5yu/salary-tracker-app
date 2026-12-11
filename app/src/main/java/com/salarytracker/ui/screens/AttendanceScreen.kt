package com.salarytracker.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.salarytracker.data.Attendance
import com.salarytracker.data.DayStatus
import com.salarytracker.data.Reconciliation
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.PillButton
import com.salarytracker.ui.components.ScreenHeader
import com.salarytracker.ui.formatRupees
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val LopTint = Color(0xFFFF6B5D)

/**
 * A monthly attendance calendar: tap a day to mark or clear Unpaid Leave (LOP), hold it to choose
 * Paid Leave, Half Day, Unpaid Leave or Holiday (Present is the default and needs no mark). Shows the resulting day counts and, once a
 * salary breakup is typed in Settings, an estimated Loss of Pay amount, which can be applied to
 * that month's payout the same way the Review difference resolver does (one itemized item,
 * requires a tap to confirm, never touches any other month or the breakup itself).
 */
@Composable
fun AttendanceScreen(
    viewModel: SalaryViewModel,
    initialMonth: YearMonth,
    onBack: () -> Unit
) {
    val entries by viewModel.entries.collectAsState()
    val breakup by viewModel.breakup.collectAsState()
    val records by viewModel.attendance.collectAsState()
    val zone = remember { ZoneId.systemDefault() }
    var month by remember { mutableStateOf(initialMonth) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var targetEntryId by remember { mutableStateOf<String?>(null) }
    var applied by remember { mutableStateOf<String?>(null) }

    val summary = remember(records, month, breakup) { Attendance.summarizeMonth(records, month, breakup.gross) }
    val monthEntries = remember(entries, month) {
        entries.filter { Reconciliation.monthOf(it.timestamp, zone) == month }
    }
    val monthLabel = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeader(title = "Attendance", onBack = onBack)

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
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { month = month.minusMonths(1); applied = null }
                    .padding(10.dp)
            )
            Text(
                monthLabel,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Next month",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { month = month.plusMonths(1); applied = null }
                    .padding(10.dp)
            )
        }

        BentoCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Tap a date to mark or clear Unpaid Leave. Hold for more options.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                CalendarGrid(
                    month = month,
                    records = records,
                    onDayClick = { date ->
                        viewModel.setAttendance(date, if (records[date] == null) DayStatus.UNPAID_LEAVE else null)
                        applied = null
                    },
                    onDayLongClick = { selectedDate = it }
                )
                Legend()
            }
        }

        BentoCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("This month", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                SummaryRow("Present (unmarked)", summary.presentDays.toString())
                SummaryRow("Paid Leave", summary.paidLeaveDays.toString())
                SummaryRow("Half Day", summary.halfDays.toString())
                SummaryRow("Unpaid Leave (LOP)", summary.unpaidLeaveDays.toString(), accent = summary.unpaidLeaveDays > 0)
                SummaryRow("Holiday", summary.holidayDays.toString())
                if (breakup.gross > 0.0) {
                    Text(
                        "Estimated from gross ÷ " + summary.totalDaysInMonth + " days in " + monthLabel + " = " +
                            formatRupees(summary.dailyRate) + " per day. Some employers divide by working days only - check your payslip.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    SummaryRow("Estimated Loss of Pay", formatRupees(summary.lopAmount), accent = summary.lopAmount > 0.0, bold = true)
                } else {
                    Text(
                        "Add your salary breakup in Settings to estimate how much Unpaid Leave/Half Day costs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        if (breakup.gross > 0.0 && summary.lopAmount > 0.0) {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Apply to this month's payout",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (monthEntries.isEmpty()) {
                        Text(
                            "No payout recorded for " + monthLabel + " yet - add one first, then come back here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else {
                        if (targetEntryId == null || monthEntries.none { it.id == targetEntryId }) {
                            targetEntryId = monthEntries.first().id
                        }
                        if (monthEntries.size > 1) {
                            Text(
                                "This month has " + monthEntries.size + " payouts - choose which one:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            monthEntries.forEach { e ->
                                PillButton(
                                    text = formatRupees(e.amount) + " • " + e.sender,
                                    filled = targetEntryId == e.id,
                                    onClick = { targetEntryId = e.id },
                                    horizontalPadding = 14.dp,
                                    verticalPadding = 8.dp
                                )
                            }
                        }
                        PillButton(
                            text = "Apply " + formatRupees(summary.lopAmount) + " as Loss of Pay",
                            onClick = {
                                val id = targetEntryId
                                if (id != null && viewModel.applyAdjustment(id, "Loss of Pay", summary.lopAmount)) {
                                    applied = "Applied " + formatRupees(summary.lopAmount) + " as Loss of Pay for " + monthLabel + "."
                                }
                            },
                            horizontalPadding = 20.dp,
                            verticalPadding = 12.dp
                        )
                        if (applied != null) {
                            Text(applied.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    if (selectedDate != null) {
        val date = selectedDate!!
        AlertDialog(
            onDismissRequest = { selectedDate = null },
            title = { Text(date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DayStatus.values().forEach { status ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setAttendance(date, status)
                                    selectedDate = null
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(statusColor(status))
                            ) {}
                            Text(
                                status.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(start = 10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.setAttendance(date, null); selectedDate = null }) { Text("Clear mark") }
            },
            dismissButton = {
                TextButton(onClick = { selectedDate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CalendarGrid(
    month: YearMonth,
    records: Map<LocalDate, DayStatus>,
    onDayClick: (LocalDate) -> Unit,
    onDayLongClick: (LocalDate) -> Unit
) {
    val totalDays = month.lengthOfMonth()
    val firstDay = month.atDay(1)
    // DayOfWeek is Monday=1..Sunday=7; % 7 makes Sunday=0, so the grid starts on Sunday.
    val leadingBlanks = firstDay.dayOfWeek.value % 7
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
                        DayCell(
                            day = dayNum,
                            status = records[date],
                            onClick = { onDayClick(date) },
                            onLongClick = { onDayLongClick(date) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Column(modifier = Modifier.weight(1f)) {}
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayCell(
    day: Int,
    status: DayStatus?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (status == null) MaterialTheme.colorScheme.secondary.copy(alpha = 0.06f) else statusColor(status))
            .combinedClickable(
                onClickLabel = "Mark or clear leave",
                onLongClickLabel = "Show leave options",
                onLongClick = onLongClick,
                onClick = onClick
            ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            day.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun statusColor(status: DayStatus?): Color = when (status) {
    null, DayStatus.PRESENT -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.06f)
    DayStatus.PAID_LEAVE -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    DayStatus.HALF_DAY -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    DayStatus.UNPAID_LEAVE -> LopTint.copy(alpha = 0.28f)
    DayStatus.HOLIDAY -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
}

@Composable
private fun Legend() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(DayStatus.PAID_LEAVE, DayStatus.HALF_DAY, DayStatus.UNPAID_LEAVE, DayStatus.HOLIDAY).forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(statusColor(s))
                ) {}
                Text(
                    s.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, accent: Boolean = false, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
        Text(
            value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = if (accent) LopTint else MaterialTheme.colorScheme.onSurface
        )
    }
}
