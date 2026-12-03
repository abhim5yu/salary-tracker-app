package com.salarytracker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

class ReconciliationTest {

    private val zone = ZoneId.of("Asia/Kolkata")

    private fun ts(y: Int, m: Int, d: Int, h: Int = 11, min: Int = 0): Long =
        ZonedDateTime.of(y, m, d, h, min, 0, 0, zone).toInstant().toEpochMilli()

    private fun entry(
        amount: Double,
        time: Long,
        deductions: List<BreakupItem> = emptyList()
    ) = SalaryEntry(amount, time, "Test", "raw " + time + " " + amount, deductions)

    // Gross 13,000 and listed deductions PF 780 + ESI 98
    private val breakup = Breakup(
        earnings = listOf(
            BreakupItem("Basic", 6500.0),
            BreakupItem("HRA", 2600.0),
            BreakupItem("Conveyance", 1300.0),
            BreakupItem("Special", 600.0),
            BreakupItem("City", 2000.0)
        ),
        deductions = listOf(BreakupItem("PF", 780.0), BreakupItem("ESI", 98.0))
    )

    private val dec = YearMonth.of(2026, 12)
    private val nov = YearMonth.of(2026, 11)

    @Test
    fun specExample_unexplainedDifferenceIsNotAssumedToBeDeduction() {
        val s = Reconciliation.summarize(listOf(entry(11314.0, ts(2026, 12, 2))), breakup, dec, zone)
        assertEquals(13000.0, s.gross, 0.001)
        assertEquals(878.0, s.configuredDeductions, 0.001)
        assertEquals(12122.0, s.expectedNet, 0.001)
        assertEquals(11314.0, s.received, 0.001)
        assertEquals(808.0, s.difference, 0.001)
        assertEquals(0.0, s.categorised, 0.001)
        assertEquals(808.0, s.unexplained, 0.001)
        assertEquals(1686.0, s.totalShortfall, 0.001)
        assertEquals(878.0, s.itemized, 0.001)
        assertTrue(s.hasBreakup)
    }

    @Test
    fun categorisedDeductionsReduceTheUnexplainedPart() {
        val e = entry(11314.0, ts(2026, 12, 2), listOf(BreakupItem("Other", 808.0)))
        val s = Reconciliation.summarize(listOf(e), breakup, dec, zone)
        assertEquals(808.0, s.difference, 0.001)
        assertEquals(808.0, s.categorised, 0.001)
        assertEquals(0.0, s.unexplained, 0.001)
        assertEquals(1686.0, s.itemized, 0.001)
        assertEquals(1686.0, s.totalShortfall, 0.001)
    }

    @Test
    fun monthlyAndAllTimeTotalsAreIndependent() {
        val entries = listOf(
            entry(5884.0, ts(2026, 11, 2)),
            entry(11314.0, ts(2026, 12, 2))
        )
        val d = Reconciliation.summarize(entries, breakup, dec, zone)
        val n = Reconciliation.summarize(entries, breakup, nov, zone)
        assertEquals(11314.0, d.received, 0.001)
        assertEquals(1, d.count)
        assertEquals(5884.0, n.received, 0.001)
        assertEquals(1, n.count)
        assertEquals(17198.0, Reconciliation.allTimeReceived(entries), 0.001)
    }

    @Test
    fun severalPayoutsInOneMonthAreAdded() {
        val entries = listOf(entry(6000.0, ts(2026, 12, 2)), entry(5314.0, ts(2026, 12, 20)))
        val s = Reconciliation.summarize(entries, breakup, dec, zone)
        assertEquals(11314.0, s.received, 0.001)
        assertEquals(2, s.count)
        assertEquals(808.0, s.difference, 0.001)
    }

    @Test
    fun receivingMoreThanExpectedGivesNegativeDifference() {
        val s = Reconciliation.summarize(listOf(entry(13500.0, ts(2026, 12, 2))), breakup, dec, zone)
        assertEquals(-1378.0, s.difference, 0.001)
        assertEquals(-1378.0, s.unexplained, 0.001)
    }

    @Test
    fun withoutBreakupNothingIsCompared() {
        val s = Reconciliation.summarize(listOf(entry(11314.0, ts(2026, 12, 2))), Breakup(), dec, zone)
        assertFalse(s.hasBreakup)
        assertEquals(11314.0, s.received, 0.001)
        assertEquals(0.0, s.difference, 0.0)
        assertEquals(0.0, s.unexplained, 0.0)
        assertEquals(0.0, s.totalShortfall, 0.0)
        assertEquals(0f, s.progress, 0f)
    }

    @Test
    fun moneyIsRoundedToPaise() {
        val entries = listOf(entry(0.1, ts(2026, 12, 2)), entry(0.2, ts(2026, 12, 3)))
        assertEquals(0.3, Reconciliation.summarize(entries, Breakup(), dec, zone).received, 0.0)
        assertEquals(0.3, Reconciliation.allTimeReceived(entries), 0.0)
    }

    @Test
    fun monthBoundaryUsesTheGivenTimeZone() {
        val lateDec = entry(100.0, ts(2026, 12, 31, 23, 30))
        val earlyJan = entry(200.0, ts(2027, 1, 1, 0, 30))
        assertEquals(dec, Reconciliation.monthOf(lateDec.timestamp, zone))
        assertEquals(YearMonth.of(2027, 1), Reconciliation.monthOf(earlyJan.timestamp, zone))
    }

    @Test
    fun monthRangeRunsFromFirstEntryToNow() {
        val entries = listOf(entry(1.0, ts(2026, 12, 2)), entry(1.0, ts(2026, 10, 5)))
        val range = Reconciliation.monthRange(entries, dec, zone)
        assertEquals(listOf(YearMonth.of(2026, 10), nov, dec), range)
        assertEquals(listOf(dec), Reconciliation.monthRange(emptyList(), dec, zone))
    }

    @Test
    fun progressIsReceivedOverGross() {
        val s = Reconciliation.summarize(listOf(entry(6500.0, ts(2026, 12, 2))), breakup, dec, zone)
        assertEquals(0.5f, s.progress, 0.0001f)
    }

    @Test
    fun discrepancyResolver_negativeDeductionItemExplainsAnOverpayment() {
        // Overtime/Bonus from the discrepancy resolver is stored as a NEGATIVE itemized amount,
        // since it explains why received was MORE than expected, not a deduction.
        val e = entry(13500.0, ts(2026, 12, 2), listOf(BreakupItem("Overtime / Bonus", -1378.0)))
        val s = Reconciliation.summarize(listOf(e), breakup, dec, zone)
        assertEquals(-1378.0, s.difference, 0.001)
        assertEquals(-1378.0, s.categorised, 0.001)
        assertEquals(0.0, s.unexplained, 0.001)
    }

    @Test
    fun discrepancyResolver_lossOfPayItemExplainsAShortfall() {
        // Loss of Pay is stored as a POSITIVE itemized amount: it explains why received was LESS.
        val e = entry(11314.0, ts(2026, 12, 2), listOf(BreakupItem("Loss of Pay", 808.0)))
        val s = Reconciliation.summarize(listOf(e), breakup, dec, zone)
        assertEquals(808.0, s.difference, 0.001)
        assertEquals(808.0, s.categorised, 0.001)
        assertEquals(0.0, s.unexplained, 0.001)
    }

    @Test
    fun financialYear_aprilToMarchBoundary() {
        // FY 2026-27 = Apr 2026 .. Mar 2027. 31 Mar 2026 is still FY 2025-26; 1 Apr 2026 is FY 2026-27.
        assertEquals(2025, Reconciliation.financialYearOf(YearMonth.of(2026, 3)))
        assertEquals(2026, Reconciliation.financialYearOf(YearMonth.of(2026, 4)))
        assertEquals(2026, Reconciliation.financialYearOf(YearMonth.of(2027, 3)))
        assertEquals(2027, Reconciliation.financialYearOf(YearMonth.of(2027, 4)))
    }

    @Test
    fun financialYearRange_fromFirstEntryToCurrentFy() {
        val entries = listOf(entry(1.0, ts(2025, 5, 1)), entry(1.0, ts(2026, 12, 2)))
        assertEquals(listOf(2025, 2026), Reconciliation.financialYearRange(entries, dec, zone))
        assertEquals(listOf(2026), Reconciliation.financialYearRange(emptyList(), dec, zone))
    }

    @Test
    fun summarizeFinancialYear_sumsOnlyMonthsWithAPayout() {
        // One payout in Dec 2026 (FY 2026-27) matching the spec example, nothing else in that FY.
        val e = entry(11314.0, ts(2026, 12, 2))
        val y = Reconciliation.summarizeFinancialYear(listOf(e), breakup, 2026, zone)
        assertEquals(YearMonth.of(2026, 4), y.startMonth)
        assertEquals(YearMonth.of(2027, 3), y.endMonth)
        assertEquals("2026-27", y.label)
        assertEquals(1, y.count)
        assertEquals(13000.0, y.gross, 0.001)
        assertEquals(11314.0, y.received, 0.001)
        assertEquals(12122.0, y.expectedNet, 0.001)
        assertEquals(808.0, y.difference, 0.001)
        assertEquals(808.0, y.unexplained, 0.001)
        assertEquals(878.0, y.itemized, 0.001)
    }

    @Test
    fun summarizeFinancialYear_addsEveryMonthWithAPayoutInTheYear() {
        val entries = listOf(entry(11314.0, ts(2026, 12, 2)), entry(5884.0, ts(2027, 1, 5)))
        val y = Reconciliation.summarizeFinancialYear(entries, breakup, 2026, zone)
        assertEquals(2, y.count)
        assertEquals(26000.0, y.gross, 0.001) // two months' worth of gross
        assertEquals(17198.0, y.received, 0.001)
    }

    @Test
    fun summarizeFinancialYear_emptyYearHasNoCount() {
        val e = entry(11314.0, ts(2026, 12, 2))
        val y = Reconciliation.summarizeFinancialYear(listOf(e), breakup, 2024, zone)
        assertEquals(0, y.count)
        assertEquals(0.0, y.received, 0.0)
        assertEquals(0.0, y.gross, 0.0)
    }
}
