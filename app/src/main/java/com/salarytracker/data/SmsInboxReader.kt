package com.salarytracker.data

import android.content.Context
import android.provider.Telephony

/** Banks/senders offered in the "Import messages by sender" card. */
enum class Sender(val label: String, val keys: List<String>) {
    HDFC("HDFC Bank", listOf("HDFC")),
    SBI("SBI", listOf("SBI")),
    ICICI("ICICI Bank", listOf("ICICI")),
    OTHERS("Others", emptyList())
}

object SmsInboxReader {

    private val projection = arrayOf(
        Telephony.Sms.ADDRESS,
        Telephony.Sms.BODY,
        Telephony.Sms.DATE
    )

    /** One-time strict scan (salary keyword required) used silently at app start. */
    fun scanInbox(context: Context, limit: Int = 200): List<SalaryEntry> {
        val results = mutableListOf<SalaryEntry>()
        val cursor = context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI, projection, null, null,
            "${Telephony.Sms.DATE} DESC LIMIT $limit"
        )
        cursor?.use {
            val addressIdx = it.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyIdx = it.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIdx = it.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (it.moveToNext()) {
                val body = it.getString(bodyIdx) ?: continue
                val address = it.getString(addressIdx) ?: "Unknown"
                val date = it.getLong(dateIdx)
                SalaryParser.parse(body, address, date)?.let { entry -> results.add(entry) }
            }
        }
        return results
    }

    /**
     * Candidate credit messages from one sender (newest first). The user picks which ones
     * are really salary, so this is deliberately lenient. Sender IDs look like "VM-HDFCBK",
     * so matching is a case-insensitive "contains". OTHERS = every sender not in the 3 banks.
     */
    fun scanBySender(
        context: Context,
        sender: Sender,
        scanLimit: Int = 1000,
        maxResults: Int = 60
    ): List<SalaryEntry> {
        val knownKeys = Sender.values().flatMap { it.keys }
        val results = mutableListOf<SalaryEntry>()
        val cursor = context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI, projection, null, null,
            "${Telephony.Sms.DATE} DESC LIMIT $scanLimit"
        )
        cursor?.use {
            val addressIdx = it.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyIdx = it.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIdx = it.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (it.moveToNext() && results.size < maxResults) {
                val body = it.getString(bodyIdx) ?: continue
                val address = it.getString(addressIdx) ?: "Unknown"
                val date = it.getLong(dateIdx)
                val upper = address.uppercase()
                val matches = if (sender == Sender.OTHERS) {
                    knownKeys.none { key -> upper.contains(key) }
                } else {
                    sender.keys.any { key -> upper.contains(key) }
                }
                if (!matches) continue
                if (!SalaryParser.isCreditAlert(body)) continue
                val parsed = SalaryParser.parseManual(body, date)
                if (parsed is ParseResult.Found) {
                    results.add(parsed.entry.copy(sender = address))
                }
            }
        }
        return results
    }
}
