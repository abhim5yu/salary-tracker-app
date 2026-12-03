package com.salarytracker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Pins the existing SMS parsing behaviour (reference SMS supplied by the owner). */
class SalaryParserTest {

    private val reference =
        "An amount of INR 11,314.00 has been credited to XXXXX12054 on 01/12/2026 towards NEFT by Sender " +
            "DKH MOTORS LLP, IFSC FDRL0009001, Sender A/c XXXX7587, FEDERAL BANK, INFORMATION TECH, " +
            "UTR FBPT263351790804, Total Avail. Bal INR 13669.18- Canara Bank"

    @Test
    fun amountIgnoresTheBalance() {
        assertEquals(11314.0, SalaryParser.extractAmount(reference)!!, 0.001)
    }

    @Test
    fun payerIsReadFromTheMessage() {
        assertEquals("DKH MOTORS LLP", SalaryParser.details(reference).payer)
    }

    @Test
    fun duplicateKeyIsTheUtr() {
        assertEquals("ref:FBPT263351790804", SalaryParser.dedupKey(reference))
        assertEquals(SalaryParser.dedupKey(reference), SalaryParser.dedupKey("  " + reference + "  extra words"))
    }

    @Test
    fun creditIsAcceptedAndDebitIsRejected() {
        assertTrue(SalaryParser.isCreditAlert(reference))
        assertFalse(SalaryParser.isCreditAlert("Rs 500 debited from a/c XX1234"))
        assertTrue(SalaryParser.parseManual("Rs 500 debited from a/c XX1234", 0L) is ParseResult.LooksLikeDebit)
        assertTrue(SalaryParser.parseManual(reference, 0L) is ParseResult.Found)
    }

    @Test
    fun dateWrittenInTheMessageIsUsedAsDateOnly() {
        val t = SalaryParser.messageTime(reference)
        assertNotNull(t)
        val cal = Calendar.getInstance()
        cal.timeInMillis = t!!
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(1, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, cal.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun timeWrittenInTheMessageIsKept() {
        val t = SalaryParser.messageTime("Rs 500 credited on 02-12-2026 at 11:53 am")
        assertNotNull(t)
        val cal = Calendar.getInstance()
        cal.timeInMillis = t!!
        assertEquals(2, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(11, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(53, cal.get(Calendar.MINUTE))
    }

    @Test
    fun messageWithoutDateGivesNull() {
        assertNull(SalaryParser.messageTime("Rs 500 credited to your account"))
    }
}
