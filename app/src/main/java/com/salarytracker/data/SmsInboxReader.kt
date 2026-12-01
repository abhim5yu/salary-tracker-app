package com.salarytracker.data

import android.content.Context
import android.provider.Telephony

/**
 * One-time scan of the existing SMS inbox (used right after permission is granted)
 * so the user doesn't have to wait for a brand-new salary SMS to see their history.
 */
object SmsInboxReader {

    fun scanInbox(context: Context, limit: Int = 200): List<SalaryEntry> {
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
                SalaryParser.parse(body, address, date)?.let { entry -> results.add(entry) }
            }
        }
        return results
    }
}
