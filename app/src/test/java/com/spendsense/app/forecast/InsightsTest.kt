package com.spendsense.app.forecast

import com.spendsense.app.data.Expense
import com.spendsense.app.data.ExpenseCategory
import com.spendsense.app.data.PaymentMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class InsightsTest {

    private val zone = ZoneId.systemDefault()

    private fun expense(amount: Double, category: ExpenseCategory, date: LocalDate): Expense =
        Expense(
            id = "$amount-$date-$category",
            amount = amount,
            category = category,
            note = "",
            timestamp = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(),
            method = PaymentMethod.UPI
        )

    @Test
    fun comparesWithLastMonthUpToSameDay() {
        val today = LocalDate.of(2026, 12, 15)
        val expenses = listOf(
            expense(500.0, ExpenseCategory.FOOD, LocalDate.of(2026, 11, 3)),
            expense(100.0, ExpenseCategory.TRANSPORT, LocalDate.of(2026, 11, 10)),
            // After the 15th last month, so it must not count.
            expense(900.0, ExpenseCategory.SHOPPING, LocalDate.of(2026, 11, 20)),
            expense(500.0, ExpenseCategory.FOOD, LocalDate.of(2026, 12, 2)),
            expense(400.0, ExpenseCategory.FOOD, LocalDate.of(2026, 12, 2)),
            expense(100.0, ExpenseCategory.TRANSPORT, LocalDate.of(2026, 12, 10))
        )

        val result = computeMonthlyInsights(expenses, today)!!

        assertEquals(1000.0, result.thisMonthSpent, 0.001)
        assertEquals(600.0, result.lastMonthToDateSpent, 0.001)
        assertEquals(67, result.changePct)
        assertEquals(1000.0 / 15, result.avgPerDayThisMonth, 0.001)
        assertEquals(600.0 / 15, result.avgPerDayLastMonth, 0.001)
        assertEquals(ExpenseCategory.FOOD, result.grewMost!!.category)
        assertEquals(400.0, result.grewMost!!.change, 0.001)
        assertEquals(LocalDate.of(2026, 12, 2), result.biggestDay!!.date)
        assertEquals(900.0, result.biggestDay!!.amount, 0.001)
        assertEquals(2, result.biggestDay!!.count)
    }

    @Test
    fun returnsNullWhenAllDataIsFromThisMonth() {
        val today = LocalDate.of(2026, 12, 15)
        val expenses = listOf(expense(500.0, ExpenseCategory.FOOD, LocalDate.of(2026, 12, 2)))
        assertNull(computeMonthlyInsights(expenses, today))
    }

    @Test
    fun returnsNullForNoExpenses() {
        assertNull(computeMonthlyInsights(emptyList(), LocalDate.of(2026, 12, 15)))
    }
}
