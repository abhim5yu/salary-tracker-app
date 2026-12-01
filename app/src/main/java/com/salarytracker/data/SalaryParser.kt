package com.salarytracker.data

import java.util.regex.Pattern

/**
 * Detects salary-credit SMS messages and extracts the amount.
 * Pure heuristic regex parser - no network/AI calls needed.
 */
object SalaryParser {

    private val creditKeywords = listOf("credited", "credit", "deposited", "has been credited")
    private val salaryKeywords = listOf("salary", "sal ", "sal.", "sal-", "wages", "payroll")
    private val debitKeywords = listOf("debited", "debit", "withdrawn", "spent", "purchase")

    private val amountPattern = Pattern.compile(
        "(?:rs\\.?|inr|₹)\\s?([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
        Pattern.CASE_INSENSITIVE
    )

    fun parse(message: String, sender: String, timestamp: Long): SalaryEntry? {
        val lower = message.lowercase()

        val looksLikeSalary = salaryKeywords.any { lower.contains(it) }
        val looksLikeCredit = creditKeywords.any { lower.contains(it) }
        val looksLikeDebit = debitKeywords.any { lower.contains(it) }

        if (!looksLikeSalary || !looksLikeCredit || looksLikeDebit) return null

        val matcher = amountPattern.matcher(message)
        if (!matcher.find()) return null

        val rawAmount = matcher.group(1)?.replace(",", "") ?: return null
        val amount = rawAmount.toDoubleOrNull() ?: return null

        return SalaryEntry(
            amount = amount,
            timestamp = timestamp,
            sender = sender,
            rawMessage = message
        )
    }
}
