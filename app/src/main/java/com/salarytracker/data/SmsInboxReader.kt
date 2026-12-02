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

    /**
     * One-time strict scan (salary keyword required) used silently at app start.
     * Note: no "LIMIT" in the sort order (Android 11+ rejects it for apps); we stop reading ourselves.
     */
    fun scanInbox(context: Context, limit: Int = 200): List<SalaryEntry> {
        val results = mutableListOf<SalaryEntry>()
        val cursor = context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI, projection, null, null,
            Telephony.Sms.DATE + " DESC"
        ) ?: return results
        cursor.use {
            val addressIdx = it.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyIdx = it.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIdx = it.getColumnIndexOrThrow(Telephony.Sms.DATE)
            var scanned = 0
            while (it.moveToNext() && scanned < limit) {
                scanned++
                val body = it.getString(bodyIdx) ?: continue
                val address = it.getString(addressIdx) ?: "Unknown"
                val date = it.getLong(dateIdx)
                SalaryParser.parse(body, address, date)?.let { entry -> results.add(entry) }
            }
        }
        return results
    }

    /** Same as [scanForSenders] for a single name. */
    fun scanForSender(
        context: Context,
        sender: String,
        scanLimit: Int = 3000,
        maxResults: Int = 200
    ): List<SalaryEntry> = scanForSenders(context, listOf(sender), scanLimit, maxResults)

    /**
     * Credit messages that mention any of [senders] (matched case-insensitively anywhere in the SMS
     * body or SMS address). Newest first, duplicates (same UTR / same text) collapsed. The user then
     * taps an amount to import it. Throws if the inbox cannot be read, so the UI can show the reason
     * instead of pretending there are no messages.
     */
    fun scanForSenders(
        context: Context,
        senders: List<String>,
        scanLimit: Int = 3000,
        maxResults: Int = 200
    ): List<SalaryEntry> {
        val needles = senders.map { normalize(it) }.filter { it.isNotEmpty() }
        if (needles.isEmpty()) return emptyList()

        val results = mutableListOf<SalaryEntry>()
        val cursor = context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI, projection, null, null,
            Telephony.Sms.DATE + " DESC"
        ) ?: throw IllegalStateException("The SMS inbox could not be opened")
        cursor.use {
            val addressIdx = it.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyIdx = it.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIdx = it.getColumnIndexOrThrow(Telephony.Sms.DATE)
            var scanned = 0
            while (it.moveToNext() && scanned < scanLimit && results.size < maxResults) {
                scanned++
                val body = it.getString(bodyIdx) ?: continue
                val address = it.getString(addressIdx) ?: "Unknown"
                val date = it.getLong(dateIdx)
                val text = normalize(body)
                val from = normalize(address)
                if (needles.none { n -> text.contains(n) || from.contains(n) }) continue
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
