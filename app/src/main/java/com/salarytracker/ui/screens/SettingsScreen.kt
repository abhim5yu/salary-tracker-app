package com.salarytracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.PillButton
import com.salarytracker.ui.theme.NeonLimeDim

private const val REPO_URL = "https://github.com/abhim5yu/salary-tracker-app"
private const val INSTAGRAM_URL = "https://instagram.com/abhim5yu"

@Composable
fun SettingsScreen(viewModel: SalaryViewModel, onBack: () -> Unit) {
    val senders by viewModel.senders.collectAsState()
    val expected by viewModel.expectedSalary.collectAsState()
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    var salaryText by remember(expected) {
        mutableStateOf(
            when {
                expected <= 0.0 -> ""
                expected % 1.0 == 0.0 -> expected.toLong().toString()
                else -> expected.toString()
            }
        )
    }
    var salaryMsg by remember { mutableStateOf<String?>(null) }
    var senderText by remember { mutableStateOf("") }
    var senderMsg by remember { mutableStateOf<String?>(null) }

    val version = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Settings",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                PillButton(text = "Back", filled = false, onClick = onBack)
            }
        }

        // ---- Expected salary ----
        item {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Expected salary",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "The progress bar on the dashboard shows your latest credit out of this amount.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    InputBox(
                        value = salaryText,
                        onValueChange = { text ->
                            salaryText = text.filter { c -> c.isDigit() || c == '.' }
                            salaryMsg = null
                        },
                        placeholder = "e.g. 45000",
                        keyboardType = KeyboardType.Decimal
                    )
                    PillButton(
                        text = "Save",
                        onClick = {
                            val value = salaryText.toDoubleOrNull() ?: 0.0
                            viewModel.setExpectedSalary(value)
                            salaryMsg = if (value > 0.0) "Saved" else "Cleared"
                        }
                    )
                    if (salaryMsg != null) {
                        Text(
                            salaryMsg ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        // ---- SMS senders ----
        item {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "SMS senders",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "Add the sender name shown on your salary SMS (e.g. HDFCBK). Only these senders are scanned, and the credited amount is saved automatically. Partial names work. Leave empty for the default keyword scan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    InputBox(
                        value = senderText,
                        onValueChange = { senderText = it; senderMsg = null },
                        placeholder = "Sender name"
                    )
                    PillButton(
                        text = "Add sender",
                        onClick = {
                            senderMsg = if (viewModel.addSender(senderText)) {
                                senderText = ""
                                "Added. Scanning inbox\u2026"
                            } else {
                                "Empty or already added"
                            }
                        }
                    )
                    if (senderMsg != null) {
                        Text(
                            senderMsg ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    senders.forEach { name ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Remove",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { viewModel.removeSender(name) }
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        // ---- About ----
        item {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "About",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        if (version.isEmpty()) "Salary Tracker" else "Salary Tracker v$version",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton(text = "GitHub repo", onClick = { uriHandler.openUri(REPO_URL) })
                        PillButton(
                            text = "Instagram",
                            filled = false,
                            onClick = { uriHandler.openUri(INSTAGRAM_URL) }
                        )
                    }
                    Text(
                        "@abhim5yu",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun InputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f))
            .padding(14.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 24.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(NeonLimeDim)
        )
    }
}
