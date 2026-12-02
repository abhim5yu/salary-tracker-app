package com.salarytracker.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray

/**
 * Sender names the user typed in by hand (e.g. their employer). No presets, no auto-detection.
 * A "sender" is just text that must appear in the SMS body (or SMS address).
 */
class SenderRepository(context: Context) {

    private val prefs = context.getSharedPreferences("salary_tracker_prefs", Context.MODE_PRIVATE)
    private val _senders = MutableStateFlow(load())
    val senders: StateFlow<List<String>> = _senders

    /** Returns false if blank or already saved (case-insensitive). */
    fun add(name: String): Boolean {
        val clean = name.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return false
        var added = false
        _senders.update { current ->
            if (current.any { it.equals(clean, ignoreCase = true) }) {
                added = false
                current
            } else {
                added = true
                val updated = current + clean
                persist(updated)
                updated
            }
        }
        return added
    }

    fun remove(name: String) {
        _senders.update { current ->
            val updated = current.filterNot { it.equals(name, ignoreCase = true) }
            persist(updated)
            updated
        }
    }

    private fun persist(list: List<String>) {
        prefs.edit().putString("senders", JSONArray(list).toString()).apply()
    }

    private fun load(): List<String> {
        val json = prefs.getString("senders", null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { array.getString(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    companion object {
        @Volatile private var instance: SenderRepository? = null
        fun getInstance(context: Context): SenderRepository =
            instance ?: synchronized(this) {
                instance ?: SenderRepository(context.applicationContext).also { instance = it }
            }
    }
}
