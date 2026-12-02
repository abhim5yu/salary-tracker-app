package com.salarytracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.salarytracker.data.ParseResult
import com.salarytracker.data.SalaryEntry
import com.salarytracker.data.SalaryParser
import com.salarytracker.data.SalaryRepository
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

    val entries: StateFlow<List<SalaryEntry>> = repository.entries.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    /** Sum of every saved salary entry - shown big at the top. */
    val total: StateFlow<Double> = repository.entries.map { list ->
        list.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    /** All credit SMS found in the inbox (null = not loaded yet). */
    private val _credits = MutableStateFlow<List<SalaryEntry>?>(null)
    val credits: StateFlow<List<SalaryEntry>?> = _credits

    /** Distinct payer names ("Sender ..." in the SMS), most frequent first. */
    val payers: StateFlow<List<String>> = _credits.map { list ->
        (list ?: emptyList())
            .mapNotNull { SalaryParser.details(it.rawMessage).payer }
            .groupBy { it.uppercase() }
            .values
            .sortedByDescending { it.size }
            .map { it.first() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun loadCredits() {
        viewModelScope.launch(Dispatchers.IO) {
            _credits.value = try {
                SmsInboxReader.scanCredits(getApplication())
            } catch (e: Exception) {
                emptyList()
            }
        }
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
