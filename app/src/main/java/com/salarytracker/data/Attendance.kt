package com.salarytracker.data

import java.time.LocalDate
import java.time.YearMonth

/** One day's attendance mark. PRESENT is the implicit default for an unmarked day. */
enum class DayStatus(val label: String) {
    PRESENT("Present"),
    PAID_LEAVE("Paid Leave"),
    HALF_DAY("Half Day"),
    UNPAID_LEAVE("Unpaid Leave (LOP)"),
    HOLIDAY("Holiday")
}

/**
 * One month's attendance, with an estimated Loss of Pay (LOP) amount for its Unpaid Leave and Half
 * Day marks. Pure calculation, no Android classes, unit tested.
 */
data class MonthAttendanceSummary(
    val month: YearMonth,
    val presentDays: Int,
    val paidLeaveDays: Int,
    val halfDays: Int,
    val unpaidLeaveDays: Int,
    val holidayDays: Int,
    val markedDays: Int,
    val totalDaysInMonth: Int,
    /** Unpaid Leave days + 0.5 per Half Day. */
    val lopUnits: Double,
    val dailyRate: Double,
    val lopAmount: Double
)

object Attendance {

    fun round2(value: Double): Double = Math.round(value * 100.0) / 100.0

    /**
     * Estimates Loss of Pay from the days marked Unpaid Leave or Half Day in [month]. The daily
     * rate is gross / calendar days in the month (NOT working days only) - a common convention but
     * not a universal one; some employers only divide by working days, which this does not model.
     * [gross] 0 (no salary breakup typed yet) gives a daily rate and LOP amount of 0 - the day counts
     * are still correct and shown regardless.
     */
    fun summarizeMonth(
        records: Map<LocalDate, DayStatus>,
        month: YearMonth,
        gross: Double
    ): MonthAttendanceSummary {
        val inMonth = records.filterKeys { YearMonth.from(it) == month }
        val totalDays = month.lengthOfMonth()
        val present = inMonth.values.count { it == DayStatus.PRESENT }
        val paid = inMonth.values.count { it == DayStatus.PAID_LEAVE }
        val half = inMonth.values.count { it == DayStatus.HALF_DAY }
        val unpaid = inMonth.values.count { it == DayStatus.UNPAID_LEAVE }
        val holiday = inMonth.values.count { it == DayStatus.HOLIDAY }
        val lopUnits = unpaid + half * 0.5
        val dailyRate = if (totalDays > 0) round2(gross / totalDays) else 0.0
        val lopAmount = round2(dailyRate * lopUnits)
        return MonthAttendanceSummary(
            month = month,
            presentDays = present,
            paidLeaveDays = paid,
            halfDays = half,
            unpaidLeaveDays = unpaid,
            holidayDays = holidayCount(holiday),
            markedDays = inMonth.size,
            totalDaysInMonth = totalDays,
            lopUnits = lopUnits,
            dailyRate = dailyRate,
            lopAmount = lopAmount
        )
    }

    private fun holidayCount(n: Int): Int = n

    /**
     * Expected pay for [month]: the typed breakup's Net Pay (gross - listed deductions) minus the
     * attendance-based LOP for that month. Never below 0. 0 when no breakup has been typed yet.
     */
    fun expectedPay(
        records: Map<LocalDate, DayStatus>,
        month: YearMonth,
        breakup: Breakup
    ): Double {
        if (breakup.gross <= 0.0) return 0.0
        val lop = summarizeMonth(records, month, breakup.gross).lopAmount
        return round2((breakup.netPay - lop).coerceAtLeast(0.0))
    }
}
