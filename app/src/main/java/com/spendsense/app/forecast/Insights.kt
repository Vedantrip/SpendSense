package com.spendsense.app.forecast

import com.spendsense.app.data.Expense
import com.spendsense.app.data.ExpenseCategory
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

/** One category's spending this month compared with last month, same days. */
data class CategoryChange(
    val category: ExpenseCategory,
    val thisMonth: Double,
    val lastMonth: Double
) {
    val change: Double get() = thisMonth - lastMonth
}

data class BiggestDay(val date: LocalDate, val amount: Double, val count: Int)

/** This month so far, compared with last month up to the same day. */
data class MonthInsights(
    val thisMonthSpent: Double,
    val lastMonthToDateSpent: Double,
    val changePct: Int?,
    val avgPerDayThisMonth: Double,
    val avgPerDayLastMonth: Double,
    val grewMost: CategoryChange?,
    val biggestDay: BiggestDay?
) {
    val changeAmount: Double get() = thisMonthSpent - lastMonthToDateSpent
}

/**
 * Compares this month so far with last month up to the same day.
 * Returns null when all expenses are from this month, so there is nothing to compare.
 * Has no Android dependencies, so it is easy to test.
 */
fun computeMonthlyInsights(expenses: List<Expense>, today: LocalDate = LocalDate.now()): MonthInsights? {
    val zone = ZoneId.systemDefault()
    val current = YearMonth.from(today)
    val last = current.minusMonths(1)
    val dated = expenses
        .filter { it.amount > 0.0 && it.timestamp > 0L }
        .map { it to Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() }

    val firstDate = dated.minOfOrNull { it.second } ?: return null
    if (YearMonth.from(firstDate) == current) return null

    val thisExpenses = dated.filter { YearMonth.from(it.second) == current && !it.second.isAfter(today) }
    val lastCutoff = last.atDay(minOf(today.dayOfMonth, last.lengthOfMonth()))
    val lastExpenses = dated.filter { YearMonth.from(it.second) == last && !it.second.isAfter(lastCutoff) }

    val thisTotal = thisExpenses.sumOf { it.first.amount }
    val lastTotal = lastExpenses.sumOf { it.first.amount }
    val changePct = if (lastTotal > 0.0) {
        ((thisTotal - lastTotal) / lastTotal * 100).roundToInt()
    } else {
        null
    }

    val daysThis = today.dayOfMonth
    val daysLast = minOf(today.dayOfMonth, last.lengthOfMonth())
    val avgThis = if (daysThis > 0) thisTotal / daysThis else 0.0
    val avgLast = if (daysLast > 0) lastTotal / daysLast else 0.0

    val byCategoryThis = thisExpenses.groupBy({ it.first.category }, { it.first.amount })
        .mapValues { it.value.sum() }
    val byCategoryLast = lastExpenses.groupBy({ it.first.category }, { it.first.amount })
        .mapValues { it.value.sum() }
    val grewMost = ExpenseCategory.entries
        .map { CategoryChange(it, byCategoryThis[it] ?: 0.0, byCategoryLast[it] ?: 0.0) }
        .filter { it.change > 0.0 && it.thisMonth > 0.0 }
        .maxByOrNull { it.change }

    val biggestDay = thisExpenses
        .groupBy { it.second }
        .map { (date, list) -> BiggestDay(date, list.sumOf { it.first.amount }, list.size) }
        .maxByOrNull { it.amount }

    return MonthInsights(
        thisMonthSpent = thisTotal,
        lastMonthToDateSpent = lastTotal,
        changePct = changePct,
        avgPerDayThisMonth = avgThis,
        avgPerDayLastMonth = avgLast,
        grewMost = grewMost,
        biggestDay = biggestDay
    )
}
