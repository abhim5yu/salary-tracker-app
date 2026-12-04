package com.salarytracker.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class AttendanceTest {

    private val dec = YearMonth.of(2026, 12) // 31 days

    @Test
    fun unpaidLeaveDaysCostOneFullDailyRateEach() {
        val records = mapOf(
            LocalDate.of(2026, 12, 5) to DayStatus.UNPAID_LEAVE,
            LocalDate.of(2026, 12, 6) to DayStatus.UNPAID_LEAVE
        )
        // gross 31,000 -> daily rate 1,000 exactly over 31 days
        val s = Attendance.summarizeMonth(records, dec, 31000.0)
        assertEquals(2, s.unpaidLeaveDays)
        assertEquals(0, s.halfDays)
        assertEquals(2.0, s.lopUnits, 0.001)
        assertEquals(1000.0, s.dailyRate, 0.001)
        assertEquals(2000.0, s.lopAmount, 0.001)
    }

    @Test
    fun halfDaysCostHalfTheDailyRate() {
        val records = mapOf(LocalDate.of(2026, 12, 10) to DayStatus.HALF_DAY)
        val s = Attendance.summarizeMonth(records, dec, 31000.0)
        assertEquals(1, s.halfDays)
        assertEquals(0.5, s.lopUnits, 0.001)
        assertEquals(500.0, s.lopAmount, 0.001)
    }

    @Test
    fun paidLeaveAndHolidayNeverCostAnything() {
        val records = mapOf(
            LocalDate.of(2026, 12, 1) to DayStatus.PAID_LEAVE,
            LocalDate.of(2026, 12, 2) to DayStatus.HOLIDAY,
            LocalDate.of(2026, 12, 3) to DayStatus.PRESENT
        )
        val s = Attendance.summarizeMonth(records, dec, 31000.0)
        assertEquals(1, s.paidLeaveDays)
        assertEquals(1, s.holidayDays)
        assertEquals(1, s.presentDays)
        assertEquals(0.0, s.lopUnits, 0.0)
        assertEquals(0.0, s.lopAmount, 0.0)
        assertEquals(3, s.markedDays)
    }

    @Test
    fun zeroGrossGivesZeroLopEvenWithUnpaidLeave() {
        // No salary breakup typed yet: day counts still correct, but no LOP amount is implied.
        val records = mapOf(LocalDate.of(2026, 12, 5) to DayStatus.UNPAID_LEAVE)
        val s = Attendance.summarizeMonth(records, dec, 0.0)
        assertEquals(1, s.unpaidLeaveDays)
        assertEquals(0.0, s.dailyRate, 0.0)
        assertEquals(0.0, s.lopAmount, 0.0)
    }

    @Test
    fun onlyMarksInTheGivenMonthAreCounted() {
        val records = mapOf(
            LocalDate.of(2026, 12, 5) to DayStatus.UNPAID_LEAVE,
            LocalDate.of(2026, 11, 5) to DayStatus.UNPAID_LEAVE,
            LocalDate.of(2027, 1, 2) to DayStatus.UNPAID_LEAVE
        )
        val s = Attendance.summarizeMonth(records, dec, 31000.0)
        assertEquals(1, s.unpaidLeaveDays)
        assertEquals(1, s.markedDays)
    }

    @Test
    fun totalDaysInMonthMatchesCalendarLength() {
        val s = Attendance.summarizeMonth(emptyMap(), dec, 31000.0)
        assertEquals(31, s.totalDaysInMonth)
        val feb = YearMonth.of(2027, 2)
        val sFeb = Attendance.summarizeMonth(emptyMap(), feb, 28000.0)
        assertEquals(28, sFeb.totalDaysInMonth)
    }

    @Test
    fun expectedPaySubtractsAttendanceLopFromBreakupNetPay() {
        // gross 13,000, PF 780, ESI 98 -> netPay 12,122 (the spec example from Reconciliation)
        val breakup = Breakup(
            earnings = listOf(BreakupItem("Basic", 13000.0)),
            deductions = listOf(BreakupItem("PF", 780.0), BreakupItem("ESI", 98.0))
        )
        val records = mapOf(
            LocalDate.of(2026, 12, 1) to DayStatus.UNPAID_LEAVE,
            LocalDate.of(2026, 12, 2) to DayStatus.UNPAID_LEAVE,
            LocalDate.of(2026, 12, 3) to DayStatus.UNPAID_LEAVE
        )
        // daily rate = 13000 / 31 = 419.3548... -> LOP for 3 days = 1258.06 (rounded to paise)
        val expected = Attendance.round2(12122.0 - Attendance.round2(13000.0 / 31 * 3))
        assertEquals(expected, Attendance.expectedPay(breakup, records, dec), 0.01)
    }

    @Test
    fun expectedPayIsBreakupNetPayWithNoAttendanceMarks() {
        val breakup = Breakup(
            earnings = listOf(BreakupItem("Basic", 13000.0)),
            deductions = listOf(BreakupItem("PF", 780.0), BreakupItem("ESI", 98.0))
        )
        assertEquals(12122.0, Attendance.expectedPay(breakup, emptyMap(), dec), 0.01)
    }

    @Test
    fun expectedPayIsZeroWithoutATypedBreakup() {
        val records = mapOf(LocalDate.of(2026, 12, 1) to DayStatus.UNPAID_LEAVE)
        assertEquals(0.0, Attendance.expectedPay(Breakup(), records, dec), 0.0)
    }
}
