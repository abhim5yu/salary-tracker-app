package com.salarytracker.data

import android.content.Context
import android.provider.Telephony

object SmsInboxReader {

    private val projection = arrayOf(
        Telephony.Sms.ADDRESS,
        Telephony.Sms.BODY,
        Telephony.Sms.DATE
    )

    private fun normalize(text: String): String =
        text.lowercase().replace(Regex("\\s+"), " ").trim()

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
     * Credit messages that mention [sender] (the name the user typed, matched case-insensitively
     * anywhere in the SMS body or SMS address). Newest first, duplicates (same UTR / same text)
     * collapsed. The user then taps an amount to import it.
     */
    fun scanForSender(
        context: Context,
        sender: String,
        scanLimit: Int = 3000,
        maxResults: Int = 200
    ): List<SalaryEntry> {
        val needle = normalize(sender)
        if (needle.isEmpty()) return emptyList()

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
                if (!normalize(body).contains(needle) && !normalize(address).contains(needle)) continue
                if (!SalaryParser.isCreditAlert(body)) continue
                val parsed = SalaryParser.parseManual(body, date)
                if (parsed is ParseResult.Found) {
                    results.add(parsed.entry.copy(sender = address))
                }
            }
        }
        return results.distinctBy { SalaryParser.dedupKey(it.rawMessage) }
    }
}
