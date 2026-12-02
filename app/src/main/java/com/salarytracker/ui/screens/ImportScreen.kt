package com.salarytracker.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.salarytracker.data.SalaryParser
import com.salarytracker.ui.SalaryViewModel
import com.salarytracker.ui.components.BentoCard
import com.salarytracker.ui.components.PillButton
import com.salarytracker.ui.components.ScreenHeader
import com.salarytracker.ui.formatDate
import com.salarytracker.ui.formatRupees

/**
 * Lists the credit SMS paid by one sender (payer), e.g. "DKH MOTORS LLP", or - when [payer] is null -
 * credits where no payer name could be read. The user taps Add on the ones that are salary.
 * Nothing is added automatically here (a bank also sends refunds, UPI credits, etc).
 */
@Composable
fun ImportScreen(
    viewModel: SalaryViewModel,
    payer: String?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val entries by viewModel.entries.collectAsState()
    val credits by viewModel.credits.collectAsState()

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

    LaunchedEffect(hasPermission) {
        if (hasPermission) viewModel.loadCredits()
    }

    val all = credits
    val list = all?.filter {
        val p = SalaryParser.details(it.rawMessage).payer
        if (payer == null) p == null else p != null && p.equals(payer, ignoreCase = true)
    }
    val savedRaw = entries.map { it.rawMessage.trim() }.toSet()
    val title = "Import \u2022 " + (payer ?: "Other credits")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { ScreenHeader(title = title, onBack = onBack) }

        if (!hasPermission) {
            item {
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            "Allow SMS access so the app can read your bank messages.",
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
        } else if (list == null) {
            item {
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Reading messages\u2026",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        } else if (list.isEmpty()) {
            item {
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No credit messages found for this sender.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        } else {
            val pending = list.filter { it.rawMessage.trim() !in savedRaw }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tap Add on your salary credits",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    if (pending.isNotEmpty()) {
                        PillButton(
                            text = "Add all (" + pending.size + ")",
                            icon = Icons.Rounded.Add,
                            onClick = { viewModel.addImportedAll(pending) },
                            horizontalPadding = 18.dp,
                            verticalPadding = 10.dp
                        )
                    }
                }
            }

            items(list) { c ->
                val added = c.rawMessage.trim() in savedRaw
                val d = SalaryParser.details(c.rawMessage)
                val bankLine = listOfNotNull(d.bank ?: c.sender, d.account).joinToString(" \u2022 ")
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                formatRupees(c.amount),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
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
                        PillButton(
                            text = if (added) "Added" else "Add",
                            icon = if (added) Icons.Rounded.CheckCircle else null,
                            filled = !added,
                            onClick = { if (!added) viewModel.addImported(c) },
                            horizontalPadding = 16.dp,
                            verticalPadding = 9.dp
                        )
                    }
                }
            }
        }
    }
}
