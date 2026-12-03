package com.salarytracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.salarytracker.data.BreakupItem
import com.salarytracker.data.SalaryEntry
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.PillButton
import com.salarytracker.ui.components.ScreenHeader
import com.salarytracker.ui.components.SheetField
import com.salarytracker.ui.formatDate
import com.salarytracker.ui.formatRupees
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Full detail of one saved transaction: view everything about it, edit the amount/source/date and
 * itemized deductions (the only way to categorise an unexplained difference by hand), delete with
 * confirmation, and see the original imported SMS. Never changes any other entry or the typed
 * salary breakup.
 */
@Composable
fun TransactionDetailScreen(
    viewModel: SalaryViewModel,
    entryId: String,
    onBack: () -> Unit
) {
    val entries by viewModel.entries.collectAsState()
    val entry = entries.find { it.id == entryId }

    if (entry == null) {
        // Removed from elsewhere (e.g. another device session is not a thing here, but defensive anyway)
        LaunchedEffect(Unit) { onBack() }
        return
    }

    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeader(title = "Transaction", onBack = onBack)

        if (editing) {
            EditTransactionForm(
                entry = entry,
                viewModel = viewModel,
                onDone = { editing = false },
                onCancel = { editing = false }
            )
        } else {
            TransactionDetailView(entry = entry)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(text = "Edit", onClick = { editing = true }, horizontalPadding = 22.dp, verticalPadding = 12.dp)
                PillButton(
                    text = "Delete",
                    filled = false,
                    onClick = { confirmDelete = true },
                    horizontalPadding = 22.dp,
                    verticalPadding = 12.dp
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this transaction?") },
            text = { Text("This removes the " + formatRupees(entry.amount) + " payout from " + formatDate(entry.timestamp) + ". This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.remove(entry)
                    onBack()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TransactionDetailView(entry: SalaryEntry) {
    val sourceLabel = when (entry.sender) {
        "Manual" -> "Manual entry"
        "Pasted" -> "Pasted SMS"
        else -> "Imported SMS"
    }
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(formatRupees(entry.amount), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                Text("Amount received", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
            DetailRow("Source", entry.sender)
            DetailRow("Received", formatDate(entry.timestamp))
            DetailRow("Transaction source", sourceLabel)
            if (entry.deductions.isNotEmpty()) {
                Text("Itemized deductions", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                entry.deductions.forEach { d ->
                    DetailRow(d.name, (if (d.monthly < 0) "+" + formatRupees(-d.monthly) else "-" + formatRupees(d.monthly)))
                }
            }
        }
    }
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Original message", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(entry.rawMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun EditTransactionForm(
    entry: SalaryEntry,
    viewModel: SalaryViewModel,
    onDone: () -> Unit,
    onCancel: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply { isLenient = false } }
    var amount by remember { mutableStateOf(entry.amount.toString()) }
    var source by remember { mutableStateOf(entry.sender) }
    var date by remember { mutableStateOf(fmt.format(Date(entry.timestamp))) }
    val deductions = remember { mutableStateListOf<BreakupItem>().apply { addAll(entry.deductions) } }
    var dName by remember { mutableStateOf("") }
    var dAmount by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    BentoCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetField(amount, { amount = it; error = null }, "Amount received (₹)", KeyboardType.Decimal)
            SheetField(source, { source = it; error = null }, "Source")
            SheetField(date, { date = it; error = null }, "Date (dd/MM/yyyy)")

            Text("Itemized deductions", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            deductions.forEachIndexed { i, d ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(d.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.weight(1f))
                    Text(
                        if (d.monthly < 0) "+" + formatRupees(-d.monthly) else "-" + formatRupees(d.monthly),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove " + d.name,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(start = 6.dp).size(36.dp).clip(CircleShape)
                            .clickable { deductions.removeAt(i) }.padding(8.dp)
                    )
                }
            }
            SheetField(dName, { dName = it; error = null }, "Deduction name, e.g. PF")
            SheetField(dAmount, { dAmount = it; error = null }, "Amount (negative = added back, e.g. bonus)", KeyboardType.Decimal)
            PillButton(
                text = "Add item",
                icon = Icons.Rounded.Add,
                filled = false,
                onClick = {
                    val v = dAmount.replace(",", "").trim().toDoubleOrNull()
                    val n = dName.trim()
                    if (n.isNotEmpty() && v != null && v != 0.0) {
                        deductions.add(BreakupItem(n, v))
                        dName = ""; dAmount = ""; error = null
                    } else {
                        error = "Enter a name and a non-zero amount"
                    }
                },
                horizontalPadding = 18.dp,
                verticalPadding = 10.dp
            )
            if (error != null) {
                Text(error.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PillButton(
            text = "Save",
            onClick = {
                val amt = amount.replace(",", "").trim().toDoubleOrNull()
                val parsed: Date? = try { fmt.parse(date.trim()) } catch (e: Exception) { null }
                if (amt == null || amt <= 0.0) {
                    error = "Enter the amount received"
                } else if (parsed == null) {
                    error = "Date must look like 02/12/2026"
                } else {
                    val originalDateStr = fmt.format(Date(entry.timestamp))
                    val ts = if (date.trim() == originalDateStr) {
                        entry.timestamp
                    } else {
                        val now = System.currentTimeMillis()
                        if (fmt.format(Date(now)) == fmt.format(parsed)) {
                            now
                        } else {
                            val cal = Calendar.getInstance()
                            cal.time = parsed
                            cal.set(Calendar.HOUR_OF_DAY, 0)
                            cal.set(Calendar.MINUTE, 0)
                            cal.set(Calendar.SECOND, 0)
                            cal.set(Calendar.MILLISECOND, 0)
                            cal.timeInMillis
                        }
                    }
                    if (viewModel.updateEntry(entry.id, amt, source, ts, deductions.toList())) onDone()
                    else error = "Could not save (entry may have been removed)"
                }
            },
            horizontalPadding = 22.dp,
            verticalPadding = 12.dp
        )
        PillButton(text = "Cancel", filled = false, onClick = onCancel, horizontalPadding = 22.dp, verticalPadding = 12.dp)
    }
}
