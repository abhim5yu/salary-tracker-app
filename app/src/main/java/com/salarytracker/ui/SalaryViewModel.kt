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

    /** Latest credit vs. recent average - purely a visual motivator for the hatched bar. */
    val progressVsAverage: StateFlow<Float> = repository.entries.map { list ->
        if (list.size < 2) return@map if (list.isEmpty()) 0f else 1f
        val average = list.take(6).map { it.amount }.average()
        val latest = list.first().amount
        if (average <= 0.0) 0f else (latest / average).toFloat().coerceIn(0f, 1f)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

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

    fun scanExistingInbox() {
        viewModelScope.launch(Dispatchers.IO) {
            val found = SmsInboxReader.scanInbox(getApplication())
            if (found.isNotEmpty()) repository.addEntries(found)
        }
    }
}
