package com.spendsense.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.spendsense.app.data.Expense
import com.spendsense.app.data.ExpenseRepository
import com.spendsense.app.data.ReceivedPayment
import com.spendsense.app.data.WalletProfile
import com.spendsense.app.data.buildBackupJson
import com.spendsense.app.data.parseBackupJson
import com.spendsense.app.notify.Alerts
import com.spendsense.app.util.millisToLocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ExpenseRepository(application)

    private val _expenses = MutableStateFlow(
        repository.loadExpenses().sortedByDescending { it.timestamp }
    )
    val expenses: StateFlow<List<Expense>> = _expenses.asStateFlow()

    private val _budget = MutableStateFlow(repository.loadBudget())
    val budget: StateFlow<Double> = _budget.asStateFlow()

    private val _wallet = MutableStateFlow(repository.loadWallet())
    val wallet: StateFlow<WalletProfile> = _wallet.asStateFlow()

    private val _received = MutableStateFlow(
        repository.loadReceived().sortedByDescending { it.timestamp }
    )
    val received: StateFlow<List<ReceivedPayment>> = _received.asStateFlow()

    init {
        // Add the monthly copies that are due for all repeating expenses.
        generateDueRecurring()
        runAlertChecks()
    }

    /** Adds a new expense, or replaces the existing one with the same id. */
    fun saveExpense(expense: Expense) {
        val clean = expense.copy(note = expense.note.trim())
        update { list ->
            if (list.any { it.id == clean.id }) {
                list.map { if (it.id == clean.id) clean else it }
            } else {
                list + clean
            }
        }
        if (clean.recurring) generateDueRecurring()
        runAlertChecks()
    }

    fun deleteExpense(id: String) {
        update { list -> list.filterNot { it.id == id } }
    }

    /** Puts back an expense removed by deleteExpense (used by Undo). */
    fun restoreExpense(expense: Expense) {
        update { list ->
            if (list.any { it.id == expense.id }) list else list + expense
        }
        runAlertChecks()
    }

    fun saveWallet(profile: WalletProfile) {
        val clean = profile.copy(
            holderName = profile.holderName.trim(),
            upiId = profile.upiId.trim(),
            bankName = profile.bankName.trim(),
            accountNumber = profile.accountNumber.trim(),
            ifsc = profile.ifsc.trim().uppercase()
        )
        _wallet.value = clean
        repository.saveWallet(clean)
    }

    /** Adds one payment received, newest first. */
    fun addReceived(payment: ReceivedPayment) {
        val next = (_received.value + payment).sortedByDescending { it.timestamp }
        _received.value = next
        repository.saveReceived(next)
    }

    fun deleteReceived(id: String) {
        val next = _received.value.filterNot { it.id == id }
        _received.value = next
        repository.saveReceived(next)
    }

    fun setBudget(amount: Double) {
        val safe = if (amount > 0.0) amount else 0.0
        _budget.value = safe
        repository.saveBudget(safe)
        runAlertChecks()
    }

    /** All expenses, the budget and repeating data as one backup file text. */
    fun backupJson(): String =
        buildBackupJson(_expenses.value, _budget.value, repository.loadRecurringDone())

    /**
     * Replaces all current data with the backup. Returns false when the text
     * is not a valid backup, and changes nothing in that case.
     */
    fun restoreBackup(json: String): Boolean {
        val data = parseBackupJson(json) ?: return false
        // Keep a copy of the current data on the phone before it is replaced.
        repository.saveRestoreSafetyCopy(backupJson())
        _expenses.value = data.expenses.sortedByDescending { it.timestamp }
        _budget.value = data.budget
        repository.saveExpenses(_expenses.value)
        repository.saveBudget(data.budget)
        repository.saveRecurringDone(data.recurringDone)
        generateDueRecurring()
        runAlertChecks()
        return true
    }

    /** True until the app asks the user once for permission to show notices. */
    fun shouldAskNotifications(): Boolean = !repository.notificationsAsked()

    fun markNotificationsAsked() {
        repository.setNotificationsAsked()
    }

    /**
     * For each repeating expense, adds one copy for every month after its month
     * up to the current month, but never twice for the same month.
     */
    private fun generateDueRecurring() {
        val currentMonth = YearMonth.from(LocalDate.now())
        val done = repository.loadRecurringDone().toMutableSet()
        val additions = mutableListOf<Expense>()
        val zone = ZoneId.systemDefault()

        _expenses.value.forEach { template ->
            if (!template.recurring || template.recurringParentId != null) return@forEach
            val sourceInstant = Instant.ofEpochMilli(template.timestamp).atZone(zone)
            val sourceDate = sourceInstant.toLocalDate()
            var month = YearMonth.from(sourceDate).plusMonths(1)
            while (!month.isAfter(currentMonth)) {
                val key = "${template.id}|$month"
                if (key !in done) {
                    val day = minOf(sourceDate.dayOfMonth, month.lengthOfMonth())
                    var timestamp = month.atDay(day)
                        .atTime(sourceInstant.toLocalTime())
                        .atZone(zone)
                        .toInstant()
                        .toEpochMilli()
                    val now = System.currentTimeMillis()
                    if (timestamp > now) timestamp = now
                    additions += template.copy(
                        id = UUID.randomUUID().toString(),
                        timestamp = timestamp,
                        recurring = false,
                        recurringParentId = template.id
                    )
                    done += key
                }
                month = month.plusMonths(1)
            }
        }

        if (additions.isNotEmpty()) {
            update { it + additions }
            repository.saveRecurringDone(done)
        }
    }

    private fun runAlertChecks() {
        val context = getApplication<Application>()
        val expenses = _expenses.value
        val budget = _budget.value
        Alerts.checkBudget(context, expenses, budget, repository)
        Alerts.checkMonthEnd(context, expenses, budget, repository)
    }

    private fun update(transform: (List<Expense>) -> List<Expense>) {
        val next = transform(_expenses.value).sortedByDescending { it.timestamp }
        _expenses.value = next
        repository.saveExpenses(next)
    }
}
