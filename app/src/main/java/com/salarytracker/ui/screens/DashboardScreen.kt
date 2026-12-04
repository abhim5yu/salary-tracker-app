package com.salarytracker.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.salarytracker.data.Attendance
import com.salarytracker.data.DayStatus
import com.salarytracker.data.MonthSummary
import com.salarytracker.data.Reconciliation
import com.salarytracker.data.SalaryEntry
import com.salarytracker.data.SalaryParser
import com.salarytracker.data.UpdateRepository
import com.salarytracker.data.UpdateState
import com.salarytracker.data.YearSummary
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.ArrowButton
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.PillButton
import com.salarytracker.ui.components.PillTabs
import com.salarytracker.ui.components.SheetField
import com.salarytracker.ui.components.StableAmountText
import com.salarytracker.ui.formatDate
import com.salarytracker.ui.formatRupees
import com.salarytracker.ui.theme.NeonLime
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private sealed class Route {
    object Home : Route()
    object Settings : Route()
    /** sender = a name the user typed in; the SMS body/address must contain it. */
    data class Import(val sender: String) : Route()
    data class Detail(val entryId: String) : Route()
    data class Attendance(val month: YearMonth) : Route()
    /** Read-only "Salary Breakdown" for one month (Quick Access -> Payslip). */
    data class Payslip(val month: YearMonth) : Route()
    /** "Yearly Overview": FY totals + monthly trend chart (Quick Access -> Reports). */
    object Reports : Route()
}

@Composable
fun DashboardScreen(viewModel: SalaryViewModel = viewModel()) {
    var route by remember { mutableStateOf<Route>(Route.Home) }

    BackHandler(enabled = route != Route.Home) { route = Route.Home }

    Crossfade(
        targetState = route,
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        animationSpec = tween(250),
        label = "route"
    ) { current ->
        when (current) {
            Route.Home -> HomeScreen(
                viewModel = viewModel,
                onOpenSettings = { route = Route.Settings },
                onOpenImport = { route = Route.Import(it) },
                onOpenDetail = { route = Route.Detail(it) },
                onOpenAttendance = { route = Route.Attendance(it) },
                onOpenPayslip = { route = Route.Payslip(it) },
                onOpenReports = { route = Route.Reports }
            )
            Route.Settings -> SettingsScreen(onBack = { route = Route.Home }, viewModel = viewModel)
            is Route.Import -> ImportScreen(
                viewModel = viewModel,
                sender = current.sender,
                onBack = { route = Route.Home }
            )
            is Route.Detail -> TransactionDetailScreen(
                viewModel = viewModel,
                entryId = current.entryId,
                onBack = { route = Route.Home }
            )
            is Route.Attendance -> AttendanceScreen(
                viewModel = viewModel,
                initialMonth = current.month,
                onBack = { route = Route.Home }
            )
            is Route.Payslip -> PayslipScreen(
                viewModel = viewModel,
                month = current.month,
                onBack = { route = Route.Home },
                onEdit = { route = Route.Settings }
            )
            Route.Reports -> ReportsScreen(
                viewModel = viewModel,
                onBack = { route = Route.Home }
            )
        }
    }
}

@Composable
private fun HomeScreen(
    viewModel: SalaryViewModel,
    onOpenSettings: () -> Unit,
    onOpenImport: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenAttendance: (YearMonth) -> Unit,
    onOpenPayslip: (YearMonth) -> Unit,
    onOpenReports: () -> Unit
) {
    val context = LocalContext.current
    val entries by viewModel.entries.collectAsState()
    val total by viewModel.total.collectAsState()
    val breakup by viewModel.breakup.collectAsState()
    val attendance by viewModel.attendance.collectAsState()
    var tabIndex by remember { mutableIntStateOf(0) }
    var expandedKey by remember { mutableStateOf<String?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var showDiscrepancySheet by remember { mutableStateOf(false) }
    var pickedMonth by remember { mutableStateOf<YearMonth?>(null) }

    // Quiet update check once per app launch; only a small dot on Settings shows the result.
    val updates = remember { UpdateRepository.getInstance(context) }
    val updateState by updates.state.collectAsState()
    LaunchedEffect(Unit) { updates.check(true) }
    val updateAvailable = updateState is UpdateState.Available ||
        updateState is UpdateState.Downloading || updateState is UpdateState.ReadyToInstall

    BackHandler(enabled = showSheet || showDiscrepancySheet) { showSheet = false; showDiscrepancySheet = false }

    // Count-up for the big total. Starts from the current value (no re-count when coming back to Home),
    // counts whole rupees only (no flickering decimals) and settles on the exact amount.
    var fromTotal by remember { mutableStateOf(total) }
    var toTotal by remember { mutableStateOf(total) }
    val frac = remember { Animatable(1f) }
    LaunchedEffect(total) {
        if (total != toTotal) {
            fromTotal = fromTotal + (toTotal - fromTotal) * frac.value
            toTotal = total
            frac.snapTo(0f)
            frac.animateTo(1f, tween(700))
        }
    }
    val shownTotal = fromTotal + (toTotal - fromTotal) * frac.value
    val totalText = if (frac.value < 1f) formatRupees(shownTotal.roundToLong().toDouble())
    else formatRupees(total)

    // Month selector: from the first salary to the current month. Default = month of the latest salary.
    val zone = remember { ZoneId.systemDefault() }
    val nowMonth = remember { YearMonth.now(zone) }
    val months = remember(entries) { Reconciliation.monthRange(entries, nowMonth, zone) }
    val latestMonth = entries.firstOrNull()?.let { Reconciliation.monthOf(it.timestamp, zone) }
    val month = pickedMonth?.takeIf { it in months } ?: latestMonth ?: nowMonth
    val monthIndex = months.indexOf(month)
    val summary = remember(entries, breakup, month) { Reconciliation.summarize(entries, breakup, month, zone) }
    val monthLabel = month.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()))

    // All history: Financial Year selector (1 Apr - 31 Mar) + a search box filtering by amount/source/date.
    val years = remember(entries) { Reconciliation.financialYearRange(entries, nowMonth, zone) }
    var pickedYear by remember { mutableStateOf<Int?>(null) }
    val fyYear = pickedYear?.takeIf { it in years } ?: years.lastOrNull() ?: Reconciliation.financialYearOf(nowMonth)
    val yearSummary = remember(entries, breakup, fyYear) {
        Reconciliation.summarizeFinancialYear(entries, breakup, fyYear, zone)
    }
    var historySearch by remember { mutableStateOf("") }

    val visibleEntries = if (tabIndex == 0) {
        entries.take(5)
    } else {
        val inYear = entries.filter { Reconciliation.financialYearOf(Reconciliation.monthOf(it.timestamp, zone)) == fyYear }
        val q = historySearch.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) {
            inYear
        } else {
            inYear.filter { e ->
                formatRupees(e.amount).lowercase(Locale.getDefault()).contains(q) ||
                    e.sender.lowercase(Locale.getDefault()).contains(q) ||
                    (SalaryParser.details(e.rawMessage).payer?.lowercase(Locale.getDefault())?.contains(q) == true) ||
                    formatDate(e.timestamp).lowercase(Locale.getDefault()).contains(q)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Add salary now lives in the header (next to Settings), so the list uses the full height
        // and the button can never sit on top of a card or its text.
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // ---- Header: label + Add salary + Settings ----
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .rotate(45f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(NeonLime)
                            )
                            Spacer(Modifier.width(14.dp))
                            Text(
                                "Total salary",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PillButton(
                                text = "Add salary",
                                icon = Icons.Rounded.Add,
                                onClick = { showSheet = true },
                                horizontalPadding = 16.dp,
                                verticalPadding = 10.dp
                            )
                            Box(
                                modifier = Modifier.semantics(mergeDescendants = true) {
                                    if (updateAvailable) stateDescription = "Update available"
                                }
                            ) {
                                // Plain 48dp settings icon (no pill) to match the "Total salary" mockup header.
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button, onClick = onOpenSettings)
                                        .padding(12.dp)
                                )
                                if (updateAvailable) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 6.dp, end = 6.dp)
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(NeonLime)
                                    )
                                }
                            }
                        }
                    }
                }

                // ---- Next Month Estimate: attendance-aware projection of next month's net pay ----
                if (breakup.gross > 0.0) {
                    item {
                        val nextMonth = (latestMonth ?: nowMonth).plusMonths(1)
                        val estimate = Attendance.expectedPay(attendance, nextMonth, breakup)
                        NextMonthEstimateCard(
                            monthLabel = nextMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
                            amount = estimate,
                            onClick = { onOpenPayslip(nextMonth) }
                        )
                    }
                }

                // ---- Hero: all-time total of money received in the bank ----
                item {
                    BentoCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            StableAmountText(
                                text = totalText,
                                fontSize = if (totalText.length > 11) 44.sp else 54.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Received in bank, all-time (not gross)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                // ---- Selected month: gross, deductions, received, reconciliation (or empty state) ----
                if (entries.isEmpty()) {
                    item {
                        BentoCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text(
                                    "No salary records yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "Paste a salary SMS, import it by sender, or type it in. Then add your salary breakup in Settings to see how much was deducted.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                PillButton(
                                    text = "Add salary",
                                    icon = Icons.Rounded.Add,
                                    onClick = { showSheet = true },
                                    horizontalPadding = 20.dp,
                                    verticalPadding = 12.dp
                                )
                            }
                        }
                    }
                } else {
                    item {
                        MonthCard(
                            s = summary,
                            attendance = attendance,
                            canPrev = monthIndex > 0,
                            canNext = monthIndex in 0 until months.size - 1,
                            onPrev = { if (monthIndex > 0) pickedMonth = months[monthIndex - 1] },
                            onNext = { if (monthIndex in 0 until months.size - 1) pickedMonth = months[monthIndex + 1] },
                            onReviewDifference = { showDiscrepancySheet = true },
                            onMarkAttendance = { onOpenAttendance(summary.month) }
                        )
                    }

                    // ---- LOP banner: shown only when the selected month has unpaid-leave/half-day marks ----
                    // (plain val, not `remember` - this builder lambda isn't a @Composable scope)
                    val lopDays = Attendance.summarizeMonth(attendance, month, summary.gross).lopUnits
                    if (lopDays > 0.0) {
                        item {
                            LopBanner(days = lopDays, onClick = { onOpenAttendance(month) })
                        }
                    }
                }

                // ---- Quick Access: Attendance, Payslip (this month's Salary Breakdown), Reports ----
                item {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Quick Access",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            QuickAccessTile(
                                icon = Icons.Rounded.CalendarMonth,
                                label = "Attendance",
                                onClick = { onOpenAttendance(month) },
                                modifier = Modifier.weight(1f)
                            )
                            QuickAccessTile(
                                icon = Icons.Outlined.Description,
                                label = "Payslip",
                                onClick = { onOpenPayslip(month) },
                                modifier = Modifier.weight(1f)
                            )
                            QuickAccessTile(
                                icon = Icons.Rounded.BarChart,
                                label = "Reports",
                                onClick = onOpenReports,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // ---- Latest / All history ----
                item {
                    PillTabs(
                        options = listOf("Latest", "All history"),
                        icons = listOf(Icons.Outlined.Schedule, Icons.Outlined.History),
                        selectedIndex = tabIndex,
                        onSelected = { tabIndex = it }
                    )
                }

                // ---- All history extras: Financial Year selector, year totals, search ----
                if (tabIndex == 1 && entries.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                years.forEach { y ->
                                    PillButton(
                                        text = "FY " + y.toString() + "-" + ((y + 1) % 100).toString().padStart(2, '0'),
                                        filled = y == fyYear,
                                        onClick = { pickedYear = y },
                                        horizontalPadding = 14.dp,
                                        verticalPadding = 8.dp
                                    )
                                }
                            }
                            FinancialYearCard(yearSummary)
                            SheetField(
                                historySearch,
                                { historySearch = it },
                                "Search by amount, source or date"
                            )
                            if (visibleEntries.isEmpty()) {
                                Text(
                                    "No transactions match this search in FY " + yearSummary.label + ".",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }

                // ---- Entries ----
                items(
                    visibleEntries,
                    key = { it.id }
                ) { entry ->
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                        exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
                    ) {
                        EntryCard(
                            entry = entry,
                            expanded = expandedKey == entry.id,
                            onToggle = { expandedKey = if (expandedKey == entry.id) null else entry.id },
                            onRemove = { viewModel.remove(entry) },
                            onOpenDetail = { onOpenDetail(entry.id) }
                        )
                    }
                }
            }
        }

        // ---- Scrim + Add Salary sheet ----
        AnimatedVisibility(
            visible = showSheet,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showSheet = false }
            )
        }
        AnimatedVisibility(
            visible = showSheet,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(280)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(200))
        ) {
            AddSalarySheet(
                viewModel = viewModel,
                onOpenImport = onOpenImport,
                onDismiss = { showSheet = false }
            )
        }

        // ---- Scrim + Discrepancy resolver sheet ----
        AnimatedVisibility(
            visible = showDiscrepancySheet,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showDiscrepancySheet = false }
            )
        }
        AnimatedVisibility(
            visible = showDiscrepancySheet,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(280)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(200))
        ) {
            DiscrepancySheet(
                summary = summary,
                monthLabel = monthLabel,
                onApply = { entryId, name, signedAmount ->
                    viewModel.applyAdjustment(entryId, name, signedAmount)
                },
                onDismiss = { showDiscrepancySheet = false }
            )
        }
    }
}

/**
 * "Next Month Estimate": [Attendance.expectedPay] for the month after the latest saved payout (or
 * after the current month if nothing is saved yet). A projection only - it reads the typed breakup
 * and any attendance marks already set for that month, nothing else; it is never a guarantee of what
 * will actually be credited. Tapping it opens the read-only Payslip ("Salary Breakdown") for that month.
 */
@Composable
private fun NextMonthEstimateCard(monthLabel: String, amount: Double, onClick: () -> Unit) {
    BentoCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Next Month Estimate",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(monthLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    formatRupees(amount),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    color = NeonLime
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

/** One Quick Access tile: icon + label, opens [onClick]. */
@Composable
private fun QuickAccessTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BentoCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

/**
 * "N days LOP applied": shown on Home when the selected month has any Unpaid Leave / Half Day
 * attendance marks, so the gap between the typed breakup and "Expected Pay" is never silent.
 * Tapping it opens the Attendance calendar for that month.
 */
@Composable
private fun LopBanner(days: Double, onClick: () -> Unit) {
    val text = if (days == days.toLong().toDouble()) {
        val n = days.toLong()
        (if (n == 1L) "1 day LOP applied" else n.toString() + " days LOP applied")
    } else {
        days.toString() + " days LOP applied"
    }
    BentoCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(imageVector = Icons.Rounded.CalendarMonth, contentDescription = null, tint = NeonLime)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

/**
 * One month: a gap bar showing where the gross went (received / itemized deductions / unexplained),
 * then gross, deductions and expected pay tiles. When an unexplained amount exists it gets its own
 * lime-outlined panel (amount + Review difference) - the one loud element on the card. The detailed
 * rows (Expected net, Received in bank, Itemized on this month's payouts) stay tucked behind a
 * collapsed "Show details" row. "Mark attendance" opens the Attendance calendar for this month.
 */
@Composable
private fun MonthCard(
    s: MonthSummary,
    attendance: Map<LocalDate, DayStatus>,
    canPrev: Boolean,
    canNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onReviewDifference: () -> Unit,
    onMarkAttendance: () -> Unit
) {
    val label = s.month.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()))
    var detailsExpanded by remember(s.month) { mutableStateOf(false) }
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ArrowButton(Icons.Rounded.ChevronLeft, "Previous month", canPrev, onPrev)
                    Text(
                        label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    ArrowButton(Icons.Rounded.ChevronRight, "Next month", canNext, onNext)
                }
                Text(
                    text = if (s.count == 1) "1 payout" else s.count.toString() + " payouts",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1
                )
            }

            PillButton(
                text = "Mark attendance",
                icon = Icons.Rounded.CalendarMonth,
                filled = false,
                onClick = onMarkAttendance,
                horizontalPadding = 16.dp,
                verticalPadding = 8.dp
            )

            if (s.count == 0) {
                Text(
                    "No salary recorded for " + label + ".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else if (!s.hasBreakup) {
                Metric("Received", formatRupees(s.received), Modifier.fillMaxWidth())
                Text(
                    "Add your salary breakup in Settings to compare it with what you received.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else {
                Text(
                    text = "Received " + formatRupees(s.received) + " of " + formatRupees(s.gross) +
                        " gross (" + (s.received / s.gross * 100).roundToInt() + "%)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SalaryGapBar(received = s.received, gross = s.gross, unexplained = s.unexplained)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Metric("Total Salary", formatRupees(s.gross), Modifier.weight(1f))
                    Metric("Deductions", "-" + formatRupees(s.itemized), Modifier.weight(1f))
                    // Expected Pay = this month's breakup Net Pay (gross - configured deductions),
                    // reduced by the attendance-based Loss of Pay for this same month - same idea as
                    // Attendance.expectedPay, computed from MonthSummary's own fields since it has no
                    // Breakup reference of its own.
                    val lop = Attendance.summarizeMonth(attendance, s.month, s.gross).lopAmount
                    Metric("Expected Pay", formatRupees(Reconciliation.round2(s.expectedNet - lop)), Modifier.weight(1f))
                }

                val diff = s.difference
                val matches = abs(diff) < 0.005
                // An unexplained amount exists whenever the gap is not (fully) itemized - this is what
                // drives the Unexplained panel and its Review difference button.
                val hasUnexplained = abs(s.unexplained) >= 0.005
                val diffText = if (diff > 0.005) formatRupees(diff) + " less than expected"
                else if (diff < -0.005) formatRupees(-diff) + " more than expected"
                else "Matches the expected salary"

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hasUnexplained) {
                        // The one loud element: lime outline, big amount, action inside.
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .border(1.5.dp, NeonLime, RoundedCornerShape(20.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp)
                                ) {
                                    Text(
                                        "Unexplained",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        diffText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Text(
                                    formatRupees(s.unexplained),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 26.sp,
                                    color = NeonLime,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            PillButton(
                                text = "Review difference",
                                onClick = onReviewDifference,
                                horizontalPadding = 18.dp,
                                verticalPadding = 10.dp
                            )
                        }
                    } else {
                        ReconRow("Difference", diffText, accent = matches)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button) { detailsExpanded = !detailsExpanded }
                            .semantics { stateDescription = if (detailsExpanded) "Expanded" else "Collapsed" },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (detailsExpanded) "Hide details" else "Show details",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        val rotation by animateFloatAsState(if (detailsExpanded) 180f else 0f, label = "chevron")
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp).rotate(rotation)
                        )
                    }

                    AnimatedVisibility(
                        visible = detailsExpanded,
                        enter = fadeIn(tween(200)) + expandVertically(tween(200)),
                        exit = fadeOut(tween(150)) + shrinkVertically(tween(150))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (hasUnexplained) {
                                ReconRow("Difference", diffText, accent = matches)
                            }
                            ReconRow("Expected net (gross − listed deductions)", formatRupees(s.expectedNet))
                            ReconRow("Received in bank", formatRupees(s.received))
                            if (!matches || abs(s.categorised) >= 0.005) {
                                ReconRow("Itemized on this month's payouts", formatRupees(s.categorised))
                            }
                            if (hasUnexplained) {
                                Text(
                                    "Unexplained amounts are not counted as deductions until you categorise them.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Where this month's gross went: received (solid lime), itemized deductions (grey) and unexplained
 * (lime outline). Segment sizes are proportional; the explained part is whatever of the gap is not
 * unexplained, so the three always add up to the gross (or to the received amount if that is higher).
 * Presentation only - the numbers come straight from [MonthSummary].
 */
@Composable
private fun SalaryGapBar(received: Double, gross: Double, unexplained: Double) {
    val rec = received.coerceAtLeast(0.0)
    val unex = unexplained.coerceAtLeast(0.0)
    val explained = (gross - rec - unex).coerceAtLeast(0.0)
    if (rec + explained + unex <= 0.0) return
    val summaryText = "Of " + formatRupees(gross) + " gross: " + formatRupees(rec) + " received, " +
        formatRupees(explained) + " itemized deductions, " + formatRupees(unex) + " unexplained"
    val grey = MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .semantics { contentDescription = summaryText },
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (rec > 0.005) {
                Box(
                    modifier = Modifier
                        .weight(rec.toFloat())
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(NeonLime)
                )
            }
            if (explained > 0.005) {
                Box(
                    modifier = Modifier
                        .weight(explained.toFloat())
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(grey)
                )
            }
            if (unex > 0.005) {
                Box(
                    modifier = Modifier
                        .weight(unex.toFloat())
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .border(1.5.dp, NeonLime, RoundedCornerShape(7.dp))
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendItem("Received", NeonLime, outlined = false)
            if (explained > 0.005) LegendItem("Deductions", grey, outlined = false)
            if (unex > 0.005) LegendItem("Unexplained", NeonLime, outlined = true)
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color, outlined: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .then(
                    if (outlined) Modifier.border(1.5.dp, color, CircleShape)
                    else Modifier.background(color)
                )
        )
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1
        )
    }
}

/** Compact totals for one financial year (Apr-Mar), used above the All History list. */
@Composable
private fun FinancialYearCard(y: YearSummary) {
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("FY " + y.label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    if (y.count == 1) "1 payout" else y.count.toString() + " payouts",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (y.count == 0) {
                Text(
                    "No salary recorded for this financial year.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Metric("Received", formatRupees(y.received), Modifier.weight(1f))
                    if (y.hasBreakup) Metric("Gross", formatRupees(y.gross), Modifier.weight(1f))
                }
                if (y.hasBreakup) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Metric("Itemized deductions", "-" + formatRupees(y.itemized), Modifier.weight(1f))
                        Metric(
                            "Unexplained",
                            formatRupees(y.unexplained),
                            Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Label + amount. The amount stays on one line and shrinks (down to 11sp) instead of wrapping or
 * clipping when a tile is narrow (small phones, large font sizes, lakh-sized amounts).
 */
@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    var valueSize by remember(value) { mutableStateOf(16.sp) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontSize = valueSize,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            onTextLayout = { result ->
                if (result.didOverflowWidth && valueSize.value > 11f) {
                    valueSize = (valueSize.value * 0.92f).sp
                }
            }
        )
    }
}

@Composable
private fun ReconRow(label: String, value: String, accent: Boolean = false, emphasize: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Text(
            value,
            style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Normal,
            color = if (accent) NeonLime else MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Tap the card to expand / collapse the full message. Remove and View details live in the ⋮ menu. */
@Composable
private fun EntryCard(
    entry: SalaryEntry,
    expanded: Boolean,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
    onOpenDetail: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    // Source = payer named in the SMS, else the saved sender/source (manual entries use what the user typed)
    val source = SalaryParser.details(entry.rawMessage).payer ?: entry.sender
    BentoCard(modifier = Modifier.fillMaxWidth(), onClick = onToggle) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(NeonLime.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = NeonLime,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    formatRupees(entry.amount),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        source,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        " • " + formatDate(entry.timestamp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1
                    )
                }
                if (entry.deductionTotal > 0.0) {
                    Text(
                        "Deductions -" + formatRupees(entry.deductionTotal),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                // SMS preview: two lines with an ellipsis; tapping the card shows the whole message.
                Text(
                    text = entry.rawMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f),
                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Box {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "More options for " + formatRupees(entry.amount) + " payout",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { menuOpen = true }
                        .padding(12.dp)
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("View details") },
                        onClick = {
                            menuOpen = false
                            onOpenDetail()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Remove") },
                        onClick = {
                            menuOpen = false
                            onRemove()
                        }
                    )
                }
            }
        }
    }
}
