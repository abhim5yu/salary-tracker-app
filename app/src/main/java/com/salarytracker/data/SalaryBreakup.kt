package com.salarytracker.data

data class BreakupItem(val name: String, val monthly: Double)

/**
 * Company salary breakup, imported from the employer's "Salary Breakup" and "My Pay" screens.
 * Static defaults - edit the numbers here if the salary is revised.
 */
object SalaryBreakup {
    val earnings = listOf(
        BreakupItem("Basic", 6500.0),
        BreakupItem("HRA", 2600.0),
        BreakupItem("Conveyance Allowance", 1300.0),
        BreakupItem("Special Allowance", 600.0),
        BreakupItem("City Compensatory Allowance", 2000.0)
    )

    val deductions = listOf(
        BreakupItem("PF Employee", 780.0),
        BreakupItem("ESI Employee", 98.0)
    )

    val monthlyGross: Double = earnings.sumOf { it.monthly }
    val totalDeductions: Double = deductions.sumOf { it.monthly }
    val netPay: Double = monthlyGross - totalDeductions

    /** Annual "Others" shown on the My Pay screen (outside the regular breakup). */
    const val ANNUAL_OTHERS: Double = 14436.0
    val annualRegular: Double = monthlyGross * 12
    val annualTotal: Double = annualRegular + ANNUAL_OTHERS
}
