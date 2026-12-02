package com.salarytracker.ui

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun formatRupees(amount: Double): String {
    val nf = NumberFormat.getNumberInstance(Locale("en", "IN"))
    nf.maximumFractionDigits = 2
    nf.minimumFractionDigits = 0
    return "\u20B9" + nf.format(amount)
}

/**
 * Date and time the salary was received. A timestamp at exactly 00:00:00.000 means only the date is
 * known (e.g. a pasted SMS that names a date but no time), so the time is left out.
 */
fun formatDate(timestamp: Long): String {
    val cal = Calendar.getInstance()
    cal.timeInMillis = timestamp
    val dateOnly = cal.get(Calendar.HOUR_OF_DAY) == 0 && cal.get(Calendar.MINUTE) == 0 &&
        cal.get(Calendar.SECOND) == 0 && cal.get(Calendar.MILLISECOND) == 0
    val pattern = if (dateOnly) "dd MMM yyyy" else "dd MMM yyyy, hh:mm a"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestamp))
}
