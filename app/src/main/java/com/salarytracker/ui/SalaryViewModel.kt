package com.salarytracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.salarytracker.data.AttendanceRepository
import com.salarytracker.data.Breakup
import com.salarytracker.data.BreakupItem
import com.salarytracker.data.BreakupRepository
import com.salarytracker.data.DayStatus
import com.salarytracker.data.ParseResult
import com.salarytracker.data.Reconciliation
import com.salarytracker.data.SalaryEntry
import com.salarytracker.data.SalaryParser
import com.salarytracker.data.SalaryRepository
import com.salarytracker.data.SenderRepository
import com.salarytracker.data.SmsInboxReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Calendar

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
    private val attendanceRepository = AttendanceRepository.getInstance(application)

    /** The repository's own StateFlow: always holds the saved list, so the first frame is never empty. */
    val entries: StateFlow<List<SalaryEntry>> = repository.entries

    /**
     * All-time total of bank credits. Eagerly shared with the real current value as the start value,
     * so the dashboard can never flash ₹0 while a flow warms up.
     */
    val total: StateFlow<Double> = repository.entries
        .map { Reconciliation.allTimeReceived(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            Reconciliation.allTimeReceived(repository.entries.value)
        )

    /** Salary breakup typed in by the user (empty until added). */
    val breakup: StateFlow<Breakup> = breakupRepository.breakup

    fun addBreakupItem(deduction: Boolean, name: String, amount: Double): Boolean =
        breakupRepository.add(deduction, name, amount)

    fun removeBreakupItem(deduction: Boolean, index: Int) =
        breakupRepository.remove(deduction, index)

    /** Replace ONE earning/deduction's name+amount in place (no longer used by Settings since 0.17.1). */
    fun updateBreakupItem(deduction: Boolean, index: Int, name: String, amount: Double): Boolean =
        breakupRepository.update(deduction, index, name, amount)

    /**
     * Settings -> Salary breakup edit mode -> Save: replace every earning and deduction amount at once
     * (same order as the saved lists). False = nothing saved (invalid amount or the lists changed).
     */
    fun updateBreakupAmounts(earnings: List<Double>, deductions: List<Double>): Boolean =
        breakupRepository.updateAmounts(earnings, deductions)

    /** Attendance calendar: per-day marks the user taps in (Present is the implicit default). */
    val attendance: StateFlow<Map<LocalDate, DayStatus>> = attendanceRepository.records

    /** status = null clears the mark for that day back to Present. */
    fun setAttendance(date: LocalDate, status: DayStatus?) = attendanceRepository.setStatus(date, status)

    /** Sender names the user typed in by hand (only these can be removed). */
    val manualSenders: StateFlow<List<String>> = senderRepository.senders

    /**
     * Sender chips = names the user typed + the payer name read from the salary messages already saved
     * ("... by Sender DKH MOTORS LLP, IFSC ..."). So the app learns who pays the salary from data the
     * user already added, without scanning the inbox for guesses.
     */
    val senders: StateFlow<List<String>> = combine(
        senderRepository.senders, repository.entries
    ) { manual, saved ->
        val learned = saved.mapNotNull { SalaryParser.details(it.rawMessage).payer }
        (manual + learned).distinctBy { it.lowercase().replace(Regex("\\s+"), " ").trim() }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, senderRepository.senders.value)

    fun addSender(name: String): Boolean = senderRepository.add(name)

    fun removeSender(name: String) = senderRepository.remove(name)

    /** Credit SMS matching the opened sender (null = still loading / nothing opened). */
    private val _candidates = MutableStateFlow<List<SalaryEntry>?>(null)
    val candidates: StateFlow<List<SalaryEntry>?> = _candidates

    /** Other credit SMS in the inbox (any sender), offered when nothing matches the sender name. */
    private val _otherCredits = MutableStateFlow<List<SalaryEntry>>(emptyList())
    val otherCredits: StateFlow<List<SalaryEntry>> = _otherCredits

    /** One line about what the last scan looked at (how many messages it read). */
    private val _scanInfo = MutableStateFlow<String?>(null)
    val scanInfo: StateFlow<String?> = _scanInfo

    /** Why the last inbox read failed (null = no error). */
    private val _scanError = MutableStateFlow<String?>(null)
    val scanError: StateFlow<String?> = _scanError

    fun loadCandidates(sender: String) {
        _candidates.value = null
        _otherCredits.value = emptyList()
        _scanInfo.value = null
        _scanError.value = null
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val report = SmsInboxReader.scanReport(getApplication(), listOf(sender))
                _otherCredits.value = report.otherCredits
                _scanInfo.value = if (report.scanned == 0) {
                    "The app sees 0 messages in this phone's SMS inbox. Your SMS app may keep messages privately, " +
                        "or SMS permission is restricted for this app."
                } else {
                    "Checked " + report.scanned + " messages in this phone's SMS inbox."
                }
                _candidates.value = report.matches
            } catch (e: Exception) {
                _scanError.value = e.javaClass.simpleName + ": " + (e.message ?: "no details")
                _candidates.value = emptyList()
            }
        }
    }

    fun clearCandidates() {
        _candidates.value = null
        _otherCredits.value = emptyList()
        _scanInfo.value = null
        _scanError.value = null
    }

    /** Pasted text: the entry gets the date written in the SMS (else the moment of pasting). */
    fun addFromText(text: String): PasteOutcome {
        return when (val result = SalaryParser.parseManual(text, System.currentTimeMillis())) {
            is ParseResult.Found -> {
                val received = SalaryParser.messageTime(result.entry.rawMessage)
                val entry = if (received != null) result.entry.copy(timestamp = received) else result.entry
                if (repository.addManual(entry)) PasteOutcome.Added(entry.amount)
                else PasteOutcome.Duplicate
            }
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
        // A past date arrives from the form as a 12:00 placeholder: store it as midnight = date only
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        val placeholder = cal.get(Calendar.HOUR_OF_DAY) == 12 && cal.get(Calendar.MINUTE) == 0 &&
            cal.get(Calendar.SECOND) == 0 && cal.get(Calendar.MILLISECOND) == 0
        if (placeholder) cal.set(Calendar.HOUR_OF_DAY, 0)
        val ts = cal.timeInMillis
        val raw = "Manual entry • " + name + " • " + amount + " • " + ts
        return repository.addManual(SalaryEntry(amount, ts, name, raw, deductions))
    }

    fun addImported(entry: SalaryEntry) {
        repository.addManual(entry)
    }

    fun addImportedAll(list: List<SalaryEntry>) {
        list.forEach { repository.addManual(it) }
    }

    fun remove(entry: SalaryEntry) = repository.remove(entry)

    /**
     * Transaction detail screen: edit amount, source and itemized deductions on ONE saved entry.
     * Never touches any other entry or the salary breakup typed in Settings. Returns false if the
     * entry is gone (e.g. removed from another screen).
     */
    fun updateEntry(
        id: String,
        amount: Double,
        source: String,
        timestamp: Long,
        deductions: List<BreakupItem>
    ): Boolean {
        val current = entries.value.find { it.id == id } ?: return false
        val name = source.trim().ifEmpty { current.sender }
        val updated = current.copy(amount = amount, sender = name, timestamp = timestamp, deductions = deductions)
        return repository.update(id, updated)
    }

    /**
     * Reconciliation discrepancy resolver (and the Attendance screen's "Apply as Loss of Pay"): adds
     * ONE itemized adjustment to a single month's payout, so the unexplained difference shrinks by
     * exactly that amount. A negative amount means the payout was higher than expected (e.g.
     * Overtime/Bonus). Never classifies anything on its own; the user always picks the entry,
     * category/amount, and sees before/after before applying.
     */
    fun applyAdjustment(entryId: String, name: String, amount: Double): Boolean {
        val current = entries.value.find { it.id == entryId } ?: return false
        val clean = name.trim()
        if (clean.isEmpty() || amount == 0.0) return false
        val updated = current.copy(deductions = current.deductions + BreakupItem(clean, amount))
        return repository.update(entryId, updated)
    }

    fun scanExistingInbox() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val found = SmsInboxReader.scanInbox(getApplication())
                if (found.isNotEmpty()) repository.addEntries(found)
            } catch (e: Exception) {
                // Silent start-up scan: ignore (the import screen shows read errors)
            }
        }
    }
}
