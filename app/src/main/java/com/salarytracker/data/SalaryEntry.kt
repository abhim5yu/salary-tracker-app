package com.salarytracker.data

import java.util.UUID

data class SalaryEntry(
    val amount: Double,
    val timestamp: Long,
    val sender: String,
    val rawMessage: String,
    /** Itemized deductions the user typed for this payout (empty for SMS entries and older saves). */
    val deductions: List<BreakupItem> = emptyList(),
    /**
     * Stable identity for edit/delete, independent of amount/date/message. Entries saved before
     * 0.13.0 have none stored; the repository assigns one on load and persists it once.
     */
    val id: String = UUID.randomUUID().toString()
) {
    val deductionTotal: Double get() = deductions.sumOf { it.monthly }
}
