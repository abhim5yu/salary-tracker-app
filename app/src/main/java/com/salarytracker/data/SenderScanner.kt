package com.salarytracker.data

/**
 * Decides how an SMS is read:
 * - No senders saved in Settings -> old strict rules (SalaryParser.parse).
 * - Senders saved -> ONLY messages whose sender contains one of the saved names are read
 *   (case-insensitive, so "HDFC" matches "VM-HDFCBK"). For those, any credit message with a
 *   currency amount is saved (no "salary" word needed). Debit messages are still ignored.
 */
object SenderScanner {

    private val creditWords = listOf(
        "credited", "credit", "deposited", "received",
        "salary", "sal ", "sal.", "sal-", "wages", "payroll"
    )
    private val debitWords = listOf("debited", "debit", "withdrawn", "spent", "purchase")

    fun parse(message: String, sender: String, timestamp: Long, senders: List<String>): SalaryEntry? {
        if (senders.isEmpty()) return SalaryParser.parse(message, sender, timestamp)
        if (senders.none { sender.contains(it, ignoreCase = true) }) return null

        val lower = message.lowercase()
        val looksLikeCredit = creditWords.any { lower.contains(it) }
        val looksLikeDebit = debitWords.any { lower.contains(it) }
        if (!looksLikeCredit || looksLikeDebit) return null

        val amount = SalaryParser.extractAmount(message) ?: return null
        return SalaryEntry(amount, timestamp, sender, message)
    }
}
