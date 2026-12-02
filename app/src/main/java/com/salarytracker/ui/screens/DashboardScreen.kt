package com.salarytracker.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.salarytracker.data.SalaryEntry
import com.salarytracker.data.SalaryParser
import com.salarytracker.data.UpdateRepository
import com.salarytracker.data.UpdateState
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.HatchedProgress
import com.salarytracker.ui.components.PillButton
import com.salarytracker.ui.components.PillTabs
import com.salarytracker.ui.components.StableAmountText
import com.salarytracker.ui.formatDate
import com.salarytracker.ui.formatRupees
import com.salarytracker.ui.theme.NeonLime
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private sealed class Route {
    object Home : Route()
    object Settings : Route()
    /** sender = a name the user typed in; the SMS body/address must contain it. */
    data class Import(val sender: String) : Route()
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
                onOpenImport = { route = Route.Import(it) }
            )
            Route.Settings -> SettingsScreen(onBack = { route = Route.Home }, viewModel = viewModel)
            is Route.Import -> ImportScreen(
                viewModel = viewModel,
                sender = current.sender,
                onBack = { route = Route.Home }
            )
        }
    }
}

@Composable
private fun HomeScreen(
    viewModel: SalaryViewModel,
    onOpenSettings: () -> Unit,
    onOpenImport: (String) -> Unit
) {
    val context = LocalContext.current
    val entries by viewModel.entries.collectAsState()
    val total by viewModel.total.collectAsState()
    val breakup by viewModel.breakup.collectAsState()
    var tabIndex by remember { mutableIntStateOf(0) }
    var expandedKey by remember { mutableStateOf<String?>(null) }
    var showSheet by remember { mutableStateOf(false) }

    // Quiet update check once per app launch; only a small dot on Settings shows the result.
    val updates = remember { UpdateRepository.getInstance(context) }
    val updateState by updates.state.collectAsState()
    LaunchedEffect(Unit) { updates.check(true) }
    val updateAvailable = updateState is UpdateState.Available ||
        updateState is UpdateState.Downloading || updateState is UpdateState.ReadyToInstall

    BackHandler(enabled = showSheet) { showSheet = false }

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

    // Latest payout vs the monthly gross the user typed into Settings (none built in)
    val gross = breakup.gross
    val latestEntry = entries.firstOrNull()
    val monthLabel = if (latestEntry == null) "" else
        SimpleDateFormat("MMM", Locale.getDefault()).format(Date(latestEntry.timestamp))
    val progress = if (latestEntry == null || gross <= 0.0) 0f
    else (latestEntry.amount / gross).toFloat().coerceIn(0f, 1f)

    val caption = if (latestEntry == null) {
        if (gross <= 0.0) "Add your salary breakup in Settings"
        else "Monthly salary " + formatRupees(gross) + " \u2022 nothing added yet"
    } else if (gross <= 0.0) {
        "Latest " + formatRupees(latestEntry.amount) + " \u2022 add your salary breakup in Settings"
    } else {
        monthLabel + " payout: " + formatRupees(latestEntry.amount) + " of " + formatRupees(gross) +
            " (" + (latestEntry.amount / gross * 100).roundToInt() + "%)"
    }

    // Deductions = typed gross - latest payout; itemized = deductions typed on that payout (else Settings list)
    val deductionsLine: String? = if (latestEntry != null && gross > 0.0) {
        val diff = gross - latestEntry.amount
        if (diff >= 0.0) {
            val itemized = if (latestEntry.deductionTotal > 0.0) latestEntry.deductionTotal
            else breakup.totalDeductions
            var s = "Deductions: " + formatRupees(diff)
            if (itemized > 0.0) s += " (" + formatRupees(itemized) + " itemized)"
            s
        } else {
            "Received " + formatRupees(latestEntry.amount - gross) + " more than your breakup"
        }
    } else null

    val visibleEntries = if (tabIndex == 0) entries.take(5) else entries

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ---- Header: label + Settings ----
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
                    Box {
                        PillButton(
                            text = "Settings",
                            icon = Icons.Rounded.Settings,
                            filled = false,
                            onClick = onOpenSettings,
                            horizontalPadding = 18.dp,
                            verticalPadding = 12.dp
                        )
                        if (updateAvailable) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 8.dp, end = 12.dp)
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(NeonLime)
                            )
                        }
                    }
                }
            }

            // ---- Hero: big total ----
            item {
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            StableAmountText(
                                text = totalText,
                                fontSize = if (totalText.length > 11) 44.sp else 54.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Cumulative salary (All-time)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        HatchedProgress(progress = progress)
                        Text(
                            text = caption,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (deductionsLine != null) {
                            Text(
                                text = deductionsLine,
                                style = MaterialTheme.typography.bodyLarge,
                                color = NeonLime
                            )
                        }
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

            // ---- Entries ----
            items(
                visibleEntries,
                key = { "${it.timestamp}-${it.amount}-${it.rawMessage.hashCode()}" }
            ) { entry ->
                val key = "${entry.timestamp}-${entry.amount}-${entry.rawMessage.hashCode()}"
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                    exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
                ) {
                    EntryCard(
                        entry = entry,
                        expanded = expandedKey == key,
                        onToggle = { expandedKey = if (expandedKey == key) null else key },
                        onRemove = { viewModel.remove(entry) }
                    )
                }
            }

            if (entries.isEmpty()) {
                item {
                    BentoCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Nothing saved yet. Tap \"Add salary\" to paste a salary SMS, import by sender, or enter it manually.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        // ---- Floating Add salary button ----
        PillButton(
            text = "Add salary",
            icon = Icons.Rounded.Add,
            onClick = { showSheet = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
            horizontalPadding = 22.dp,
            verticalPadding = 16.dp
        )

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
    }
}

/** Tap the card to expand / collapse the full message. Remove lives in the ⋮ menu. */
@Composable
private fun EntryCard(
    entry: SalaryEntry,
    expanded: Boolean,
    onToggle: () -> Unit,
    onRemove: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    // Source = payer named in the SMS, else the saved sender/source (manual entries use what the user typed)
    val source = SalaryParser.details(entry.rawMessage).payer ?: entry.sender
    BentoCard(modifier = Modifier.fillMaxWidth(), onClick = onToggle) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(NeonLime.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = NeonLime,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    formatRupees(entry.amount),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    source,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    formatDate(entry.timestamp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                if (entry.deductionTotal > 0.0) {
                    Text(
                        "Deductions -" + formatRupees(entry.deductionTotal),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Text(
                    text = entry.rawMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Box {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "More options",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { menuOpen = true }
                        .padding(8.dp)
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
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
