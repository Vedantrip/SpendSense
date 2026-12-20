package com.spendsense.app.notify

import android.content.Context
import com.spendsense.app.data.Expense
import com.spendsense.app.data.ExpenseRepository
import com.spendsense.app.forecast.ForecastEngine
import com.spendsense.app.util.millisToLocalDate
import java.time.LocalDate
import java.time.YearMonth

/**
 * Decides when to show a budget warning and the month-end summary.
 * Each notice is shown only once per month, so it never repeats.
 */
object Alerts {

    private const val STAGE_WARNING = "warning"
    private const val STAGE_EXCEEDED = "exceeded"
    private const val MONTH_END_CATCH_UP_DAYS = 7L

    /**
     * Shows a notice when spending reaches 80% of the budget, and a second
     * notice when spending goes over the budget.
     */
    fun checkBudget(
        context: Context,
        expenses: List<Expense>,
        budget: Double,
        repository: ExpenseRepository,
        today: LocalDate = LocalDate.now()
    ) {
        if (budget <= 0.0) return
        val month = YearMonth.from(today)
        val monthKey = month.toString()
        val state = repository.budgetAlertState()
        val stage = if (state != null && state.startsWith("$monthKey|")) {
            state.substringAfter("|")
        } else {
            null
        }
        if (stage == STAGE_EXCEEDED) return
        val spent = spentInMonth(expenses, month)
        if (spent >= budget) {
            // Send this even after the 80% warning, so the user knows the limit is crossed.
            val shown = SpendSenseNotifier.notifyBudgetExceeded(context, spent, budget)
            if (shown) repository.setBudgetAlertState("$monthKey|$STAGE_EXCEEDED")
        } else if (spent >= budget * 0.8) {
            if (stage == STAGE_WARNING) return
            val shown = SpendSenseNotifier.notifyBudgetWarning(context, spent, budget)
            if (shown) repository.setBudgetAlertState("$monthKey|$STAGE_WARNING")
        }
    }

    /**
     * Shows a short summary on the last day of the month, once. If the app did
     * not run on that day, it shows the summary in the first days of the next month.
     */
    fun checkMonthEnd(
        context: Context,
        expenses: List<Expense>,
        budget: Double,
        repository: ExpenseRepository,
        today: LocalDate = LocalDate.now()
    ) {
        val current = YearMonth.from(today)
        val target = when {
            today.dayOfMonth == current.lengthOfMonth() -> current
            today.dayOfMonth <= MONTH_END_CATCH_UP_DAYS -> current.minusMonths(1)
            else -> return
        }
        val monthKey = target.toString()
        if (repository.monthEndNotifiedMonth() == monthKey) return
        val spent = spentInMonth(expenses, target)
        if (spent <= 0.0) return
        val asOf = if (target == current) today else target.atEndOfMonth()
        val analysis = ForecastEngine.analyze(expenses = expenses, monthlyBudget = budget, today = asOf)
        val forecast = if (analysis.hasData) analysis.predictedTotal else null
        val shown = SpendSenseNotifier.notifyMonthEnd(context, target, spent, forecast)
        if (shown) repository.setMonthEndNotifiedMonth(monthKey)
    }

    private fun spentInMonth(expenses: List<Expense>, month: YearMonth): Double =
        expenses
            .filter { it.amount > 0.0 && YearMonth.from(millisToLocalDate(it.timestamp)) == month }
            .sumOf { it.amount }
}
