package com.salarytracker.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

data class BreakupItem(val name: String, val monthly: Double)

/**
 * Salary breakup typed in by the user. No built-in data: both lists start empty.
 * Used to compare what the company should pay with what was actually received.
 */
data class Breakup(
    val earnings: List<BreakupItem> = emptyList(),
    val deductions: List<BreakupItem> = emptyList()
) {
    val gross: Double get() = earnings.sumOf { it.monthly }
    val totalDeductions: Double get() = deductions.sumOf { it.monthly }
    val netPay: Double get() = gross - totalDeductions
}

class BreakupRepository(context: Context) {

    private val prefs = context.getSharedPreferences("salary_tracker_prefs", Context.MODE_PRIVATE)
    private val _breakup = MutableStateFlow(load())
    val breakup: StateFlow<Breakup> = _breakup

    /** Returns false if the name is blank or the amount is not positive. */
    fun add(deduction: Boolean, name: String, amount: Double): Boolean {
        val clean = name.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty() || amount.isNaN() || amount <= 0.0) return false
        val item = BreakupItem(clean, amount)
        _breakup.update { cur ->
            val next = if (deduction) cur.copy(deductions = cur.deductions + item)
            else cur.copy(earnings = cur.earnings + item)
            persist(next)
            next
        }
        return true
    }

    fun remove(deduction: Boolean, index: Int) {
        _breakup.update { cur ->
            val list = if (deduction) cur.deductions else cur.earnings
            if (index !in list.indices) return@update cur
            val trimmed = list.filterIndexed { i, _ -> i != index }
            val next = if (deduction) cur.copy(deductions = trimmed) else cur.copy(earnings = trimmed)
            persist(next)
            next
        }
    }

    /**
     * Replace the name/amount of ONE existing earning or deduction in place. Returns false if the
     * name is blank, the amount is not positive, or the index no longer exists. (No longer used by
     * the Settings screen since 0.17.1, which edits all amounts at once via [updateAmounts].)
     */
    fun update(deduction: Boolean, index: Int, name: String, amount: Double): Boolean {
        val clean = name.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty() || amount.isNaN() || amount <= 0.0) return false
        var ok = false
        _breakup.update { cur ->
            val list = if (deduction) cur.deductions else cur.earnings
            if (index !in list.indices) return@update cur
            ok = true
            val updatedList = list.mapIndexed { i, item -> if (i == index) BreakupItem(clean, amount) else item }
            val next = if (deduction) cur.copy(deductions = updatedList) else cur.copy(earnings = updatedList)
            persist(next)
            next
        }
        return ok
    }

    /**
     * Replace the amount of EVERY existing earning and deduction in one write (Settings -> Salary
     * breakup, edit mode -> Save). Names are kept. All-or-nothing: returns false and changes nothing
     * if the lists no longer match the saved sizes or any amount is NaN, infinite or negative.
     * Zero is allowed (e.g. a deduction that does not apply this month).
     */
    fun updateAmounts(earnings: List<Double>, deductions: List<Double>): Boolean {
        fun valid(list: List<Double>) = list.all { !it.isNaN() && !it.isInfinite() && it >= 0.0 }
        if (!valid(earnings) || !valid(deductions)) return false
        var ok = false
        _breakup.update { cur ->
            if (earnings.size != cur.earnings.size || deductions.size != cur.deductions.size) {
                return@update cur
            }
            ok = true
            val next = Breakup(
                earnings = cur.earnings.mapIndexed { i, item -> item.copy(monthly = earnings[i]) },
                deductions = cur.deductions.mapIndexed { i, item -> item.copy(monthly = deductions[i]) }
            )
            persist(next)
            next
        }
        return ok
    }

    private fun toJson(list: List<BreakupItem>): JSONArray {
        val array = JSONArray()
        list.forEach { array.put(JSONObject().put("name", it.name).put("amount", it.monthly)) }
        return array
    }

    private fun fromJson(array: JSONArray?): List<BreakupItem> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name")
            if (name.isEmpty()) null else BreakupItem(name, o.optDouble("amount", 0.0))
        }
    }

    private fun persist(b: Breakup) {
        val json = JSONObject()
            .put("earnings", toJson(b.earnings))
            .put("deductions", toJson(b.deductions))
        prefs.edit().putString("breakup", json.toString()).apply()
    }

    private fun load(): Breakup {
        val raw = prefs.getString("breakup", null) ?: return Breakup()
        return try {
            val json = JSONObject(raw)
            Breakup(
                earnings = fromJson(json.optJSONArray("earnings")),
                deductions = fromJson(json.optJSONArray("deductions"))
            )
        } catch (e: Exception) {
            Breakup()
        }
    }

    companion object {
        @Volatile private var instance: BreakupRepository? = null
        fun getInstance(context: Context): BreakupRepository =
            instance ?: synchronized(this) {
                instance ?: BreakupRepository(context.applicationContext).also { instance = it }
            }
    }
}
