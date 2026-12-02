package com.salarytracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.salarytracker.data.ParseResult
import com.salarytracker.data.SalaryEntry
import com.salarytracker.data.SalaryParser
import com.salarytracker.data.SalaryRepository
import com.salarytracker.data.SettingsRepository
import com.salarytracker.data.SmsInboxReader
import kotlinx.coroutines.Dispatchers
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

    fun scanExistingInbox() {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = settings.senders.value
            val found = try {
                SmsInboxReader.scanInbox(
                    getApplication<Application>(),
                    limit = if (saved.isEmpty()) 200 else 1000,
                    senders = saved
                )
            } catch (e: SecurityException) {
                emptyList()
            }
            if (found.isNotEmpty()) repository.addEntries(found)
        }
    }

    private fun rupees(amount: Double): String {
        val nf = NumberFormat.getNumberInstance(Locale("en", "IN"))
        nf.maximumFractionDigits = 2
        nf.minimumFractionDigits = 0
        return "\u20B9" + nf.format(amount)
    }
}
