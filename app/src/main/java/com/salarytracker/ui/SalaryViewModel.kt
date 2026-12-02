package com.salarytracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.salarytracker.data.Breakup
import com.salarytracker.data.BreakupItem
import com.salarytracker.data.BreakupRepository
import com.salarytracker.data.ParseResult
import com.salarytracker.data.SalaryEntry
import com.salarytracker.data.SalaryParser
import com.salarytracker.data.SalaryRepository
import com.salarytracker.data.SenderRepository
import com.salarytracker.data.SmsInboxReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class PasteOutcome {
    data class Added(val amount: Double) : PasteOutcome()
    object Duplicate : PasteOutcome()
    object NoAmount : PasteOutcome()
    object LooksLikeDebit : PasteOutcome()
}

class SalaryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SalaryRepository.getInstance(application)
    private val senderRepository = SenderRepository.getInstance(application)
    private val breakupRepository = BreakupRepository.getInstance(application)

    val entries: StateFlow<List<SalaryEntry>> = repository.entries.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    /** Sum of every saved salary entry - shown big at the top. */
    val total: StateFlow<Double> = repository.entries.map { list ->
        list.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    /** Salary breakup typed in by the user (empty until added). */
    val breakup: StateFlow<Breakup> = breakupRepository.breakup

    fun addBreakupItem(deduction: Boolean, name: String, amount: Double): Boolean =
        breakupRepository.add(deduction, name, amount)

    fun removeBreakupItem(deduction: Boolean, index: Int) =
        breakupRepository.remove(deduction, index)

    /** Sender names the user typed in by hand. */
    val senders: StateFlow<List<String>> = senderRepository.senders

    fun addSender(name: String): Boolean = senderRepository.add(name)

    fun removeSender(name: String) = senderRepository.remove(name)

    /** Credit SMS matching the opened sender (null = still loading / nothing opened). */
    private val _candidates = MutableStateFlow<List<SalaryEntry>?>(null)
    val candidates: StateFlow<List<SalaryEntry>?> = _candidates

    fun loadCandidates(sender: String) {
        _candidates.value = null
        viewModelScope.launch(Dispatchers.IO) {
            _candidates.value = try {
                SmsInboxReader.scanForSender(getApplication(), sender)
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    fun clearCandidates() {
        _candidates.value = null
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

    /** Manual entry: amount received, source name, date, itemized deductions. False = already saved. */
    fun addManualEntry(
        amount: Double,
        source: String,
        timestamp: Long,
        deductions: List<BreakupItem>
    ): Boolean {
        val name = source.trim().ifEmpty { "Manual" }
        val raw = "Manual entry \u2022 " + name + " \u2022 " + amount + " \u2022 " + timestamp
        return repository.addManual(SalaryEntry(amount, timestamp, name, raw, deductions))
    }

    fun addImported(entry: SalaryEntry) {
        repository.addManual(entry)
    }

    fun addImportedAll(list: List<SalaryEntry>) {
        list.forEach { repository.addManual(it) }
    }

    fun remove(entry: SalaryEntry) = repository.remove(entry)

    fun scanExistingInbox() {
        viewModelScope.launch(Dispatchers.IO) {
            val found = SmsInboxReader.scanInbox(getApplication())
            if (found.isNotEmpty()) repository.addEntries(found)
        }
    }
}
