package com.salarytracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.salarytracker.data.Breakup
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.BentoCard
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
                        if (t == 0) MonthlyBreakup(breakup, viewModel) else AnnualBreakup(breakup)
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
    }
}

@Composable
private fun MonthlyBreakup(breakup: Breakup, viewModel: SalaryViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader("Earnings")
        if (breakup.earnings.isEmpty()) EmptyHint("No earnings added")
        breakup.earnings.forEachIndexed { i, item ->
            EditableRow(item.name, formatRupees(item.monthly)) {
                viewModel.removeBreakupItem(false, i)
            }
        }
        AddItemForm(label = "Add earning") { n, a -> viewModel.addBreakupItem(false, n, a) }
        BreakupDivider()
        BreakupRow("Sub Total", formatRupees(breakup.gross), bold = true)
        Spacer(Modifier.height(6.dp))
        SectionHeader("Deductions")
        if (breakup.deductions.isEmpty()) EmptyHint("No deductions added")
        breakup.deductions.forEachIndexed { i, item ->
            EditableRow(item.name, "-" + formatRupees(item.monthly)) {
                viewModel.removeBreakupItem(true, i)
            }
        }
        AddItemForm(label = "Add deduction") { n, a -> viewModel.addBreakupItem(true, n, a) }
        BreakupRow("Total Deductions", "-" + formatRupees(breakup.totalDeductions), bold = true)
        BreakupDivider()
        BreakupRow("Net Pay", formatRupees(breakup.netPay), bold = true, accent = true)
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

@Composable
private fun AddItemForm(label: String, onSave: (String, Double) -> Boolean) {
    var open by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun close() {
        open = false
        name = ""
        amount = ""
        error = null
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!open) {
            PillButton(
                text = label,
                icon = Icons.Rounded.Add,
                filled = false,
                onClick = { open = true },
                horizontalPadding = 18.dp,
                verticalPadding = 10.dp
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(tween(250)) + expandVertically(tween(250)),
            exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InputBox(name, { name = it; error = null }, "Name, e.g. Basic", KeyboardType.Text)
                InputBox(amount, { amount = it; error = null }, "Monthly amount", KeyboardType.Decimal)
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
                            val value = amount.replace(",", "").trim().toDoubleOrNull()
                            if (value != null && onSave(name, value)) close()
                            else error = "Enter a name and an amount above 0"
                        },
                        horizontalPadding = 20.dp,
                        verticalPadding = 10.dp
                    )
                    PillButton(
                        text = "Cancel",
                        filled = false,
                        onClick = { close() },
                        horizontalPadding = 20.dp,
                        verticalPadding = 10.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun InputBox(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType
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

@Composable
private fun EditableRow(label: String, amount: String, onRemove: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = amount,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Remove $label",
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .padding(start = 6.dp)
                .size(36.dp)
                .clip(CircleShape)
                .clickable(onClick = onRemove)
                .padding(8.dp)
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
