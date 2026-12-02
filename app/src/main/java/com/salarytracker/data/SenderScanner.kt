package com.salarytracker.data

/**
 * Decides how an SMS is read:
 * - Sender is trusted when it matches a name typed in Settings (contains, case-insensitive,
 *   so "HDFC" matches "VM-HDFCBK") OR it is the sender of an SMS already saved in the app
 *   (compared without the "VM-" prefix and "-S" suffix, so VM-HDFCBK = AX-HDFCBK).
 * - Trusted sender -> any credit message with a currency amount is saved (no "salary" word
 *   needed). Debit words are still rejected.
 * - Not trusted: if senders are typed in Settings the message is ignored (sender-only mode);
 *   if none are typed the old strict keyword scan (SalaryParser.parse) is used.
 */
object SenderScanner {

    private val creditWords = listOf(
        "credited", "credit", "deposited", "received",
        "salary", "sal ", "sal.", "sal-", "wages", "payroll"
    )
    private val debitWords = listOf("debited", "debit", "withdrawn", "spent", "purchase")

    private val prefixRegex = Regex("^[A-Za-z]{2}-")
    private val suffixRegex = Regex("-[A-Za-z]$")

    private fun core(sender: String): String =
        sender.trim().replace(prefixRegex, "").replace(suffixRegex, "")

    /** Senders of already-saved SMS entries (pasted/unknown ones are skipped). */
    fun knownSenders(entries: List<SalaryEntry>): List<String> =
        entries.map { it.sender.trim() }
            .filter { it.isNotEmpty() && it != "Pasted" && it != "Unknown" }
            .map { core(it) }
            .distinct()

    fun parse(
        message: String,
        sender: String,
        timestamp: Long,
        senders: List<String>,
        knownSenders: List<String> = emptyList()
    ): SalaryEntry? {
        val senderCore = core(sender)
        val matchesTyped = senders.any { sender.contains(it, ignoreCase = true) }
        val matchesKnown = knownSenders.any { it.equals(senderCore, ignoreCase = true) }

        if (!matchesTyped && !matchesKnown) {
            return if (senders.isEmpty()) SalaryParser.parse(message, sender, timestamp) else null
        }

        val lower = message.lowercase()
        val looksLikeCredit = creditWords.any { lower.contains(it) }
        val looksLikeDebit = debitWords.any { lower.contains(it) }
        if (!looksLikeCredit || looksLikeDebit) return null

        val amount = SalaryParser.extractAmount(message) ?: return null
        return SalaryEntry(amount, timestamp, sender, message)
    }
}
