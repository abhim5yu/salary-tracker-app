package com.salarytracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.salarytracker.data.ParseResult
import com.salarytracker.data.SalaryEntry
import com.salarytracker.data.SalaryParser
import com.salarytracker.data.SalaryRepository
import com.salarytracker.data.SenderScanner
import com.salarytracker.data.SettingsRepository
import com.salarytracker.data.SmsInboxReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

sealed class PasteOutcome {
    data class Added(val amount: Double) : PasteOutcome()
    object Duplicate : PasteOutcome()
    object NoAmount : PasteOutcome()
    object LooksLikeDebit : PasteOutcome()
}

/** found = matching messages seen, added = new ones saved (found - added = duplicates skipped). */
private data class ScanResult(val found: Int, val added: Int, val permissionDenied: Boolean = false)

class SalaryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SalaryRepository.getInstance(application)
    private val settings = SettingsRepository.getInstance(application)

    val entries: StateFlow<List<SalaryEntry>> = repository.entries.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    /** Sum of every saved salary entry - shown big at the top. */
    val total: StateFlow<Double> = repository.entries.map { list ->
        list.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    /** Settings: trusted SMS senders and expected salary. */
    val senders: StateFlow<List<String>> = settings.senders
    val expectedSalary: StateFlow<Double> = settings.expectedSalary

    /**
     * Hatched bar fill.
     * Expected salary set in Settings -> latest credit / expected salary.
     * Otherwise -> latest credit vs recent average (old behaviour).
     */
    val progressVsAverage: StateFlow<Float> = combine(
        repository.entries, settings.expectedSalary
    ) { list, expected ->
        if (list.isEmpty()) return@combine 0f
        if (expected > 0.0) return@combine (list.first().amount / expected).toFloat().coerceIn(0f, 1f)
        if (list.size < 2) return@combine 1f
        val average = list.take(6).map { it.amount }.average()
        val latest = list.first().amount
        if (average <= 0.0) 0f else (latest / average).toFloat().coerceIn(0f, 1f)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    /** Small text under the bar. */
    val progressCaption: StateFlow<String> = combine(
        repository.entries, settings.expectedSalary
    ) { list, expected ->
        when {
            expected > 0.0 && list.isNotEmpty() -> {
                val latest = list.first().amount
                val pct = Math.round(latest / expected * 100)
                "Latest ${rupees(latest)} of expected ${rupees(expected)} ($pct%)"
            }
            expected > 0.0 -> "Expected ${rupees(expected)} \u2022 nothing saved yet"
            else -> "${list.size} saved \u2022 bar = latest vs recent average"
        }
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000),
        "0 saved \u2022 bar = latest vs recent average"
    )

    private val _scanStatus = MutableStateFlow<String?>(null)
    /** Result text of the last manual "Scan SMS" tap. */
    val scanStatus: StateFlow<String?> = _scanStatus

    fun setScanStatus(message: String?) {
        _scanStatus.value = message
    }

    fun addFromText(text: String): PasteOutcome {
        return when (val result = SalaryParser.parseManual(text, System.currentTimeMillis())) {
            is ParseResult.Found ->
                if (repository.addManual(result.entry)) PasteOutcome.Added(result.entry.amount)
                else PasteOutcome.Duplicate
            ParseResult.NoAmount -> PasteOutcome.NoAmount
            ParseResult.LooksLikeDebit -> PasteOutcome.LooksLikeDebit
        }
    }

    fun remove(entry: SalaryEntry) = repository.remove(entry)

    fun setExpectedSalary(amount: Double) = settings.setExpectedSalary(amount)

    /** Adds a sender and immediately rescans the inbox for it. */
    fun addSender(name: String): Boolean {
        val added = settings.addSender(name)
        if (added) scanExistingInbox()
        return added
    }

    fun removeSender(name: String) = settings.removeSender(name)

    /** Silent scan (app open/resume, sender added). Safe to call without SMS permission. */
    fun scanExistingInbox() {
        viewModelScope.launch(Dispatchers.IO) { scanInbox() }
    }

    /** "Scan SMS" button: scans and reports how many were added / skipped as duplicates. */
    fun scanNow() {
        _scanStatus.value = "Scanning\u2026"
        viewModelScope.launch(Dispatchers.IO) {
            val r = scanInbox()
            val skipped = r.found - r.added
            _scanStatus.value = when {
                r.permissionDenied -> "SMS permission needed to scan"
                r.found == 0 -> "No matching messages found. Add your sender in Settings to scan by name."
                r.added == 0 -> "No new messages \u2022 $skipped already saved (duplicates skipped)"
                else -> "Added ${r.added} new \u2022 $skipped duplicates skipped"
            }
        }
    }

    private fun scanInbox(): ScanResult {
        val typed = settings.senders.value
        val known = SenderScanner.knownSenders(repository.entries.value)
        return try {
            val found = SmsInboxReader.scanInbox(
                getApplication<Application>(),
                limit = if (typed.isEmpty() && known.isEmpty()) 200 else 1000,
                senders = typed,
                knownSenders = known
            )
            ScanResult(found.size, repository.addEntries(found))
        } catch (e: SecurityException) {
            ScanResult(0, 0, permissionDenied = true)
        }
    }

    private fun rupees(amount: Double): String {
        val nf = NumberFormat.getNumberInstance(Locale("en", "IN"))
        nf.maximumFractionDigits = 2
        nf.minimumFractionDigits = 0
        return "\u20B9" + nf.format(amount)
    }
}
