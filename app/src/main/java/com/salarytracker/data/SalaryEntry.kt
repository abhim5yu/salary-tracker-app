package com.salarytracker.data

data class SalaryEntry(
    val amount: Double,
    val timestamp: Long,
    val sender: String,
    val rawMessage: String
)
