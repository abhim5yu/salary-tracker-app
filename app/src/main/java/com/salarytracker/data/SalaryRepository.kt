package com.salarytracker.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight persistence via SharedPreferences + JSON (no extra DB dependency needed
 * for a single-list dataset). Duplicates are detected with [SalaryParser.dedupKey]
 * (UTR/RRN/Ref number, else normalized message text) on EVERY way in: paste, import, silent scan
 * and the live SMS receiver.
 * Older saves have no "deductions" key and load with an empty list (data preserved).
 * Entries pasted before 0.10.1 were stamped with the paste time; on load their timestamp is replaced
 * by the date written in the SMS itself (only the timestamp changes, nothing is deleted).
 * Entries saved before 0.13.0 have no "id": one is assigned on load and persisted once (data preserved).
 */
class SalaryRepository(context: Context) {

    private val prefs = context.getSharedPreferences("salary_tracker_prefs", Context.MODE_PRIVATE)
    private val _entries = MutableStateFlow(loadEntries())
    val entries: StateFlow<List<SalaryEntry>> = _entries

    /** Used by the live SMS receiver. Same duplicate rules as [addManual]. */
    fun addEntry(entry: SalaryEntry) {
        addManual(entry)
    }

    /** Returns false if the same transaction/message is already saved. */
    fun addManual(entry: SalaryEntry): Boolean {
        val key = SalaryParser.dedupKey(entry.rawMessage)
        var added = false
        _entries.update { current ->
            val duplicate = current.any {
                SalaryParser.dedupKey(it.rawMessage) == key ||
                    (it.timestamp == entry.timestamp && it.amount == entry.amount && it.sender == entry.sender)
            }
            if (duplicate) {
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
                it.id == entry.id
            }
            persist(updated)
            updated
        }
    }

    /**
     * Replace the entry identified by [id] with [updated] (same id). Used by the transaction detail
     * screen and the reconciliation discrepancy resolver. Never touches any other entry or the
     * salary breakup. Returns false if no entry with that id is saved.
     */
    fun update(id: String, updated: SalaryEntry): Boolean {
        var found = false
        _entries.update { current ->
            if (current.none { it.id == id }) {
                current
            } else {
                found = true
                val next = current.map { if (it.id == id) updated.copy(id = id) else it }
                    .sortedByDescending { it.timestamp }
                persist(next)
                next
            }
        }
        return found
    }

    fun addEntries(newEntries: List<SalaryEntry>) {
        _entries.update { current ->
            val existingKeys = current.map { it.timestamp to it.amount }.toSet()
            val existingDedup = current.map { SalaryParser.dedupKey(it.rawMessage) }.toSet()
            val fresh = newEntries
                .filter {
                    (it.timestamp to it.amount) !in existingKeys &&
                        SalaryParser.dedupKey(it.rawMessage) !in existingDedup
                }
                .distinctBy { SalaryParser.dedupKey(it.rawMessage) }
            val sorted = (current + fresh).sortedByDescending { it.timestamp }
            persist(sorted)
            sorted
        }
    }

    private fun persist(list: List<SalaryEntry>) {
        val array = JSONArray()
        list.forEach {
            val obj = JSONObject()
            obj.put("id", it.id)
            obj.put("amount", it.amount)
            obj.put("timestamp", it.timestamp)
            obj.put("sender", it.sender)
            obj.put("rawMessage", it.rawMessage)
            val ded = JSONArray()
            it.deductions.forEach { d ->
                ded.put(JSONObject().put("name", d.name).put("amount", d.monthly))
            }
            obj.put("deductions", ded)
            array.put(obj)
        }
        prefs.edit().putString("entries", array.toString()).apply()
    }

    private fun loadEntries(): List<SalaryEntry> {
        val json = prefs.getString("entries", null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            val loaded = (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                val dedArray = obj.optJSONArray("deductions")
                val ded = if (dedArray == null) emptyList() else (0 until dedArray.length()).mapNotNull { j ->
                    val d = dedArray.optJSONObject(j) ?: return@mapNotNull null
                    val name = d.optString("name")
                    if (name.isEmpty()) null else BreakupItem(name, d.optDouble("amount", 0.0))
                }
                val id = obj.optString("id").ifEmpty { java.util.UUID.randomUUID().toString() }
                SalaryEntry(
                    amount = obj.getDouble("amount"),
                    timestamp = obj.getLong("timestamp"),
                    sender = obj.getString("sender"),
                    rawMessage = obj.getString("rawMessage"),
                    deductions = ded,
                    id = id
                )
            }
            // Pasted entries: use the date written in the SMS instead of the moment of pasting
            val fixed = loaded.map { e ->
                if (e.sender == "Pasted") {
                    val t = SalaryParser.messageTime(e.rawMessage)
                    if (t != null && t != e.timestamp) e.copy(timestamp = t) else e
                } else e
            }
            val sorted = fixed.sortedByDescending { it.timestamp }
            // Persist once if ids were just assigned or dates were just fixed, so the migration only runs once.
            val needsPersist = fixed != loaded || loaded.any { l -> array.let { a ->
                (0 until a.length()).any { i -> a.getJSONObject(i).optString("id").isEmpty() }
            } }
            if (needsPersist) persist(sorted)
            sorted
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
