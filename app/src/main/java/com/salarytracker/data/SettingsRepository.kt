package com.salarytracker.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray

/** User settings: trusted SMS senders + expected salary. SharedPreferences, no extra dependencies. */
class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences("salary_tracker_settings", Context.MODE_PRIVATE)

    private val _senders = MutableStateFlow(loadSenders())
    val senders: StateFlow<List<String>> = _senders

    private val _expectedSalary = MutableStateFlow(
        prefs.getString("expected_salary", null)?.toDoubleOrNull() ?: 0.0
    )
    val expectedSalary: StateFlow<Double> = _expectedSalary

    /** Returns false if the name is blank or already in the list. */
    fun addSender(name: String): Boolean {
        val clean = name.trim()
        if (clean.isEmpty()) return false
        val current = _senders.value
        if (current.any { it.equals(clean, ignoreCase = true) }) return false
        val updated = current + clean
        _senders.value = updated
        persistSenders(updated)
        return true
    }

    fun removeSender(name: String) {
        val updated = _senders.value.filterNot { it == name }
        _senders.value = updated
        persistSenders(updated)
    }

    fun setExpectedSalary(amount: Double) {
        val value = if (amount > 0.0) amount else 0.0
        _expectedSalary.value = value
        prefs.edit().putString("expected_salary", value.toString()).apply()
    }

    private fun persistSenders(list: List<String>) {
        val array = JSONArray()
        list.forEach { array.put(it) }
        prefs.edit().putString("senders", array.toString()).apply()
    }

    private fun loadSenders(): List<String> {
        val json = prefs.getString("senders", null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { array.getString(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    companion object {
        @Volatile private var instance: SettingsRepository? = null
        fun getInstance(context: Context): SettingsRepository =
            instance ?: synchronized(this) {
                instance ?: SettingsRepository(context.applicationContext).also { instance = it }
            }
    }
}
