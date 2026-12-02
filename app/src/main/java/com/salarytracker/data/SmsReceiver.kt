package com.salarytracker.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        val repository = SalaryRepository.getInstance(context)
        val senders = SettingsRepository.getInstance(context).senders.value
        val known = SenderScanner.knownSenders(repository.entries.value)

        val parsed = messages.mapNotNull { sms ->
            SenderScanner.parse(
                message = sms.messageBody ?: return@mapNotNull null,
                sender = sms.originatingAddress ?: "Unknown",
                timestamp = sms.timestampMillis,
                senders = senders,
                knownSenders = known
            )
        }

        if (parsed.isNotEmpty()) {
            repository.addEntries(parsed)
        }
    }
}
