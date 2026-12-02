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
 *
 * Duplicates are skipped when the timestamp+amount OR the message text already exists.
 * Entries the user removes are remembered (by message text) so automatic scans never
 * bring them back; pasting that message again on purpose does add it again.
 */
class SalaryRepository(context: Context) {

    private val prefs = context.getSharedPreferences("salary_tracker_prefs", Context.MODE_PRIVATE)
    private val _entries = MutableStateFlow(loadEntries())
    val entries: StateFlow<List<SalaryEntry>> = _entries

    private val removedKeys: MutableSet<String> =
        java.util.Collections.synchronizedSet(loadRemoved().toMutableSet())

    private fun keyOf(message: String): String = message.trim().hashCode().toString()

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
        if (added && removedKeys.remove(keyOf(entry.rawMessage))) persistRemoved()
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
        if (removedKeys.add(keyOf(entry.rawMessage))) persistRemoved()
    }

    /** Adds scanned entries, skipping duplicates and removed ones. Returns how many were added. */
    fun addEntries(newEntries: List<SalaryEntry>): Int {
        var addedCount = 0
        _entries.update { current ->
            var merged = current
            addedCount = 0
            newEntries.forEach { e ->
                val text = e.rawMessage.trim()
                val exists = merged.any {
                    (it.timestamp == e.timestamp && it.amount == e.amount) || it.rawMessage.trim() == text
                }
                if (!exists && keyOf(e.rawMessage) !in removedKeys) {
                    merged = merged + e
                    addedCount++
                }
            }
            if (addedCount == 0) {
                current
            } else {
                val sorted = merged.sortedByDescending { it.timestamp }
                persist(sorted)
                sorted
            }
        }
        return addedCount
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

    private fun persistRemoved() {
        val array = JSONArray()
        synchronized(removedKeys) { removedKeys.forEach { array.put(it) } }
        prefs.edit().putString("removed", array.toString()).apply()
    }

    private fun loadRemoved(): List<String> {
        val json = prefs.getString("removed", null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { array.getString(it) }
        } catch (e: Exception) {
            emptyList()
        }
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
