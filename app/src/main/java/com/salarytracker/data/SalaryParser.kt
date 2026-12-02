package com.salarytracker.data

import java.util.Calendar
import java.util.regex.Pattern

sealed class ParseResult {
    data class Found(val entry: SalaryEntry) : ParseResult()
    object NoAmount : ParseResult()
    object LooksLikeDebit : ParseResult()
}

/** Extra facts read from a credit SMS body: who paid, which bank sent the SMS, which account got it. */
data class SmsDetails(val payer: String?, val bank: String?, val account: String?)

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

    // "... towards NEFT by Sender DKH MOTORS LLP, IFSC FDRL0009001, Sender A/c XXXX7587 ..."
    private val payerPattern = Pattern.compile(
        "by\\s+sender\\s+(.+?)\\s*,\\s*(?:IFSC|Sender\\s*A/c)",
        Pattern.CASE_INSENSITIVE or Pattern.DOTALL
    )

    // "... Total Avail. Bal INR 13669.18- Canara Bank"  (bank name at the very end)
    private val bankPattern = Pattern.compile(
        "[-\u2013]\\s*([A-Za-z][A-Za-z &]*?bank)\\s*$",
        Pattern.CASE_INSENSITIVE or Pattern.DOTALL
    )

    // "... has been credited to XXXXX12054 on ..."
    private val accountPattern = Pattern.compile(
        "credited\\s+to\\s+(?:a/c\\s*)?([X*]*[0-9]{3,})",
        Pattern.CASE_INSENSITIVE or Pattern.DOTALL
    )

    // Transaction reference: "UTR FBPT263351790804", "RRN: 123456789012", "Ref No 4123456789012"
    private val referencePattern = Pattern.compile(
        "\\b(?:utr|rrn|ref\\.?\\s*no\\.?)[^A-Za-z0-9]{0,3}([A-Za-z0-9]{8,})",
        Pattern.CASE_INSENSITIVE
    )

    // Date written inside an SMS: "01/12/2026", "01-12-26", "01-Dec-2026", "1 Dec 2026"
    private val monthNames = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val numericDatePattern = Pattern.compile("\\b(\\d{1,2})[/-](\\d{1,2})[/-](\\d{4}|\\d{2})\\b")
    private val namedDatePattern = Pattern.compile("\\b(\\d{1,2})[-\\s]([A-Za-z]{3})[A-Za-z]*[-\\s,]*(\\d{4}|\\d{2})\\b")
    private val timePattern = Pattern.compile("\\b(\\d{1,2}):(\\d{2})(?::(\\d{2}))?\\s*(am|pm)?\\b", Pattern.CASE_INSENSITIVE)

    /**
     * Date (and time, if the text has one) written inside the message, as epoch millis; null if none.
     * Without a time in the text the result is local midnight, which the UI shows as date only.
     */
    fun messageTime(text: String): Long? {
        val day: Int
        val month: Int
        var year: Int
        val numeric = numericDatePattern.matcher(text)
        val named = namedDatePattern.matcher(text)
        if (numeric.find()) {
            day = numeric.group(1).toInt()
            month = numeric.group(2).toInt()
            year = numeric.group(3).toInt()
        } else if (named.find()) {
            val idx = monthNames.indexOf(named.group(2).lowercase())
            if (idx < 0) return null
            day = named.group(1).toInt()
            month = idx + 1
            year = named.group(3).toInt()
        } else {
            return null
        }
        if (year < 100) year += 2000
        if (year < 2000 || year > 2100) return null

        var hour = 0
        var minute = 0
        var second = 0
        val t = timePattern.matcher(text)
        if (t.find()) {
            hour = t.group(1).toInt()
            minute = t.group(2).toInt()
            second = t.group(3)?.toIntOrNull() ?: 0
            val ampm = t.group(4)?.lowercase()
            if (ampm == "pm" && hour < 12) hour += 12
            if (ampm == "am" && hour == 12) hour = 0
        }
        return try {
            val cal = Calendar.getInstance()
            cal.isLenient = false
            cal.clear()
            cal.set(year, month - 1, day, hour, minute, second)
            cal.timeInMillis
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Identity of a transaction, used to avoid duplicates: the UTR/RRN/Ref number when the SMS has one
     * (so the same transfer reported by two different messages counts once), otherwise the normalized text.
     */
    fun dedupKey(text: String): String {
        val matcher = referencePattern.matcher(text)
        if (matcher.find()) {
            return "ref:" + (matcher.group(1) ?: "").uppercase()
        }
        return "raw:" + text.lowercase().replace(Regex("\\s+"), " ").trim()
    }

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

    /** Payer ("Sender ..."), bank (trailing "- Canara Bank") and credited account, when present. */
    fun details(text: String): SmsDetails {
        val flat = text.trim()
        val whitespace = Regex("\\s+")

        val payerMatcher = payerPattern.matcher(flat)
        val payer = if (payerMatcher.find()) {
            payerMatcher.group(1)?.replace(whitespace, " ")?.trim()
        } else null

        val bankMatcher = bankPattern.matcher(flat)
        val bank = if (bankMatcher.find()) {
            bankMatcher.group(1)?.replace(whitespace, " ")?.trim()
        } else null

        val accountMatcher = accountPattern.matcher(flat)
        val account = if (accountMatcher.find()) accountMatcher.group(1) else null

        return SmsDetails(
            payer = payer?.takeIf { it.isNotEmpty() },
            bank = bank?.takeIf { it.isNotEmpty() },
            account = account?.takeIf { it.isNotEmpty() }
        )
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
