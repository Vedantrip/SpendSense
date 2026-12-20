package com.spendsense.app.data

import org.json.JSONArray
import org.json.JSONObject

/** Everything a backup file holds. */
data class BackupData(
    val expenses: List<Expense>,
    val budget: Double,
    val recurringDone: Set<String>
)

/**
 * Builds a backup file with all expenses, the budget and the data for
 * repeating expenses. The file is plain JSON, so the user can keep it anywhere.
 */
fun buildBackupJson(expenses: List<Expense>, budget: Double, recurringDone: Set<String>): String {
    val array = JSONArray()
    expenses.forEach { array.put(it.toJson()) }
    val done = JSONArray()
    recurringDone.forEach { done.put(it) }
    return JSONObject()
        .put("app", "SpendSense")
        .put("version", 1)
        .put("budget", budget)
        .put("recurringDone", done)
        .put("expenses", array)
        .toString(2)
}

/**
 * Reads a backup file. Also accepts an old `expenses.json` file (a plain list).
 * Returns null when the text is not a SpendSense backup.
 */
fun parseBackupJson(text: String): BackupData? = runCatching {
    val trimmed = text.trim()
    if (trimmed.startsWith("[")) {
        val array = JSONArray(trimmed)
        val list = buildList {
            for (i in 0 until array.length()) add(Expense.fromJson(array.getJSONObject(i)))
        }
        BackupData(expenses = list, budget = 0.0, recurringDone = emptySet())
    } else {
        val obj = JSONObject(trimmed)
        if (!obj.has("expenses")) return null
        val array = obj.getJSONArray("expenses")
        val list = buildList {
            for (i in 0 until array.length()) add(Expense.fromJson(array.getJSONObject(i)))
        }
        val doneArray = obj.optJSONArray("recurringDone")
        val done = buildSet {
            if (doneArray != null) {
                for (i in 0 until doneArray.length()) add(doneArray.getString(i))
            }
        }
        val budget = obj.optDouble("budget", 0.0).takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        BackupData(expenses = list, budget = budget, recurringDone = done)
    }
}.getOrNull()
