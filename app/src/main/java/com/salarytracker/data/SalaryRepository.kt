package com.salarytracker.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight persistence via SharedPreferences + JSON (no extra DB dependency needed
 * for a single-list dataset).
 */
class SalaryRepository(context: Context) {

    private val prefs = context.getSharedPreferences("salary_tracker_prefs", Context.MODE_PRIVATE)
    private val _entries = MutableStateFlow(loadEntries())
    val entries: StateFlow<List<SalaryEntry>> = _entries

    fun addEntry(entry: SalaryEntry) {
        _entries.update { current ->
            if (current.any { it.timestamp == entry.timestamp && it.amount == entry.amount }) {
                current
            } else {
                val updated = (current + entry).sortedByDescending { it.timestamp }
                persist(updated)
                updated
            }
        }
    }

    /** Returns false if the exact same message text was already saved. */
    fun addManual(entry: SalaryEntry): Boolean {
        var added = false
        _entries.update { current ->
            if (current.any { it.rawMessage.trim() == entry.rawMessage.trim() }) {
                added = false
                current
            } else {
                added = true
                val updated = (current + entry).sortedByDescending { it.timestamp }
                persist(updated)
                updated
            }
        }
        return added
    }

    fun remove(entry: SalaryEntry) {
        _entries.update { current ->
            val updated = current.filterNot {
                it.timestamp == entry.timestamp && it.amount == entry.amount && it.rawMessage == entry.rawMessage
            }
            persist(updated)
            updated
        }
    }

    fun addEntries(newEntries: List<SalaryEntry>) {
        _entries.update { current ->
            val existingKeys = current.map { it.timestamp to it.amount }.toSet()
            val existingRaw = current.map { it.rawMessage.trim() }.toSet()
            val fresh = newEntries.filter {
                (it.timestamp to it.amount) !in existingKeys && it.rawMessage.trim() !in existingRaw
            }
            val sorted = (current + fresh).sortedByDescending { it.timestamp }
            persist(sorted)
            sorted
        }
    }

    private fun persist(list: List<SalaryEntry>) {
        val array = JSONArray()
        list.forEach {
            val obj = JSONObject()
            obj.put("amount", it.amount)
            obj.put("timestamp", it.timestamp)
            obj.put("sender", it.sender)
            obj.put("rawMessage", it.rawMessage)
            array.put(obj)
        }
        prefs.edit().putString("entries", array.toString()).apply()
    }

    private fun loadEntries(): List<SalaryEntry> {
        val json = prefs.getString("entries", null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                SalaryEntry(
                    amount = obj.getDouble("amount"),
                    timestamp = obj.getLong("timestamp"),
                    sender = obj.getString("sender"),
                    rawMessage = obj.getString("rawMessage")
                )
            }.sortedByDescending { it.timestamp }
        } catch (e: Exception) {
            emptyList()
        }
    }

    companion object {
        @Volatile private var instance: SalaryRepository? = null
        fun getInstance(context: Context): SalaryRepository =
            instance ?: synchronized(this) {
                instance ?: SalaryRepository(context.applicationContext).also { instance = it }
            }
    }
}
