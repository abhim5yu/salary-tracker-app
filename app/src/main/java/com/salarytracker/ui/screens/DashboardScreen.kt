package com.salarytracker.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.salarytracker.ui.PasteOutcome
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.HatchedProgress
import com.salarytracker.ui.components.PillButton
import com.salarytracker.ui.components.PillTabs
import com.salarytracker.ui.theme.NeonLimeDim
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: SalaryViewModel = viewModel(),
    onOpenSettings: () -> Unit = {}
) {
    val entries by viewModel.entries.collectAsState()
    val total by viewModel.total.collectAsState()
    val progress by viewModel.progressVsAverage.collectAsState()
    val caption by viewModel.progressCaption.collectAsState()
    val scanStatus by viewModel.scanStatus.collectAsState()
    var tabIndex by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    val smsPermissions = arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) {
            viewModel.scanNow()
        } else {
            viewModel.setScanStatus(
                "SMS permission denied. Allow it in phone Settings > Apps > Salary Tracker > Permissions."
            )
        }
    }

    fun onScanClick() {
        val granted = smsPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (granted) viewModel.scanNow() else permissionLauncher.launch(smsPermissions)
    }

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

    fun submit(text: String) {
        val outcome = viewModel.addFromText(text)
        message = when (outcome) {
            is PasteOutcome.Added -> "Added " + formatRupees(outcome.amount)
            PasteOutcome.Duplicate -> "Already added"
            PasteOutcome.NoAmount -> "No amount found (needs Rs / INR / \u20B9 before the number)"
            PasteOutcome.LooksLikeDebit -> "This looks like a debit, not a salary credit"
        }
        if (outcome is PasteOutcome.Added || outcome == PasteOutcome.Duplicate) input = ""
    }

    // Entries are kept newest-received first (SMS received time).
    val visibleEntries = if (tabIndex == 0) entries.take(5) else entries

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ---- Hero: big total on top ----
        item {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Total salary",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        PillButton(text = "Settings", filled = false, onClick = onOpenSettings)
                    }
                    Text(
                        text = formatRupees(shownTotal),
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    HatchedProgress(progress = progress)
                    Text(
                        caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // ---- Scan card ----
        item {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Messages",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        PillButton(text = "Scan SMS", onClick = { onScanClick() })
                    }
                    Text(
                        scanStatus
                            ?: "New salary messages are fetched automatically from your saved senders. Tap Scan SMS to check now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // ---- Paste card ----
        item {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Paste salary SMS",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f))
                            .padding(14.dp)
                    ) {
                        if (input.isEmpty()) {
                            Text(
                                "Paste the message here\u2026",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                            )
                        }
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it; message = null },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(NeonLimeDim)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton(
                            text = "Paste & add",
                            onClick = {
                                val clip = clipboard.getText()?.text
                                if (clip.isNullOrBlank()) message = "Clipboard is empty" else submit(clip)
                            }
                        )
                        PillButton(
                            text = "Add typed",
                            filled = false,
                            onClick = {
                                if (input.isBlank()) message = "Type or paste a message first" else submit(input)
                            }
                        )
                    }
                    AnimatedVisibility(
                        visible = message != null,
                        enter = fadeIn(tween(250)) + expandVertically(tween(250)),
                        exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
                    ) {
                        Text(
                            text = message ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        item {
            PillTabs(
                options = listOf("Latest", "All history"),
                selectedIndex = tabIndex,
                onSelected = { tabIndex = it }
            )
        }

        items(visibleEntries, key = { "${it.timestamp}-${it.amount}-${it.rawMessage.hashCode()}" }) { entry ->
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
            ) {
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                formatRupees(entry.amount),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Remove",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { viewModel.remove(entry) }
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "Received " + formatDate(entry.timestamp) + " \u2022 " + entry.sender,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = entry.rawMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (entries.isEmpty()) {
            item {
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Nothing saved yet. Tap \"Scan SMS\", or copy your salary SMS and tap \"Paste & add\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

private fun formatRupees(amount: Double): String {
    val nf = NumberFormat.getNumberInstance(Locale("en", "IN"))
    nf.maximumFractionDigits = 2
    nf.minimumFractionDigits = 0
    return "\u20B9" + nf.format(amount)
}

private fun formatDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
