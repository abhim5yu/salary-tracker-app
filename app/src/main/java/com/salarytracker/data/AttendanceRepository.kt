package com.salarytracker.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.time.LocalDate

/**
 * Per-day attendance marks the user taps in on the Attendance calendar. Present is the implicit
 * default and is never stored; only Paid Leave / Half Day / Unpaid Leave / Holiday are saved.
 * Stored as a flat {"2026-12-01":"UNPAID_LEAVE", ...} JSON object in the same prefs file as
 * everything else, under its own key so it never collides with entries/breakup/senders.
 */
class AttendanceRepository(context: Context) {

    private val prefs = context.getSharedPreferences("salary_tracker_prefs", Context.MODE_PRIVATE)
    private val _records = MutableStateFlow(load())
    val records: StateFlow<Map<LocalDate, DayStatus>> = _records

    /** status = null (or PRESENT) clears the mark for that day, back to the implicit default. */
    fun setStatus(date: LocalDate, status: DayStatus?) {
        _records.update { cur ->
            val next = if (status == null || status == DayStatus.PRESENT) cur - date else cur + (date to status)
            persist(next)
            next
        }
    }

    private fun persist(map: Map<LocalDate, DayStatus>) {
        val obj = JSONObject()
        map.forEach { (d, s) -> obj.put(d.toString(), s.name) }
        prefs.edit().putString("attendance", obj.toString()).apply()
    }

    private fun load(): Map<LocalDate, DayStatus> {
        val raw = prefs.getString("attendance", null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<LocalDate, DayStatus>()
            obj.keys().forEach { k ->
                val date = runCatching { LocalDate.parse(k) }.getOrNull()
                val status = runCatching { DayStatus.valueOf(obj.getString(k)) }.getOrNull()
                if (date != null && status != null) map[date] = status
            }
            map
        } catch (e: Exception) {
            emptyMap()
        }
    }

    companion object {
        @Volatile private var instance: AttendanceRepository? = null
        fun getInstance(context: Context): AttendanceRepository =
            instance ?: synchronized(this) {
                instance ?: AttendanceRepository(context.applicationContext).also { instance = it }
            }
    }
}
