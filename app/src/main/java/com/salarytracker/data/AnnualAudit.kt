package com.salarytracker.data

import java.time.YearMonth
import java.time.ZoneId

/**
 * Annual Salary Audit - pure calculation, no Android classes, covered by unit tests.
 *
 * One Indian financial year (1 April - 31 March) = 12 months. A month is COVERED when at least one
 * payout is saved in it. Only covered months go into the totals, so a partial audit never invents
 * numbers for months with no record. A month with no payout is MISSING when it is not after "now"
 * (a possible missing payment), UPCOMING when it is still in the future.
 *
 * What the app can and cannot know (nothing here is assumed about the employer or the law):
 * - expected gross / deductions = exactly what the user typed in the Settings breakup, every month
 *   (there is no salary revision history yet, so every month uses the same breakup);
 * - leave deduction = an optional per-month amount supplied by the caller (see leave calendar);
 *   deductions such as PF are NOT recalculated for leave - that would be an assumption;
 * - the bank credit is the only actual figure, so the actual total taken between gross and the bank
 *   ("implied deductions") is gross - received. The real gross on a payslip is not stored.
 *
 * Status: COMPLETE only when all 12 months are covered and a breakup exists. Even then it only means
 * "all months were compared against the typed breakup", not that the employer's policy is known.
 */
enum class MonthState { COVERED, MISSING, UPCOMING }

enum class AuditStatus {
    /** No payout saved in this financial year. Nothing to audit. */
    NO_DATA,
    /** Payouts exist but no salary breakup is typed, so there is nothing to compare them with. */
    NO_BREAKUP,
    /** Some months have records, some do not. Everything shown is a partial estimate. */
    PARTIAL,
    /** All 12 months have records and a breakup exists. */
    COMPLETE
}

data class AuditMonth(
    val month: YearMonth,
    val state: MonthState,
    val payoutCount: Int,
    /** Gross from the typed breakup (0 when no breakup). */
    val expectedGross: Double,
    /** Unpaid-leave amount supplied for this month (0 when none). */
    val leaveDeduction: Double,
    /** Deductions typed in the breakup (0 when no breakup). */
    val expectedDeductions: Double,
    /** expectedGross - leaveDeduction - expectedDeductions. */
    val expectedNet: Double,
    /** Sum of bank credits in the month (0 for MISSING / UPCOMING). */
    val received: Double,
    /** expectedGross - received for COVERED months with a breakup, else 0: everything taken between gross and the bank. */
    val impliedDeductions: Double,
    /** expectedNet - received (positive = received LESS than expected). 0 unless COVERED with a breakup. */
    val difference: Double,
    /** Deductions the user typed on this month's payouts (reviewed by the user). */
    val categorised: Double,
    /** difference - categorised. Never assumed to be a deduction. */
    val unexplained: Double
) {
    val excessDeductions: Double get() = if (difference > 0.0) difference else 0.0
    val lowerDeductions: Double get() = if (difference < 0.0) -difference else 0.0
}

/** One breakup line; [total] = monthly x covered months only. */
data class AuditLine(val name: String, val monthly: Double, val total: Double)

data class AnnualAudit(
    val fyStartYear: Int,
    val label: String,
    val status: AuditStatus,
    val hasBreakup: Boolean,
    val coveredCount: Int,
    val months: List<AuditMonth>,
    val missingMonths: List<YearMonth>,
    val upcomingMonths: List<YearMonth>,
    /** All figures below sum the COVERED months only. */
    val expectedGross: Double,
    val leaveDeduction: Double,
    val expectedDeductions: Double,
    val expectedNet: Double,
    val received: Double,
    val impliedDeductions: Double,
    val difference: Double,
    val categorised: Double,
    val unexplained: Double,
    /** Sum of the expected net salary of MISSING months: what a possible missing payment would be worth. */
    val missingPaymentsExpectedNet: Double,
    val earnings: List<AuditLine>,
    val deductions: List<AuditLine>
) {
    val totalMonths: Int get() = AnnualAuditor.MONTHS
    val coverageText: String get() = coveredCount.toString() + "/" + AnnualAuditor.MONTHS

    /** True only for a complete 12-month audit. Everything else must be shown as an estimate. */
    val isVerified: Boolean get() = status == AuditStatus.COMPLETE
    val isEstimate: Boolean get() = !isVerified

    /** Sum of the per-month positive differences: possible excess deductions (or lower salary received). */
    val excessDeductions: Double
        get() = Reconciliation.round2(months.filter { it.state == MonthState.COVERED }.sumOf { it.excessDeductions })

    /** Sum of the per-month negative differences: months where more than expected was received. */
    val lowerDeductions: Double
        get() = Reconciliation.round2(months.filter { it.state == MonthState.COVERED }.sumOf { it.lowerDeductions })
}

object AnnualAuditor {

    const val MONTHS = 12

    private fun r(value: Double): Double = Reconciliation.round2(value)

    /**
     * Audits the financial year starting 1 April [fyStartYear].
     * [now] decides which uncovered months are MISSING (not after now) and which are UPCOMING.
     * [leaveDeductions] = optional unpaid-leave amount per month (empty = none).
     */
    fun audit(
        entries: List<SalaryEntry>,
        breakup: Breakup,
        fyStartYear: Int,
        now: YearMonth,
        zone: ZoneId = ZoneId.systemDefault(),
        leaveDeductions: Map<YearMonth, Double> = emptyMap()
    ): AnnualAudit {
        val hasBreakup = breakup.gross > 0.0
        val gross = if (hasBreakup) r(breakup.gross) else 0.0
        val configured = if (hasBreakup) r(breakup.totalDeductions) else 0.0
        val start = YearMonth.of(fyStartYear, 4)

        val rows = (0 until MONTHS).map { i ->
            val m = start.plusMonths(i.toLong())
            val s = Reconciliation.summarize(entries, breakup, m, zone)
            val state = when {
                s.count > 0 -> MonthState.COVERED
                m.isAfter(now) -> MonthState.UPCOMING
                else -> MonthState.MISSING
            }
            val leave = if (hasBreakup) r(leaveDeductions[m] ?: 0.0) else 0.0
            val expectedNet = if (hasBreakup) r(gross - leave - configured) else 0.0
            val isCovered = state == MonthState.COVERED
            val difference = if (hasBreakup && isCovered) r(expectedNet - s.received) else 0.0
            val implied = if (hasBreakup && isCovered) r(gross - s.received) else 0.0
            val categorised = if (isCovered) s.categorised else 0.0
            val unexplained = if (hasBreakup && isCovered) r(difference - categorised) else 0.0
            AuditMonth(
                month = m,
                state = state,
                payoutCount = s.count,
                expectedGross = gross,
                leaveDeduction = leave,
                expectedDeductions = configured,
                expectedNet = expectedNet,
                received = if (isCovered) s.received else 0.0,
                impliedDeductions = implied,
                difference = difference,
                categorised = categorised,
                unexplained = unexplained
            )
        }

        val covered = rows.filter { it.state == MonthState.COVERED }
        val missing = rows.filter { it.state == MonthState.MISSING }
        val status = when {
            covered.isEmpty() -> AuditStatus.NO_DATA
            !hasBreakup -> AuditStatus.NO_BREAKUP
            covered.size == MONTHS -> AuditStatus.COMPLETE
            else -> AuditStatus.PARTIAL
        }
        val n = covered.size.toDouble()
        return AnnualAudit(
            fyStartYear = fyStartYear,
            label = fyStartYear.toString() + "-" + ((fyStartYear + 1) % 100).toString().padStart(2, '0'),
            status = status,
            hasBreakup = hasBreakup,
            coveredCount = covered.size,
            months = rows,
            missingMonths = missing.map { it.month },
            upcomingMonths = rows.filter { it.state == MonthState.UPCOMING }.map { it.month },
            expectedGross = r(covered.sumOf { it.expectedGross }),
            leaveDeduction = r(covered.sumOf { it.leaveDeduction }),
            expectedDeductions = r(covered.sumOf { it.expectedDeductions }),
            expectedNet = r(covered.sumOf { it.expectedNet }),
            received = r(covered.sumOf { it.received }),
            impliedDeductions = r(covered.sumOf { it.impliedDeductions }),
            difference = r(covered.sumOf { it.difference }),
            categorised = r(covered.sumOf { it.categorised }),
            unexplained = r(covered.sumOf { it.unexplained }),
            missingPaymentsExpectedNet = r(missing.sumOf { it.expectedNet }),
            earnings = breakup.earnings.map { AuditLine(it.name, it.monthly, r(it.monthly * n)) },
            deductions = breakup.deductions.map { AuditLine(it.name, it.monthly, r(it.monthly * n)) }
        )
    }
}
