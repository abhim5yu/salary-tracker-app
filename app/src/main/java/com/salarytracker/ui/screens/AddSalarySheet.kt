package com.salarytracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.salarytracker.data.BreakupItem
import com.salarytracker.ui.PasteOutcome
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.PillButton
import com.salarytracker.ui.formatRupees
import com.salarytracker.ui.theme.NeonLime
import com.salarytracker.ui.theme.NeonLimeDim
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF14160C)

/** Bottom sheet: Paste & add from clipboard / Import by SMS sender / Enter manually. */
@Composable
fun AddSalarySheet(
    viewModel: SalaryViewModel,
    onOpenImport: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val senders by viewModel.senders.collectAsState()
    val clipboard = LocalClipboardManager.current
    var manual by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var addingSender by remember { mutableStateOf(false) }
    var newSender by remember { mutableStateOf("") }

    fun pasteFromClipboard() {
        val clip = clipboard.getText()?.text
        if (clip.isNullOrBlank()) {
            message = "Clipboard is empty"
            return
        }
        when (val outcome = viewModel.addFromText(clip)) {
            is PasteOutcome.Added -> onDismiss()
            PasteOutcome.Duplicate -> message = "Already added"
            PasteOutcome.NoAmount -> message = "No amount found (needs Rs / INR / \u20B9 before the number)"
            PasteOutcome.LooksLikeDebit -> message = "This looks like a debit, not a salary credit"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .imePadding()
            .heightIn(max = 620.dp)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (manual) "Enter manually" else "Add Salary",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss)
                    .padding(8.dp)
            )
        }

        if (manual) {
            ManualForm(viewModel = viewModel, onBack = { manual = false }, onDone = onDismiss)
        } else {
            OptionCard(
                icon = Icons.Outlined.ContentPaste,
                title = "Paste & add from clipboard",
                subtitle = "Adds the salary SMS you last copied",
                highlighted = true,
                onClick = { pasteFromClipboard() }
            )
            OptionCard(
                icon = Icons.Outlined.ChatBubbleOutline,
                title = "Import by SMS sender",
                subtitle = "Saved senders. Tap a name to fetch its SMS"
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    senders.forEach { name ->
                        PillButton(
                            text = name,
                            filled = false,
                            onClick = {
                                onDismiss()
                                onOpenImport(name)
                            },
                            horizontalPadding = 16.dp,
                            verticalPadding = 8.dp
                        )
                    }
                    PillButton(
                        text = "Add sender",
                        icon = Icons.Rounded.Add,
                        filled = senders.isEmpty(),
                        onClick = { addingSender = !addingSender },
                        horizontalPadding = 16.dp,
                        verticalPadding = 8.dp
                    )
                }
                AnimatedVisibility(
                    visible = addingSender,
                    enter = fadeIn(tween(250)) + expandVertically(tween(250)),
                    exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SheetField(newSender, { newSender = it }, "Sender name, e.g. your employer")
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PillButton(
                                text = "Save",
                                onClick = {
                                    viewModel.addSender(newSender)
                                    newSender = ""
                                    addingSender = false
                                },
                                horizontalPadding = 18.dp,
                                verticalPadding = 8.dp
                            )
                            PillButton(
                                text = "Cancel",
                                filled = false,
                                onClick = {
                                    newSender = ""
                                    addingSender = false
                                },
                                horizontalPadding = 18.dp,
                                verticalPadding = 8.dp
                            )
                        }
                    }
                }
            }
            OptionCard(
                icon = Icons.Outlined.Keyboard,
                title = "Enter manually",
                subtitle = "Type salary amount, date, and deductions",
                onClick = { manual = true }
            )
            if (message != null) {
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ManualForm(viewModel: SalaryViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val fmt = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply { isLenient = false } }
    var amount by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(fmt.format(Date())) }
    val deductions = remember { mutableStateListOf<BreakupItem>() }
    var dName by remember { mutableStateOf("") }
    var dAmount by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SheetField(amount, { amount = it; error = null }, "Salary received (\u20B9)", KeyboardType.Decimal)
        SheetField(source, { source = it; error = null }, "Source, e.g. your employer")
        SheetField(date, { date = it; error = null }, "Date (dd/MM/yyyy)")

        Text(
            "Deductions (optional)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        deductions.forEachIndexed { i, d ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    d.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "-" + formatRupees(d.monthly),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove " + d.name,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { deductions.removeAt(i) }
                        .padding(8.dp)
                )
            }
        }
        SheetField(dName, { dName = it; error = null }, "Deduction name, e.g. PF")
        SheetField(dAmount, { dAmount = it; error = null }, "Deduction amount", KeyboardType.Decimal)
        PillButton(
            text = "Add deduction",
            icon = Icons.Rounded.Add,
            filled = false,
            onClick = {
                val v = dAmount.replace(",", "").trim().toDoubleOrNull()
                val n = dName.trim()
                if (n.isNotEmpty() && v != null && v > 0.0) {
                    deductions.add(BreakupItem(n, v))
                    dName = ""
                    dAmount = ""
                    error = null
                } else {
                    error = "Enter a deduction name and amount"
                }
            },
            horizontalPadding = 18.dp,
            verticalPadding = 10.dp
        )
        if (error != null) {
            Text(
                error.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(
                text = "Save",
                onClick = {
                    val amt = amount.replace(",", "").trim().toDoubleOrNull()
                    val parsed: Date? = try {
                        fmt.parse(date.trim())
                    } catch (e: Exception) {
                        null
                    }
                    if (amt == null || amt <= 0.0) {
                        error = "Enter the amount received"
                    } else if (parsed == null) {
                        error = "Date must look like 02/12/2026"
                    } else {
                        val now = System.currentTimeMillis()
                        val sameDay = fmt.format(Date(now)) == fmt.format(parsed)
                        val cal = Calendar.getInstance()
                        cal.time = parsed
                        cal.set(Calendar.HOUR_OF_DAY, 12)
                        cal.set(Calendar.MINUTE, 0)
                        cal.set(Calendar.SECOND, 0)
                        cal.set(Calendar.MILLISECOND, 0)
                        val ts = if (sameDay) now else cal.timeInMillis
                        if (viewModel.addManualEntry(amt, source, ts, deductions.toList())) onDone()
                        else error = "Already added"
                    }
                },
                horizontalPadding = 22.dp,
                verticalPadding = 12.dp
            )
            PillButton(
                text = "Back",
                filled = false,
                onClick = onBack,
                horizontalPadding = 22.dp,
                verticalPadding = 12.dp
            )
        }
    }
}

@Composable
private fun OptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val titleColor = if (highlighted) Ink else MaterialTheme.colorScheme.onSurface
    val subColor = if (highlighted) Ink.copy(alpha = 0.7f) else MaterialTheme.colorScheme.secondary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(if (highlighted) NeonLime else MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) Ink else NeonLime,
            modifier = Modifier.size(28.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = titleColor)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = subColor)
            content()
        }
    }
}

@Composable
private fun SheetField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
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
