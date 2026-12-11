package com.salarytracker.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.salarytracker.data.SalaryEntry
import com.salarytracker.data.SalaryParser
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.PillButton
import com.salarytracker.ui.components.ScreenHeader
import com.salarytracker.ui.formatDate
import com.salarytracker.ui.formatRupees

/**
 * Shows the credit SMS that mention [sender] (a typed name, or a payer name learned from the salary
 * messages already saved). New messages come first: tap a card (the amount) to import it. Messages
 * already in the app are NOT hidden: they are listed below under "Already saved" with a check mark.
 * If nothing mentions the name, the screen says how many messages it read and lists the other credit
 * messages of the inbox so the user can still pick the salary by hand.
 * If the inbox cannot be read, the reason is shown instead of "no messages".
 */
@Composable
fun ImportScreen(
    viewModel: SalaryViewModel,
    sender: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val entries by viewModel.entries.collectAsState()
    val candidates by viewModel.candidates.collectAsState()
    val otherCredits by viewModel.otherCredits.collectAsState()
    val scanInfo by viewModel.scanInfo.collectAsState()
    val scanError by viewModel.scanError.collectAsState()
    val manualSenders by viewModel.manualSenders.collectAsState()
    var message by remember { mutableStateOf<String?>(null) }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(sender, hasPermission) {
        if (hasPermission) viewModel.loadCandidates(sender)
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.clearCandidates() }
    }

    val list = candidates
    val savedKeys = entries.map { SalaryParser.dedupKey(it.rawMessage) }.toSet()
    val visible = list?.filter { SalaryParser.dedupKey(it.rawMessage) !in savedKeys }
    val saved = list?.filter { SalaryParser.dedupKey(it.rawMessage) in savedKeys }
    val others = otherCredits.filter { SalaryParser.dedupKey(it.rawMessage) !in savedKeys }
    val isManualSender = manualSenders.any { it.equals(sender, ignoreCase = true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ScreenHeader(title = sender, onBack = onBack)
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
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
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

        if (!hasPermission) {
            item {
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            "Allow SMS access so the app can look for messages from this sender.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        PillButton(
                            text = "Allow SMS access",
                            onClick = {
                                launcher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_SMS,
                                        Manifest.permission.RECEIVE_SMS
                                    )
                                )
                            }
                        )
                    }
                }
            }
        } else if (list == null || visible == null || saved == null) {
            item {
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Checking your messages\u2026",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        } else {
            if (scanError != null) {
                item {
                    BentoCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Could not read your messages (" + scanError.orEmpty() + ").",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            } else if (visible.isEmpty()) {
                item {
                    BentoCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (saved.isNotEmpty()) {
                                "No new messages. Everything from this sender is already saved."
                            } else {
                                "No credit message mentions \"" + sender + "\". " + scanInfo.orEmpty()
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "New \u2022 tap an amount to add it",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        PillButton(
                            text = "Add all (" + visible.size + ")",
                            icon = Icons.Rounded.Add,
                            onClick = {
                                viewModel.addImportedAll(visible)
                                message = "Added " + visible.size + " message(s)"
                            },
                            horizontalPadding = 18.dp,
                            verticalPadding = 10.dp
                        )
                    }
                }
                items(visible, key = { "new-" + SalaryParser.dedupKey(it.rawMessage) }) { c ->
                    MessageCard(
                        c = c,
                        saved = false,
                        onClick = {
                            viewModel.addImported(c)
                            message = "Added " + formatRupees(c.amount)
                        }
                    )
                }
            }

            if (saved.isNotEmpty()) {
                item {
                    Text(
                        text = "Already saved (" + saved.size + ") \u2022 nothing missed",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                items(saved, key = { "saved-" + SalaryParser.dedupKey(it.rawMessage) }) { c ->
                    MessageCard(c = c, saved = true, onClick = null)
                }
            }

            // Nothing mentions the sender name: still let the user pick from the other credit messages
            if (scanError == null && list.isEmpty() && others.isNotEmpty()) {
                item {
                    Text(
                        text = "Other credit messages in your inbox \u2022 tap an amount to add it",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                items(others, key = { "other-" + SalaryParser.dedupKey(it.rawMessage) }) { c ->
                    MessageCard(
                        c = c,
                        saved = false,
                        onClick = {
                            viewModel.addImported(c)
                            message = "Added " + formatRupees(c.amount)
                        }
                    )
                }
            }
        }

        // Only names the user typed can be removed; names learned from saved salaries come back by themselves.
        if (isManualSender) {
            item {
                PillButton(
                    text = "Remove sender",
                    filled = false,
                    onClick = {
                        viewModel.removeSender(sender)
                        onBack()
                    },
                    horizontalPadding = 18.dp,
                    verticalPadding = 10.dp
                )
            }
        }
    }
}

/** One SMS card. New = lime amount + "+" (tap to add). Saved = plain amount + check mark, not tappable. */
@Composable
private fun MessageCard(c: SalaryEntry, saved: Boolean, onClick: (() -> Unit)?) {
    val d = SalaryParser.details(c.rawMessage)
    val bankLine = listOfNotNull(d.bank ?: c.sender, d.account).joinToString(" \u2022 ")
    val body: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.Top) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    formatRupees(c.amount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (saved) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary
                )
                Text(
                    formatDate(c.timestamp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    bankLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = c.rawMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            if (saved) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Saved",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        "Saved",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
    if (onClick != null) {
        BentoCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) { body() }
    } else {
        BentoCard(modifier = Modifier.fillMaxWidth()) { body() }
    }
}
