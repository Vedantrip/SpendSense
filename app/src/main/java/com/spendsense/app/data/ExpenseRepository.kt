package com.spendsense.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Stores all expenses in a small JSON file inside the app's private storage.
 * Nothing leaves the phone.
 */
class ExpenseRepository(context: Context) {

    private val file = File(context.filesDir, "expenses.json")
    private val backupFile = File(context.filesDir, "expenses.json.bak")
    private val prefs = context.getSharedPreferences("spendsense_prefs", Context.MODE_PRIVATE)

    /**
     * Reads all expenses. When the main file is damaged, its text is kept in a
     * separate file and the last good copy is used, so data is never lost silently.
     */
    fun loadExpenses(): List<Expense> {
        if (!file.exists()) {
            val backup = readExpenses(backupFile) ?: return emptyList()
            // Put the good copy back as the main file.
            runCatching { backupFile.copyTo(file, overwrite = true) }
            return backup
        }
        val main = readExpenses(file)
        if (main != null) return main
        // The main file is damaged. Keep it for the user, then try the last good copy.
        preserveDamaged(file)
        val backup = readExpenses(backupFile)
        if (backup != null) {
            runCatching { backupFile.copyTo(file, overwrite = true) }
            return backup
        }
        return emptyList()
    }

    private fun readExpenses(source: File): List<Expense>? {
        if (!source.exists()) return null
        return runCatching {
            val array = JSONArray(source.readText())
            buildList {
                for (i in 0 until array.length()) {
                    add(Expense.fromJson(array.getJSONObject(i)))
                }
            }
        }.getOrNull()
    }

    /** Keeps a damaged file under a new name so it can still be read by hand. */
    private fun preserveDamaged(source: File) {
        runCatching {
            val copy = File(source.parentFile, "${source.name}.damaged-${System.currentTimeMillis()}")
            source.copyTo(copy, overwrite = true)
            source.delete()
        }
    }

    fun saveExpenses(expenses: List<Expense>) {
        val array = JSONArray()
        expenses.forEach { array.put(it.toJson()) }
        val text = array.toString()
        // Keep the last good file as a safety copy before it is replaced.
        if (file.exists() && file.length() > 0L && readExpenses(file) != null) {
            runCatching { file.copyTo(backupFile, overwrite = true) }
        }
        val temp = File(file.parentFile, "expenses.json.tmp")
        temp.writeText(text)
        if (!temp.renameTo(file)) {
            file.writeText(text)
            temp.delete()
        }
    }

    /** Saves a full backup text on the phone before a restore replaces current data. */
    fun saveRestoreSafetyCopy(json: String) {
        runCatching { File(file.parentFile, SAFETY_COPY_NAME).writeText(json) }
    }

    fun loadBudget(): Double {
        val stored = prefs.getString(KEY_BUDGET, null)
        if (stored != null) return stored.toDoubleOrNull() ?: 0.0
        // Old versions saved the budget as a Float. Move it once to the new key.
        val old = prefs.getFloat(KEY_BUDGET_OLD, 0f).toDouble()
        if (old > 0.0) saveBudget(old)
        return old
    }

    fun saveBudget(amount: Double) {
        prefs.edit().putString(KEY_BUDGET, amount.toString()).apply()
    }

    /** Name, UPI ID and bank details for the Wallet tab. */
    fun loadWallet(): WalletProfile {
        val text = prefs.getString(KEY_WALLET, null) ?: return WalletProfile()
        return runCatching { WalletProfile.fromJson(JSONObject(text)) }.getOrDefault(WalletProfile())
    }

    fun saveWallet(profile: WalletProfile) {
        prefs.edit().putString(KEY_WALLET, profile.toJson().toString()).apply()
    }

    /** Payments that other people sent to the user. */
    fun loadReceived(): List<ReceivedPayment> {
        val text = prefs.getString(KEY_RECEIVED, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(text)
            buildList {
                for (i in 0 until array.length()) add(ReceivedPayment.fromJson(array.getJSONObject(i)))
            }
        }.getOrDefault(emptyList())
    }

    fun saveReceived(payments: List<ReceivedPayment>) {
        val array = JSONArray()
        payments.forEach { array.put(it.toJson()) }
        prefs.edit().putString(KEY_RECEIVED, array.toString()).apply()
    }

    /** Keys like "templateId|2026-12" for months that already got a monthly copy. */
    fun loadRecurringDone(): Set<String> =
        prefs.getStringSet(KEY_RECURRING_DONE, emptySet())?.toSet() ?: emptySet()

    fun saveRecurringDone(keys: Set<String>) {
        prefs.edit().putStringSet(KEY_RECURRING_DONE, keys).apply()
    }

    /**
     * Budget alert state for the month, for example "2026-12|warning" or
     * "2026-12|exceeded". Old versions stored only the month, which counts as a warning.
     */
    fun budgetAlertState(): String? =
        prefs.getString(KEY_BUDGET_ALERT_STATE, null)
            ?: prefs.getString(KEY_BUDGET_ALERT_MONTH, null)?.let { "$it|$STAGE_WARNING" }

    fun setBudgetAlertState(state: String) {
        prefs.edit()
            .putString(KEY_BUDGET_ALERT_STATE, state)
            .remove(KEY_BUDGET_ALERT_MONTH)
            .apply()
    }

    /** Month that already got the month-end summary. */
    fun monthEndNotifiedMonth(): String? = prefs.getString(KEY_MONTH_END_MONTH, null)

    fun setMonthEndNotifiedMonth(month: String) {
        prefs.edit().putString(KEY_MONTH_END_MONTH, month).apply()
    }

    /** True after the app asked once for permission to show notices. */
    fun notificationsAsked(): Boolean = prefs.getBoolean(KEY_NOTIFICATIONS_ASKED, false)

    fun setNotificationsAsked() {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS_ASKED, true).apply()
    }

    private companion object {
        const val KEY_BUDGET = "monthly_budget_v2"
        const val KEY_BUDGET_OLD = "monthly_budget"
        const val KEY_RECURRING_DONE = "recurring_done"
        const val KEY_BUDGET_ALERT_STATE = "budget_alert_state"
        const val KEY_BUDGET_ALERT_MONTH = "budget_alert_month"
        const val KEY_MONTH_END_MONTH = "month_end_notified_month"
        const val KEY_NOTIFICATIONS_ASKED = "notifications_asked"
        const val KEY_WALLET = "wallet_profile"
        const val KEY_RECEIVED = "received_payments"
        const val SAFETY_COPY_NAME = "before_restore_backup.json"
        const val STAGE_WARNING = "warning"
    }
}
