package com.spendsense.app.util

import com.spendsense.app.data.Expense
import java.util.Locale

/**
 * Builds a CSV file of all expenses, newest first.
 * Columns: Date, Time, Amount (INR), Category, Note, Paid with, Repeat monthly.
 * Each row ends with CRLF so Excel and Google Sheets open it cleanly.
 */
fun expensesToCsv(expenses: List<Expense>): String {
    val header = listOf("Date", "Time", "Amount (INR)", "Category", "Note", "Paid with", "Repeat monthly")
    val lines = ArrayList<String>(expenses.size + 1)
    lines += header.joinToString(",")
    expenses.sortedByDescending { it.timestamp }.forEach { e ->
        val row = listOf(
            millisToLocalDate(e.timestamp).toString(),
            formatTime(e.timestamp),
            String.format(Locale.US, "%.2f", e.amount),
            e.category.label,
            e.note,
            e.method.label,
            if (e.recurring) "Yes" else "No"
        )
        lines += row.joinToString(",") { csvField(it) }
    }
    return lines.joinToString("\r\n") + "\r\n"
}

private fun csvField(value: String): String {
    // Stop spreadsheet apps from treating text as a formula.
    val firstReal = value.trimStart().firstOrNull()
    val safe = if (firstReal != null && firstReal in "=+-@\t\r") "'$value" else value
    val needsQuotes = safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
    return if (needsQuotes) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
}
