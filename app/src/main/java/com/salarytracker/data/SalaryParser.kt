package com.salarytracker.data

import java.util.regex.Pattern

sealed class ParseResult {
    data class Found(val entry: SalaryEntry) : ParseResult()
    object NoAmount : ParseResult()
    object LooksLikeDebit : ParseResult()
}

/**
 * Rule-based (regex + keyword) parser. It does not "know" any bank's SMS format;
 * it just looks for a currency marker (Rs / INR / ₹) followed by a number, skips
 * amounts that sit right after balance words, and checks credit/debit keywords.
 */
object SalaryParser {

    private val creditKeywords = listOf("credited", "credit", "deposited", "received")
    private val salaryKeywords = listOf("salary", "sal ", "sal.", "sal-", "wages", "payroll")
    private val debitKeywords = listOf("debited", "debit", "withdrawn", "spent", "purchase")
    private val balanceWords = listOf("bal", "avl", "avail", "limit")

    private val amountPattern = Pattern.compile(
        "(?:rs\\.?|inr|₹)\\s?([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
        Pattern.CASE_INSENSITIVE
    )

    /** First currency amount that is not a balance/limit figure. Handles 1,23,456.00 style grouping. */
    fun extractAmount(message: String): Double? {
        val matcher = amountPattern.matcher(message)
        val lower = message.lowercase()
        while (matcher.find()) {
            val before = lower.substring(maxOf(0, matcher.start() - 20), matcher.start())
            if (balanceWords.any { before.contains(it) }) continue
            val value = matcher.group(1)?.replace(",", "")?.toDoubleOrNull() ?: continue
            if (value > 0) return value
        }
        return null
    }

    /** True for messages that look like money coming IN (used by import-by-sender). */
    fun isCreditAlert(text: String): Boolean {
        val lower = text.lowercase()
        val hasSalaryWord = salaryKeywords.any { lower.contains(it) }
        val credited = lower.contains("credited") || lower.contains("deposited") ||
            lower.contains("received") || hasSalaryWord
        val debited = debitKeywords.any { lower.contains(it) }
        return credited && (!debited || hasSalaryWord)
    }

    /** Strict: used for auto-scanned SMS (needs salary + credit keywords, no debit words). */
    fun parse(message: String, sender: String, timestamp: Long): SalaryEntry? {
        val lower = message.lowercase()
        val looksLikeSalary = salaryKeywords.any { lower.contains(it) }
        val looksLikeCredit = creditKeywords.any { lower.contains(it) }
        val looksLikeDebit = debitKeywords.any { lower.contains(it) }
        if (!looksLikeSalary || !looksLikeCredit || looksLikeDebit) return null

        val amount = extractAmount(message) ?: return null
        return SalaryEntry(amount, timestamp, sender, message)
    }

    /** Lenient: used for text the user pastes on purpose. Only rejects debit-only messages. */
    fun parseManual(text: String, timestamp: Long): ParseResult {
        val lower = text.lowercase()
        val isCredit = creditKeywords.any { lower.contains(it) } || salaryKeywords.any { lower.contains(it) }
        val isDebit = debitKeywords.any { lower.contains(it) }
        if (isDebit && !isCredit) return ParseResult.LooksLikeDebit

        val amount = extractAmount(text) ?: return ParseResult.NoAmount
        return ParseResult.Found(SalaryEntry(amount, timestamp, "Pasted", text.trim()))
    }
}
