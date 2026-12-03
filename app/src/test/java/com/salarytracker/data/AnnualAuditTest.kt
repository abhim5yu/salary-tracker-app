package com.salarytracker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth
import java.time.ZoneId

class AnnualAuditTest {

    private val zone = ZoneId.of("Asia/Kolkata")

    // Spec example: gross 13,000, PF 780, ESI 98 -> expected net 12,122
    private val breakup = Breakup(
        earnings = listOf(BreakupItem("Basic", 13000.0)),
        deductions = listOf(BreakupItem("PF", 780.0), BreakupItem("ESI", 98.0))
    )

    private fun entry(month: YearMonth, amount: Double, deductions: List<BreakupItem> = emptyList()) = SalaryEntry(
        amount = amount,
        timestamp = month.atDay(5).atStartOfDay(zone).toInstant().toEpochMilli(),
        sender = "Employer",
        rawMessage = "salary",
        deductions = deductions
    )

    private fun fyMonths(): List<YearMonth> = (0 until 12).map { YearMonth.of(2026, 4).plusMonths(it.toLong()) }

    private fun audit(
        entries: List<SalaryEntry>,
        now: YearMonth,
        b: Breakup = breakup,
        leave: Map<YearMonth, Double> = emptyMap()
    ) = AnnualAuditor.audit(entries, b, 2026, now, zone, leave)

    @Test
    fun noRecords_isNoData_withEveryPastMonthMissing() {
        val a = audit(emptyList(), YearMonth.of(2026, 12))
        assertEquals(AuditStatus.NO_DATA, a.status)
        assertEquals("0/12", a.coverageText)
        assertEquals(9, a.missingMonths.size) // Apr..Dec
        assertEquals(3, a.upcomingMonths.size) // Jan..Mar
        assertTrue(a.isEstimate)
        assertFalse(a.isVerified)
    }

    @Test
    fun twoMonths_isPartial_estimateNeverVerified() {
        val entries = listOf(
            entry(YearMonth.of(2026, 11), 11314.0),
            entry(YearMonth.of(2026, 12), 12122.0)
        )
        val a = audit(entries, YearMonth.of(2026, 12))
        assertEquals(AuditStatus.PARTIAL, a.status)
        assertEquals("2/12", a.coverageText)
        assertEquals(2, a.coveredCount)
        assertEquals(7, a.missingMonths.size) // Apr..Oct
        assertEquals(YearMonth.of(2026, 4), a.missingMonths.first())
        assertEquals(3, a.upcomingMonths.size)
        assertTrue(a.isEstimate)
        assertFalse(a.isVerified)
        // Totals use the two covered months only
        assertEquals(26000.0, a.expectedGross, 0.001)
        assertEquals(24244.0, a.expectedNet, 0.001)
        assertEquals(23436.0, a.received, 0.001)
        assertEquals(808.0, a.difference, 0.001)
        assertEquals(808.0, a.excessDeductions, 0.001)
        assertEquals(0.0, a.lowerDeductions, 0.001)
        assertEquals(808.0, a.unexplained, 0.001)
        // Implied deductions = gross - received = 26000 - 23436
        assertEquals(2564.0, a.impliedDeductions, 0.001)
        // Missing months are worth 7 x expected net, shown separately and NOT in the totals
        assertEquals(84854.0, a.missingPaymentsExpectedNet, 0.001)
    }

    @Test
    fun twelveMonths_isCompleteAndVerified() {
        val entries = fyMonths().map { entry(it, 12122.0) }
        val a = audit(entries, YearMonth.of(2027, 4))
        assertEquals(AuditStatus.COMPLETE, a.status)
        assertTrue(a.isVerified)
        assertFalse(a.isEstimate)
        assertEquals("12/12", a.coverageText)
        assertTrue(a.missingMonths.isEmpty())
        assertTrue(a.upcomingMonths.isEmpty())
        assertEquals(145464.0, a.received, 0.001)
        assertEquals(156000.0, a.expectedGross, 0.001)
        assertEquals(0.0, a.difference, 0.001)
    }

    @Test
    fun elevenOfTwelve_isPartial_andNamesTheMissingMonth() {
        val skipped = YearMonth.of(2027, 1)
        val entries = fyMonths().filter { it != skipped }.map { entry(it, 12122.0) }
        val a = audit(entries, YearMonth.of(2027, 4))
        assertEquals(AuditStatus.PARTIAL, a.status)
        assertEquals("11/12", a.coverageText)
        assertEquals(listOf(skipped), a.missingMonths)
        assertEquals(12122.0, a.missingPaymentsExpectedNet, 0.001)
        assertFalse(a.isVerified)
    }

    @Test
    fun payoutsWithoutBreakup_cannotBeCompared() {
        val entries = listOf(entry(YearMonth.of(2026, 12), 11314.0))
        val a = audit(entries, YearMonth.of(2026, 12), b = Breakup())
        assertEquals(AuditStatus.NO_BREAKUP, a.status)
        assertFalse(a.hasBreakup)
        assertEquals(11314.0, a.received, 0.001)
        assertEquals(0.0, a.expectedGross, 0.001)
        assertEquals(0.0, a.difference, 0.001)
        assertEquals(0.0, a.unexplained, 0.001)
    }

    @Test
    fun itemizedDeductionOnAPayout_reducesUnexplained_notTheDifference() {
        val entries = listOf(
            entry(YearMonth.of(2026, 12), 11314.0, listOf(BreakupItem("Loss of Pay", 808.0)))
        )
        val a = audit(entries, YearMonth.of(2026, 12))
        assertEquals(808.0, a.difference, 0.001)
        assertEquals(808.0, a.categorised, 0.001)
        assertEquals(0.0, a.unexplained, 0.001)
    }

    @Test
    fun receivedMoreThanExpected_isLowerDeductions() {
        val entries = listOf(entry(YearMonth.of(2026, 12), 12622.0))
        val a = audit(entries, YearMonth.of(2026, 12))
        assertEquals(-500.0, a.difference, 0.001)
        assertEquals(0.0, a.excessDeductions, 0.001)
        assertEquals(500.0, a.lowerDeductions, 0.001)
    }

    @Test
    fun leaveDeduction_lowersExpectedNet() {
        val nov = YearMonth.of(2026, 11)
        val leave = mapOf(nov to 500.0)
        val matching = audit(listOf(entry(nov, 11622.0)), nov, leave = leave)
        assertEquals(11622.0, matching.expectedNet, 0.001)
        assertEquals(500.0, matching.leaveDeduction, 0.001)
        assertEquals(0.0, matching.difference, 0.001)
        // Without the leave the same payout would look 500 short of 12122... and with it paid in full it is 500 over
        val paidFull = audit(listOf(entry(nov, 12122.0)), nov, leave = leave)
        assertEquals(-500.0, paidFull.difference, 0.001)
    }

    @Test
    fun leaveInUncoveredMonth_doesNotChangeTotals() {
        val oct = YearMonth.of(2026, 10)
        val nov = YearMonth.of(2026, 11)
        val a = audit(listOf(entry(nov, 12122.0)), nov, leave = mapOf(oct to 900.0))
        assertEquals(0.0, a.leaveDeduction, 0.001)
        assertEquals(0.0, a.difference, 0.001)
    }

    @Test
    fun recordsOutsideTheFinancialYear_areIgnored() {
        val entries = listOf(
            entry(YearMonth.of(2026, 3), 12122.0), // belongs to FY 2025-26
            entry(YearMonth.of(2027, 4), 12122.0)  // belongs to FY 2027-28
        )
        val a = audit(entries, YearMonth.of(2027, 4))
        assertEquals(AuditStatus.NO_DATA, a.status)
        assertEquals(0, a.coveredCount)
        assertEquals(0.0, a.received, 0.001)
    }

    @Test
    fun monthsRunAprilToMarch_withFinancialYearLabel() {
        val a = audit(emptyList(), YearMonth.of(2026, 12))
        assertEquals(12, a.months.size)
        assertEquals(YearMonth.of(2026, 4), a.months.first().month)
        assertEquals(YearMonth.of(2027, 3), a.months.last().month)
        assertEquals("2026-27", a.label)
    }

    @Test
    fun annualBreakupLines_coverOnlyTheCoveredMonths() {
        val entries = listOf(
            entry(YearMonth.of(2026, 11), 12122.0),
            entry(YearMonth.of(2026, 12), 12122.0)
        )
        val a = audit(entries, YearMonth.of(2026, 12))
        assertEquals(26000.0, a.earnings.first { it.name == "Basic" }.total, 0.001)
        assertEquals(1560.0, a.deductions.first { it.name == "PF" }.total, 0.001)
        assertEquals(13000.0, a.earnings.first().monthly, 0.001)
    }

    @Test
    fun twoPayoutsInOneMonth_areSummedAndCountedOnce() {
        val nov = YearMonth.of(2026, 11)
        val entries = listOf(entry(nov, 10000.0), entry(nov, 2122.0))
        val a = audit(entries, nov)
        assertEquals(1, a.coveredCount)
        assertEquals(2, a.months.first { it.month == nov }.payoutCount)
        assertEquals(12122.0, a.received, 0.001)
        assertEquals(0.0, a.difference, 0.001)
    }
}
