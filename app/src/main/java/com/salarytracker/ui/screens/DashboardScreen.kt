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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.salarytracker.data.SalaryEntry
import com.salarytracker.ui.PasteOutcome
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.HatchedProgress
import com.salarytracker.ui.components.PillButton
import com.salarytracker.ui.components.PillTabs
import com.salarytracker.ui.formatDate
import com.salarytracker.ui.formatRupees
import com.salarytracker.ui.theme.NeonLime
import com.salarytracker.ui.theme.NeonLimeDim
import kotlin.math.roundToInt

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
    val entries by viewModel.entries.collectAsState()
    val total by viewModel.total.collectAsState()
    val senders by viewModel.senders.collectAsState()
    val breakup by viewModel.breakup.collectAsState()
    var tabIndex by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var messageOk by remember { mutableStateOf(true) }
    var expandedKey by remember { mutableStateOf<String?>(null) }
    var addingSender by remember { mutableStateOf(false) }
    var newSender by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    // Count-up animation for the big total (Double-safe: animates a 0..1 fraction)
    var fromTotal by remember { mutableStateOf(0.0) }
    var toTotal by remember { mutableStateOf(0.0) }
    val frac = remember { Animatable(1f) }
    LaunchedEffect(total) {
        fromTotal = fromTotal + (toTotal - fromTotal) * frac.value
        toTotal = total
        frac.snapTo(0f)
        frac.animateTo(1f, tween(700))
    }
    val shownTotal = fromTotal + (toTotal - fromTotal) * frac.value

    // Progress = latest credit vs the monthly gross the user typed into Settings (none built in)
    val gross = breakup.gross
    val latest = entries.firstOrNull()?.amount
    val progress = if (latest == null || gross <= 0.0) 0f else (latest / gross).toFloat().coerceIn(0f, 1f)
    val caption = when {
        gross <= 0.0 && latest == null -> "Add your salary breakup in Settings"
        gross <= 0.0 -> "Latest " + formatRupees(latest!!) + " \u2022 add your salary breakup in Settings"
        latest == null -> "Monthly salary " + formatRupees(gross) + " \u2022 nothing added yet"
        else -> "Latest " + formatRupees(latest) + " of " + formatRupees(gross) +
            " (" + (latest / gross * 100).roundToInt() + "%)"
    }
    // How much the company took = typed gross - latest credit
    val tookLine: String? = if (gross > 0.0 && latest != null) {
        val diff = gross - latest
        if (diff >= 0.0) {
            var s = "Company took " + formatRupees(diff)
            if (breakup.totalDeductions > 0.0) {
                s += " \u2022 listed deductions " + formatRupees(breakup.totalDeductions)
            }
            s
        } else {
            "Received " + formatRupees(-diff) + " more than your breakup"
        }
    } else null

    fun submit(text: String) {
        val outcome = viewModel.addFromText(text)
        message = when (outcome) {
            is PasteOutcome.Added -> "Added " + formatRupees(outcome.amount)
            PasteOutcome.Duplicate -> "Already added"
            PasteOutcome.NoAmount -> "No amount found (needs Rs / INR / \u20B9 before the number)"
            PasteOutcome.LooksLikeDebit -> "This looks like a debit, not a salary credit"
        }
        messageOk = outcome is PasteOutcome.Added
        if (outcome is PasteOutcome.Added || outcome == PasteOutcome.Duplicate) input = ""
    }

    val visibleEntries = if (tabIndex == 0) entries.take(5) else entries

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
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
                PillButton(
                    text = "Settings",
                    icon = Icons.Rounded.Settings,
                    filled = false,
                    onClick = onOpenSettings,
                    horizontalPadding = 18.dp,
                    verticalPadding = 12.dp
                )
            }
        }

        // ---- Hero: big total ----
        item {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = formatRupees(shownTotal),
                        fontSize = 54.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    HatchedProgress(progress = progress)
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (tookLine != null) {
                        Text(
                            text = tookLine,
                            style = MaterialTheme.typography.bodyLarge,
                            color = NeonLime
                        )
                    }
                }
            }
        }

        // ---- Import messages by sender (names typed in by the user, no presets) ----
        item {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = NeonLime,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Import messages by sender",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Add who paid you, then tap the name to fetch their SMS",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        senders.forEach { name ->
                            PillButton(
                                text = name,
                                filled = false,
                                onClick = { onOpenImport(name) },
                                horizontalPadding = 18.dp,
                                verticalPadding = 10.dp
                            )
                        }
                        PillButton(
                            text = "Add sender",
                            icon = Icons.Rounded.Add,
                            filled = senders.isEmpty(),
                            onClick = { addingSender = !addingSender },
                            horizontalPadding = 18.dp,
                            verticalPadding = 10.dp
                        )
                    }
                    AnimatedVisibility(
                        visible = addingSender,
                        enter = fadeIn(tween(250)) + expandVertically(tween(250)),
                        exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f))
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                if (newSender.isEmpty()) {
                                    Text(
                                        "Sender name, e.g. your employer",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                                    )
                                }
                                BasicTextField(
                                    value = newSender,
                                    onValueChange = { newSender = it },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(NeonLimeDim)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PillButton(
                                    text = "Save",
                                    onClick = {
                                        viewModel.addSender(newSender)
                                        newSender = ""
                                        addingSender = false
                                    },
                                    horizontalPadding = 20.dp,
                                    verticalPadding = 10.dp
                                )
                                PillButton(
                                    text = "Cancel",
                                    filled = false,
                                    onClick = {
                                        newSender = ""
                                        addingSender = false
                                    },
                                    horizontalPadding = 20.dp,
                                    verticalPadding = 10.dp
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---- Paste card ----
        item {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            "Paste salary SMS",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (input.isEmpty()) {
                                Text(
                                    "Paste the message here\u2026",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                                )
                            }
                            BasicTextField(
                                value = input,
                                onValueChange = { input = it; message = null },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(NeonLimeDim)
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ContentPaste,
                            contentDescription = "Paste from clipboard",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable {
                                    val clip = clipboard.getText()?.text
                                    if (clip.isNullOrBlank()) {
                                        message = "Clipboard is empty"
                                        messageOk = false
                                    } else {
                                        input = clip
                                        message = null
                                    }
                                }
                                .padding(6.dp)
                        )
                    }
                }
            }
        }

        // ---- Buttons + status message ----
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PillButton(
                        text = "Paste & add",
                        icon = Icons.Rounded.Add,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val clip = clipboard.getText()?.text
                            if (clip.isNullOrBlank()) {
                                message = "Clipboard is empty"
                                messageOk = false
                            } else {
                                submit(clip)
                            }
                        }
                    )
                    PillButton(
                        text = "Add typed",
                        icon = Icons.Outlined.Keyboard,
                        filled = false,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (input.isBlank()) {
                                message = "Type or paste a message first"
                                messageOk = false
                            } else {
                                submit(input)
                            }
                        }
                    )
                }
                AnimatedVisibility(
                    visible = message != null,
                    enter = fadeIn(tween(250)) + expandVertically(tween(250)),
                    exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (messageOk) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                            contentDescription = null,
                            tint = if (messageOk) NeonLime else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = message.orEmpty(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground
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
                        "Nothing saved yet. Copy your salary SMS and tap \"Paste & add\", or add a sender above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun EntryCard(
    entry: SalaryEntry,
    expanded: Boolean,
    onToggle: () -> Unit,
    onRemove: () -> Unit
) {
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(NeonLime.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Work,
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
                    formatDate(entry.timestamp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = entry.rawMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillButton(
                    text = "Remove",
                    filled = false,
                    onClick = onRemove,
                    horizontalPadding = 14.dp,
                    verticalPadding = 8.dp
                )
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Show full message",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggle)
                        .padding(6.dp)
                )
            }
        }
    }
}
