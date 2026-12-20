package com.spendsense.app.forecast

import com.spendsense.app.data.Expense
import com.spendsense.app.data.ExpenseCategory
import com.spendsense.app.data.PaymentMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ForecastEngineTest {

    private val zone = ZoneId.systemDefault()
    private var counter = 0

    private fun expense(
        date: LocalDate,
        amount: Double,
        category: ExpenseCategory = ExpenseCategory.FOOD
    ): Expense {
        counter++
        return Expense(
            id = "id-$counter",
            amount = amount,
            category = category,
            note = "test",
            timestamp = date.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli(),
            method = PaymentMethod.UPI
        )
    }

    private fun dailyExpenses(from: LocalDate, to: LocalDate, amount: Double): List<Expense> {
        val list = mutableListOf<Expense>()
        var day = from
        while (!day.isAfter(to)) {
            list += expense(day, amount)
            day = day.plusDays(1)
        }
        return list
    }

    @Test
    fun noExpensesMeansNoForecast() {
        val result = ForecastEngine.analyze(emptyList(), today = LocalDate.of(2026, 12, 15))
        assertFalse(result.hasData)
        assertEquals(0.0, result.predictedTotal, 0.001)
        assertTrue(result.tips.isEmpty())
        assertEquals(Confidence.LOW, result.confidence)
    }

    @Test
    fun steadySpendingPredictsAboutTheSameMonthlyAmount() {
        val today = LocalDate.of(2026, 12, 15)
        // Sep: 3000, Oct: 3100 (31 days), Nov: 3000. Dec: 100 a day for 15 days, run rate 3100.
        val expenses = dailyExpenses(LocalDate.of(2026, 9, 1), today, 100.0)
        val result = ForecastEngine.analyze(expenses, monthlyBudget = 0.0, today = today)

        assertTrue(result.hasData)
        // Blend: 0.30*3000 + 0.15*3100 + 0.10*3000 + 0.45*3100 = 3060.
        // Trend: Nov vs Oct = (3000 - 3100) / 3100 = -3.23%, applied at 35% -> 3060 * 0.98871 = 3025.45.
        assertEquals(3025.45, result.predictedTotal, 0.5)
        assertEquals(Confidence.HIGH, result.confidence)
        assertEquals(4, result.monthsOfHistory)
        assertEquals(1500.0, result.currentMonthSpent, 0.01)
        assertEquals(3100.0, result.currentMonthProjected, 0.01)
        assertTrue(result.lowEstimate < result.predictedTotal)
        assertTrue(result.highEstimate > result.predictedTotal)
        assertTrue(result.categories.single().category == ExpenseCategory.FOOD)
        assertTrue(result.tips.any { it.title.contains("biggest cost") })
    }

    @Test
    fun singleMonthUsesRunRateAndLowConfidence() {
        val today = LocalDate.of(2026, 12, 10)
        val expenses = (1..5).map { expense(LocalDate.of(2026, 12, it), 200.0) }
        val result = ForecastEngine.analyze(expenses, today = today)

        // 1000 spent in 10 days -> 3100 for a 31-day month.
        assertEquals(3100.0, result.predictedTotal, 0.01)
        assertEquals(Confidence.LOW, result.confidence)
        assertEquals(1, result.monthsOfHistory)
    }

    @Test
    fun overBudgetForecastProducesBudgetTipAndCategoryTips() {
        val today = LocalDate.of(2026, 12, 15)
        val expenses = dailyExpenses(LocalDate.of(2026, 9, 1), today, 100.0)
        val result = ForecastEngine.analyze(expenses, monthlyBudget = 2500.0, today = today)

        assertEquals(3025.45 - 2500.0, result.projectedOverBudget, 0.5)
        assertTrue(result.tips.any { it.title.contains("over budget") })

        val budgetTip = result.tips.first { it.title.contains("over budget") }
        assertEquals(3025.45 - 2500.0, budgetTip.monthlySaving ?: 0.0, 0.5)
    }

    @Test
    fun spendingJumpCreatesSpikeTip() {
        val today = LocalDate.of(2026, 12, 5)
        val expenses = mutableListOf<Expense>()
        // October: 100 a day -> 3100. November: 200 a day -> 6000. December: 200 a day for 5 days.
        expenses += dailyExpenses(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), 100.0)
        expenses += dailyExpenses(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), 200.0)
        expenses += dailyExpenses(LocalDate.of(2026, 12, 1), today, 200.0)

        val result = ForecastEngine.analyze(expenses, today = today)
        val food = result.categories.single()
        assertEquals(ExpenseCategory.FOOD, food.category)
        assertEquals(94, food.changePct)
        assertTrue(result.tips.any { it.title.contains("jumped") })
    }
}
