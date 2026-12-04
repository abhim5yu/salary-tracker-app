package com.salarytracker.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ExpectedPayTest {

    private val dec = YearMonth.of(2026, 12) // 31 days

    private val breakup = Breakup(
        earnings = listOf(BreakupItem("Basic", 13000.0)),
        deductions = listOf(BreakupItem("PF", 780.0), BreakupItem("ESI", 98.0))
    ) // net 12,122

    @Test
    fun noMarksGivesFullNetPay() {
        assertEquals(12122.0, Attendance.expectedPay(emptyMap(), dec, breakup), 0.001)
    }

    @Test
    fun threeLopDaysAreSubtractedFromNetPay() {
        val records = mapOf(
            LocalDate.of(2026, 12, 3) to DayStatus.UNPAID_LEAVE,
            LocalDate.of(2026, 12, 4) to DayStatus.UNPAID_LEAVE,
            LocalDate.of(2026, 12, 5) to DayStatus.UNPAID_LEAVE
        )
        // Exact daily rate: (13000 / 31) x 3 = 1258.06 after rounding; 12122 - 1258.06
        assertEquals(10863.94, Attendance.expectedPay(records, dec, breakup), 0.001)
    }

    @Test
    fun noBreakupGivesZero() {
        val records = mapOf(LocalDate.of(2026, 12, 3) to DayStatus.UNPAID_LEAVE)
        assertEquals(0.0, Attendance.expectedPay(records, dec, Breakup()), 0.0)
    }
}
