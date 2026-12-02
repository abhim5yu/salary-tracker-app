package com.salarytracker.data

import android.content.Context
import android.provider.Telephony

/**
 * Scan of the existing SMS inbox (on app open/resume, when a sender is added, and from the
 * Scan SMS button) so the user doesn't have to wait for a brand-new salary SMS.
 */
object SmsInboxReader {

    fun scanInbox(
        context: Context,
        limit: Int = 200,
        senders: List<String> = emptyList(),
        knownSenders: List<String> = emptyList()
    ): List<SalaryEntry> {
        val results = mutableListOf<SalaryEntry>()
        val uri = Telephony.Sms.Inbox.CONTENT_URI
        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        val cursor = context.contentResolver.query(
            uri, projection, null, null, "${Telephony.Sms.DATE} DESC LIMIT $limit"
        )
        cursor?.use {
            val addressIdx = it.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyIdx = it.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIdx = it.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (it.moveToNext()) {
                val body = it.getString(bodyIdx) ?: continue
                val address = it.getString(addressIdx) ?: "Unknown"
                val date = it.getLong(dateIdx)
                SenderScanner.parse(body, address, date, senders, knownSenders)
                    ?.let { entry -> results.add(entry) }
            }
        }
        return results
    }
}
