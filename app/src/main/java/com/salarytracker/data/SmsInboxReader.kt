package com.salarytracker.data

import android.content.Context
import android.provider.Telephony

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
     * Every credit alert in the newest [scanLimit] inbox messages (newest first), parsed leniently.
     * The UI groups them by payer (the "Sender ..." name inside the SMS, e.g. the employer) and the
     * user confirms which ones are salary, because banks also send refunds, UPI credits, etc.
     */
    fun scanCredits(
        context: Context,
        scanLimit: Int = 1500,
        maxResults: Int = 300
    ): List<SalaryEntry> {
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
