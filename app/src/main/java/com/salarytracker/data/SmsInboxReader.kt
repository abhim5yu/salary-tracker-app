package com.salarytracker.data

import android.content.Context
import android.provider.Telephony

/** Result of an inbox scan for the import screen. */
data class ScanReport(
    /** Credit messages that mention one of the sender names (newest first, duplicates collapsed). */
    val matches: List<SalaryEntry>,
    /** Other credit messages (any sender), newest first, so the user can still pick one by hand. */
    val otherCredits: List<SalaryEntry>,
    /** How many inbox messages were looked at (0 = the app sees an empty inbox). */
    val scanned: Int
)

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

    /**
     * Reads the newest [scanLimit] inbox messages and splits the credit alerts into those that mention
     * one of [senders] (matched case-insensitively in the SMS body or address) and all the others.
     * Throws if the inbox cannot be opened, so the UI can show the reason instead of "no messages".
     */
    fun scanReport(
        context: Context,
        senders: List<String>,
        scanLimit: Int = 3000,
        maxMatches: Int = 200,
        maxOthers: Int = 30
    ): ScanReport {
        val needles = senders.map { normalize(it) }.filter { it.isNotEmpty() }
        val matches = mutableListOf<SalaryEntry>()
        val others = mutableListOf<SalaryEntry>()

        val cursor = context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI, projection, null, null,
            Telephony.Sms.DATE + " DESC"
        ) ?: throw IllegalStateException("The SMS inbox could not be opened")
        var scanned = 0
        cursor.use {
            val addressIdx = it.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyIdx = it.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIdx = it.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (it.moveToNext() && scanned < scanLimit) {
                scanned++
                val body = it.getString(bodyIdx) ?: continue
                if (!SalaryParser.isCreditAlert(body)) continue
                val address = it.getString(addressIdx) ?: "Unknown"
                val date = it.getLong(dateIdx)
                val text = normalize(body)
                val from = normalize(address)
                val named = needles.any { n -> text.contains(n) || from.contains(n) }
                if (named && matches.size >= maxMatches) continue
                if (!named && others.size >= maxOthers) continue
                val parsed = SalaryParser.parseManual(body, date)
                if (parsed is ParseResult.Found) {
                    val entry = parsed.entry.copy(sender = address)
                    if (named) matches.add(entry) else others.add(entry)
                }
            }
        }
        return ScanReport(
            matches = matches.distinctBy { SalaryParser.dedupKey(it.rawMessage) },
            otherCredits = others.distinctBy { SalaryParser.dedupKey(it.rawMessage) },
            scanned = scanned
        )
    }
}
