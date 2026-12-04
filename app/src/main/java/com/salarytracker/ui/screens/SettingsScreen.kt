package com.salarytracker.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.salarytracker.data.AppLinks
import com.salarytracker.data.Breakup
import com.salarytracker.data.UpdateRepository
import com.salarytracker.data.UpdateState
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.HatchedProgress
import com.salarytracker.ui.components.PillButton
import com.salarytracker.ui.components.PillTabs
import com.salarytracker.ui.components.ScreenHeader
import com.salarytracker.ui.formatRupees
import com.salarytracker.ui.theme.NeonLime
import com.salarytracker.ui.theme.NeonLimeDim

@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SalaryViewModel = viewModel()) {
    val breakup by viewModel.breakup.collectAsState()
    var tab by remember { mutableIntStateOf(0) }

    // Salary breakup edit mode (one Edit button in the card header edits every amount at once).
    // Drafts are strings in the same order as breakup.earnings / breakup.deductions.
    var editing by remember { mutableStateOf(false) }
    var editError by remember { mutableStateOf<String?>(null) }
    val earningDrafts = remember { mutableStateListOf<String>() }
    val deductionDrafts = remember { mutableStateListOf<String>() }

    val startEdit: () -> Unit = {
        earningDrafts.clear()
        earningDrafts.addAll(breakup.earnings.map { formatPlainAmount(it.monthly) })
        deductionDrafts.clear()
        deductionDrafts.addAll(breakup.deductions.map { formatPlainAmount(it.monthly) })
        editError = null
        editing = true
    }
    val cancelEdit: () -> Unit = {
        editing = false
        editError = null
    }
    val saveEdit: () -> Unit = {
        val earnings = earningDrafts.map { parseAmount(it) }
        val deductions = deductionDrafts.map { parseAmount(it) }
        if (earnings.any { it == null } || deductions.any { it == null }) {
            editError = "Enter a valid amount (0 or more) in every field"
        } else if (viewModel.updateBreakupAmounts(earnings.filterNotNull(), deductions.filterNotNull())) {
            editing = false
            editError = null
        } else {
            editError = "Could not save. Please try again"
        }
    }
    val onEditAmount: (Boolean, Int, String) -> Unit = { deduction, index, value ->
        val list = if (deduction) deductionDrafts else earningDrafts
        if (index in list.indices) list[index] = value
        editError = null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { ScreenHeader(title = "Settings", onBack = onBack) }

        item {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Salary breakup",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (tab == 0 && !editing) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit salary breakup",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button, onClick = startEdit)
                                    .padding(12.dp)
                            )
                        }
                    }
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
                        if (t == 0) {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                MonthlyBreakup(
                                    breakup = breakup,
                                    editing = editing,
                                    earningDrafts = earningDrafts,
                                    deductionDrafts = deductionDrafts,
                                    error = editError,
                                    onEditAmount = onEditAmount,
                                    onSave = saveEdit,
                                    onCancel = cancelEdit
                                )
                                // Unpaid-leave calendar (hidden while editing amounts)
                                if (!editing) LeaveCalendarSection(viewModel, breakup)
                            }
                        } else {
                            AnnualBreakup(breakup)
                        }
                    }
                }
            }
        }

        item {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Enter the amounts from your offer letter or payslip. Home compares them with your latest credit to show how much the company took.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        item { UpdateCard() }

        item { AboutCard() }
    }
}

// ---------------------------------------------------------------- update checker

@Composable
private fun UpdateCard() {
    val context = LocalContext.current
    val repo = remember { UpdateRepository.getInstance(context) }
    val state by repo.state.collectAsState()
    var hint by remember { mutableStateOf<String?>(null) }
    val updateReady = state is UpdateState.Available || state is UpdateState.Downloading ||
        state is UpdateState.ReadyToInstall

    BentoCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "App update",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (updateReady) {
                    Text(
                        "Update available",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = NeonLime
                    )
                }
            }
            Text(
                "Installed: v" + repo.installedVersionName + " (" + repo.installedVersionCode + ")",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            when (val s = state) {
                is UpdateState.Idle -> {
                    PillButton(
                        text = "Check for updates",
                        onClick = { repo.check(false) },
                        horizontalPadding = 20.dp,
                        verticalPadding = 12.dp
                    )
                }
                is UpdateState.Checking -> {
                    Text(
                        "Checking GitHub…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                is UpdateState.UpToDate -> {
                    Text(
                        "You have the latest version.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    PillButton(
                        text = "Check again",
                        filled = false,
                        onClick = { repo.check(false) },
                        horizontalPadding = 20.dp,
                        verticalPadding = 12.dp
                    )
                }
                is UpdateState.Available -> {
                    Text(
                        "Version " + (s.release.versionName ?: "?") + " is available (code " +
                            (s.release.versionCode ?: 0L) + ")",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (s.release.notes.isNotBlank()) {
                        Text(
                            s.release.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 8,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    PillButton(
                        text = "Download update",
                        onClick = { repo.download(s.release) },
                        horizontalPadding = 20.dp,
                        verticalPadding = 12.dp
                    )
                }
                is UpdateState.Downloading -> {
                    Text(
                        "Downloading… " + s.percent + "%",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HatchedProgress(progress = s.percent / 100f)
                }
                is UpdateState.ReadyToInstall -> {
                    Text(
                        "Downloaded and verified. Android will ask you to confirm the install.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    PillButton(
                        text = "Install update",
                        onClick = { hint = repo.install() },
                        horizontalPadding = 20.dp,
                        verticalPadding = 12.dp
                    )
                    if (hint != null) {
                        Text(
                            hint.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                is UpdateState.Error -> {
                    Text(
                        s.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    PillButton(
                        text = "Try again",
                        filled = false,
                        onClick = { repo.check(false) },
                        horizontalPadding = 20.dp,
                        verticalPadding = 12.dp
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- about

private fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        // no browser / Instagram app installed: nothing to open
    }
}

@Composable
private fun AboutCard() {
    val context = LocalContext.current
    val repo = remember { UpdateRepository.getInstance(context) }
    val latest by repo.latest.collectAsState()
    val appName = remember { context.applicationInfo.loadLabel(context.packageManager).toString() }
    val latestText = latest.let { r ->
        if (r == null) "Not checked yet"
        else r.title + (if (r.versionName != null) " • v" + r.versionName else "") +
            (if (r.versionCode != null) " (" + r.versionCode + ")" else "")
    }

    BentoCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "About",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            BreakupRow("Application", appName)
            BreakupRow("Installed version", "v" + repo.installedVersionName)
            BreakupRow("Version code", repo.installedVersionCode.toString())
            BreakupRow("Developer", AppLinks.OWNER)
            Text(
                "Tracks your salary credits from SMS, pasted messages or manual entries, and compares them with your salary breakup.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            BreakupDivider()
            Text(
                "Repository",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            BreakupRow("Name", AppLinks.REPO)
            BreakupRow("Owner", AppLinks.OWNER)
            BreakupRow("Latest release", latestText)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PillButton(
                    text = "GitHub",
                    filled = false,
                    onClick = { openLink(context, AppLinks.REPO_URL) },
                    horizontalPadding = 18.dp,
                    verticalPadding = 10.dp
                )
                PillButton(
                    text = "Releases",
                    filled = false,
                    onClick = { openLink(context, AppLinks.RELEASES_URL) },
                    horizontalPadding = 18.dp,
                    verticalPadding = 10.dp
                )
                PillButton(
                    text = "Instagram",
                    filled = false,
                    onClick = { openLink(context, AppLinks.INSTAGRAM_URL) },
                    horizontalPadding = 18.dp,
                    verticalPadding = 10.dp
                )
            }
        }
    }
}

// ---------------------------------------------------------------- salary breakup

/**
 * Monthly breakup. View mode: fixed rows (no per-row icons, no add/remove). The single pencil in the
 * card header (see [SettingsScreen]) switches the whole section to edit mode: every earning and
 * deduction amount becomes an input at once, names stay fixed, and Save writes all of them in one
 * go ([SalaryViewModel.updateBreakupAmounts]) while Cancel throws the drafts away.
 */
@Composable
private fun MonthlyBreakup(
    breakup: Breakup,
    editing: Boolean,
    earningDrafts: List<String>,
    deductionDrafts: List<String>,
    error: String?,
    onEditAmount: (deduction: Boolean, index: Int, value: String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader("Earnings")
        if (breakup.earnings.isEmpty()) EmptyHint("No earnings added")
        breakup.earnings.forEachIndexed { i, item ->
            if (editing) {
                AmountEditRow(item.name, earningDrafts.getOrElse(i) { "" }) { onEditAmount(false, i, it) }
            } else {
                BreakupRow(item.name, formatRupees(item.monthly))
            }
        }
        BreakupDivider()
        BreakupRow("Sub Total", formatRupees(breakup.gross), bold = true)
        Spacer(Modifier.height(6.dp))
        SectionHeader("Deductions")
        if (breakup.deductions.isEmpty()) EmptyHint("No deductions added")
        breakup.deductions.forEachIndexed { i, item ->
            if (editing) {
                AmountEditRow(item.name, deductionDrafts.getOrElse(i) { "" }) { onEditAmount(true, i, it) }
            } else {
                BreakupRow(item.name, "-" + formatRupees(item.monthly))
            }
        }
        BreakupRow("Total Deductions", "-" + formatRupees(breakup.totalDeductions), bold = true)
        BreakupDivider()
        BreakupRow("Net Pay", formatRupees(breakup.netPay), bold = true, accent = true)
        if (editing) {
            if (error != null) {
                Text(
                    error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    text = "Save",
                    onClick = onSave,
                    horizontalPadding = 20.dp,
                    verticalPadding = 10.dp
                )
                PillButton(
                    text = "Cancel",
                    filled = false,
                    onClick = onCancel,
                    horizontalPadding = 20.dp,
                    verticalPadding = 10.dp
                )
            }
        }
    }
}

@Composable
private fun AnnualBreakup(breakup: Breakup) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader("Earnings")
        if (breakup.earnings.isEmpty()) EmptyHint("Add earnings in the Monthly tab")
        breakup.earnings.forEach { BreakupRow(it.name, formatRupees(it.monthly * 12)) }
        BreakupDivider()
        BreakupRow("Annual total", formatRupees(breakup.gross * 12), bold = true, accent = true)
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
    )
}

/** 6500.0 -> "6500", 6500.5 -> "6500.5" (no trailing .0 cluttering the edit field). */
private fun formatPlainAmount(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

/** Draft text -> amount, or null when it is not a finite number of 0 or more. */
private fun parseAmount(text: String): Double? =
    text.replace(",", "").trim().toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }

@Composable
private fun InputBox(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(NeonLimeDim)
        )
    }
}

/** Edit-mode row: fixed label on the left, amount input on the right. */
@Composable
private fun AmountEditRow(label: String, value: String, onChange: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        InputBox(
            value = value,
            onChange = onChange,
            placeholder = "0",
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.width(132.dp)
        )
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
