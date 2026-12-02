package com.salarytracker.data

data class SalaryEntry(
    val amount: Double,
    val timestamp: Long,
    val sender: String,
    val rawMessage: String,
    /** Itemized deductions the user typed for this payout (empty for SMS entries and older saves). */
    val deductions: List<BreakupItem> = emptyList()
) {
    val deductionTotal: Double get() = deductions.sumOf { it.monthly }
}
