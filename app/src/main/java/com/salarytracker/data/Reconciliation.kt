package com.salarytracker.data

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/**
 * One month of salary, reconciled. Pure calculation, no Android classes, covered by unit tests.
 *
 * Definitions (all money rounded to paise):
 * - received            = sum of the bank credits (saved entries) dated in the month
 * - gross               = sum of the earnings the user typed in Settings
 * - configuredDeductions= sum of the deductions the user typed in Settings (e.g. PF, ESI)
 * - expectedNet         = gross - configuredDeductions
 * - difference          = expectedNet - received (positive = received LESS than expected)
 * - categorised         = deductions the user typed on this month's payouts (reviewed by the user)
 * - unexplained         = difference - categorised. It is NEVER assumed to be a deduction.
 * - totalShortfall      = gross - received (everything between gross and the bank credit)
 * Without a typed breakup (gross = 0) no comparison is possible: difference, unexplained and
 * totalShortfall are 0.
 */
data class MonthSummary(
    val month: YearMonth,
    val entries: List<SalaryEntry>,
    val count: Int,
    val received: Double,
    val hasBreakup: Boolean,
    val gross: Double,
    val configuredDeductions: Double,
    val expectedNet: Double,
    val difference: Double,
    val categorised: Double,
    val unexplained: Double,
    val totalShortfall: Double
) {
    /** Deductions that are itemized: the configured ones plus those typed on the payouts. */
    val itemized: Double get() = Reconciliation.round2(configuredDeductions + categorised)

    /** Received / gross, 0..1 (0 when there is no breakup). */
    val progress: Float get() = if (gross <= 0.0) 0f else (received / gross).toFloat().coerceIn(0f, 1f)
}

/**
 * One Indian financial year (1 April startMonth.year -> 31 March the next year), summed from the
 * [MonthSummary] of every month in it that actually has a payout. Used by the All History FY
 * selector; never changes anything a [MonthSummary] already means, just totals it up.
 */
data class YearSummary(
    val startMonth: YearMonth,
    val endMonth: YearMonth,
    val count: Int,
    val hasBreakup: Boolean,
    val gross: Double,
    val received: Double,
    val expectedNet: Double,
    val difference: Double,
    val categorised: Double,
    val unexplained: Double,
    val itemized: Double
) {
    /** "2026-27" style label for the financial year this summary covers. */
    val label: String get() = startMonth.year.toString() + "-" + (endMonth.year % 100).toString().padStart(2, '0')
}

object Reconciliation {

    fun round2(value: Double): Double = Math.round(value * 100.0) / 100.0

    fun monthOf(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): YearMonth =
        YearMonth.from(Instant.ofEpochMilli(timestamp).atZone(zone))

    /** All-time total of bank credits. */
    fun allTimeReceived(entries: List<SalaryEntry>): Double = round2(entries.sumOf { it.amount })

    /** Months from the earliest entry to the later of (latest entry, [now]); just [now] when empty. */
    fun monthRange(
        entries: List<SalaryEntry>,
        now: YearMonth,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<YearMonth> {
        if (entries.isEmpty()) return listOf(now)
        val months = entries.map { monthOf(it.timestamp, zone) }
        val first = months.minOrNull() ?: now
        val lastEntry = months.maxOrNull() ?: now
        val last = if (lastEntry.isAfter(now)) lastEntry else now
        val result = mutableListOf<YearMonth>()
        var m = first
        while (!m.isAfter(last)) {
            result.add(m)
            m = m.plusMonths(1)
        }
        return result
    }

    fun summarize(
        entries: List<SalaryEntry>,
        breakup: Breakup,
        month: YearMonth,
        zone: ZoneId = ZoneId.systemDefault()
    ): MonthSummary {
        val inMonth = entries.filter { monthOf(it.timestamp, zone) == month }
        val received = round2(inMonth.sumOf { it.amount })
        val gross = round2(breakup.gross)
        val hasBreakup = gross > 0.0
        val configured = round2(breakup.totalDeductions)
        val categorised = round2(inMonth.sumOf { it.deductionTotal })
        val expectedNet = round2(gross - configured)
        val difference = if (hasBreakup) round2(expectedNet - received) else 0.0
        val unexplained = if (hasBreakup) round2(difference - categorised) else 0.0
        val shortfall = if (hasBreakup) round2(gross - received) else 0.0
        return MonthSummary(
            month = month,
            entries = inMonth,
            count = inMonth.size,
            received = received,
            hasBreakup = hasBreakup,
            gross = gross,
            configuredDeductions = configured,
            expectedNet = expectedNet,
            difference = difference,
            categorised = categorised,
            unexplained = unexplained,
            totalShortfall = shortfall
        )
    }

    /** The Indian financial year (starts 1 April) a given month falls in, as its starting calendar year. */
    fun financialYearOf(month: YearMonth): Int = if (month.monthValue >= 4) month.year else month.year - 1

    /** Financial years (starting year) from the earliest entry to the current one; just the current FY when empty. */
    fun financialYearRange(
        entries: List<SalaryEntry>,
        now: YearMonth,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<Int> {
        val currentFy = financialYearOf(now)
        if (entries.isEmpty()) return listOf(currentFy)
        val fys = entries.map { financialYearOf(monthOf(it.timestamp, zone)) }
        val first = fys.min()
        val last = maxOf(fys.max(), currentFy)
        return (first..last).toList()
    }

    /**
     * Sums the [MonthSummary] of every month in the financial year [fyStartYear] (1 April
     * [fyStartYear] to 31 March [fyStartYear]+1) that has at least one payout. A month with nothing
     * recorded contributes nothing (no phantom "expected but received 0" entries).
     */
    fun summarizeFinancialYear(
        entries: List<SalaryEntry>,
        breakup: Breakup,
        fyStartYear: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): YearSummary {
        val start = YearMonth.of(fyStartYear, 4)
        val end = YearMonth.of(fyStartYear + 1, 3)
        val months = mutableListOf<YearMonth>()
        var m = start
        while (!m.isAfter(end)) {
            months.add(m)
            m = m.plusMonths(1)
        }
        val withData = months.map { summarize(entries, breakup, it, zone) }.filter { it.count > 0 }
        return YearSummary(
            startMonth = start,
            endMonth = end,
            count = withData.sumOf { it.count },
            hasBreakup = breakup.gross > 0.0,
            gross = round2(withData.sumOf { it.gross }),
            received = round2(withData.sumOf { it.received }),
            expectedNet = round2(withData.sumOf { it.expectedNet }),
            difference = round2(withData.sumOf { it.difference }),
            categorised = round2(withData.sumOf { it.categorised }),
            unexplained = round2(withData.sumOf { it.unexplained }),
            itemized = round2(withData.sumOf { it.itemized })
        )
    }
}
