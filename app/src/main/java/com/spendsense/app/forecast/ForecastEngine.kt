package com.spendsense.app.forecast

import com.spendsense.app.data.Expense
import com.spendsense.app.data.ExpenseCategory
import com.spendsense.app.util.formatMoneyWhole
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class Confidence(val label: String) {
    LOW("Early estimate"),
    MEDIUM("Fair estimate"),
    HIGH("Strong estimate")
}

data class CategoryForecast(
    val category: ExpenseCategory,
    val predicted: Double,
    val lastMonthSpent: Double,
    val monthBeforeLastSpent: Double?,
    val share: Double,
    val prevMonthLabel: String? = null
) {
    /** Percent change from the month before last to last month. Null when there is no earlier month. */
    val changePct: Int?
        get() = monthBeforeLastSpent?.takeIf { it > 0.0 }?.let { prev ->
            ((lastMonthSpent - prev) / prev * 100).roundToInt()
        }
}

data class Tip(
    val emoji: String,
    val title: String,
    val detail: String,
    val monthlySaving: Double? = null
)

data class ForecastResult(
    val hasData: Boolean,
    val nextMonthLabel: String,
    val currentMonthLabel: String,
    val predictedTotal: Double,
    val lowEstimate: Double,
    val highEstimate: Double,
    val dailyAverageNextMonth: Double,
    val currentMonthSpent: Double,
    val currentMonthProjected: Double,
    val todaySpent: Double,
    val daysElapsed: Int,
    val daysInCurrentMonth: Int,
    val monthlyBudget: Double,
    val budgetLeftThisMonth: Double?,
    val safeToSpendPerDay: Double?,
    val projectedOverBudget: Double,
    val confidence: Confidence,
    val monthsOfHistory: Int,
    val categories: List<CategoryForecast>,
    val tips: List<Tip>,
    val lastMonthTotal: Double?,
    val monthBeforeLastTotal: Double?
) {
    val avgPerDayThisMonth: Double
        get() = if (daysElapsed > 0) currentMonthSpent / daysElapsed else 0.0
}

/**
 * On-device forecast engine.
 *
 * Next month's total is a weighted blend of:
 *  - the current month's run rate (spent so far, scaled to the full month),
 *  - the last three complete months (newer months get more weight),
 *  - a small trend adjustment based on the last two complete months.
 *
 * It has no Android dependencies and no network calls, so it is easy to test.
 */
object ForecastEngine {

    fun analyze(
        expenses: List<Expense>,
        monthlyBudget: Double = 0.0,
        today: LocalDate = LocalDate.now()
    ): ForecastResult {
        val zone = ZoneId.systemDefault()
        val current = YearMonth.from(today)
        val next = current.plusMonths(1)
        val dateOf: (Expense) -> LocalDate = { Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() }

        val dated = expenses
            .filter { it.amount > 0.0 && it.timestamp > 0L && !dateOf(it).isAfter(today) }
            .map { it to dateOf(it) }
        val byMonth: Map<YearMonth, List<Expense>> =
            dated.groupBy({ YearMonth.from(it.second) }, { it.first })

        val currentExpenses = byMonth[current].orEmpty()
        val currentSpent = currentExpenses.sumOf { it.amount }
        val todaySpent = dated.filter { it.second == today }.sumOf { it.first.amount }
        val daysElapsed = today.dayOfMonth
        val daysInCurrent = current.lengthOfMonth()
        val runRate = currentSpent / daysElapsed * daysInCurrent

        val firstMonth = byMonth.keys.minOrNull()
        val m1Month = current.minusMonths(1)
        val m2Month = current.minusMonths(2)
        val m3Month = current.minusMonths(3)

        // Total for a complete month, or null when tracking had not started yet.
        fun monthTotal(month: YearMonth): Double? {
            if (firstMonth == null || month < firstMonth || month >= current) return null
            return byMonth[month].orEmpty().sumOf { it.amount }
        }

        val m1 = monthTotal(m1Month)
        val m2 = monthTotal(m2Month)
        val m3 = monthTotal(m3Month)

        val predictedRaw = predictSeries(runRate, daysElapsed, currentSpent > 0.0, m1, m2, m3)

        // Per-category predictions, using the same method on each category.
        data class CategoryCalc(
            val category: ExpenseCategory,
            val predicted: Double,
            val lastMonth: Double,
            val monthBeforeLast: Double?
        )

        val calcs = ExpenseCategory.entries.mapNotNull { category ->
            fun categoryTotal(month: YearMonth): Double? {
                if (firstMonth == null || month < firstMonth || month >= current) return null
                return byMonth[month].orEmpty().filter { it.category == category }.sumOf { it.amount }
            }

            val spentThisMonth = currentExpenses.filter { it.category == category }.sumOf { it.amount }
            val categoryRunRate = spentThisMonth / daysElapsed * daysInCurrent
            val predicted = predictSeries(
                runRate = categoryRunRate,
                currentDay = daysElapsed,
                hasCurrent = spentThisMonth > 0.0,
                m1 = categoryTotal(m1Month),
                m2 = categoryTotal(m2Month),
                m3 = categoryTotal(m3Month)
            )
            if (predicted < 0.01) null
            else CategoryCalc(category, predicted, categoryTotal(m1Month) ?: 0.0, categoryTotal(m2Month))
        }

        val categorySum = calcs.sumOf { it.predicted }
        val predictedTotal = if (predictedRaw > 0.0) predictedRaw else categorySum
        val scale = if (categorySum > 0.0 && predictedTotal > 0.0) predictedTotal / categorySum else 0.0

        val prevMonthLabel = m2Month.atDay(1)
            .format(DateTimeFormatter.ofPattern("MMM", Locale.getDefault()))

        val categories = calcs
            .map {
                CategoryForecast(
                    category = it.category,
                    predicted = it.predicted * scale,
                    lastMonthSpent = it.lastMonth,
                    monthBeforeLastSpent = it.monthBeforeLast,
                    share = if (predictedTotal > 0.0) it.predicted * scale / predictedTotal else 0.0,
                    prevMonthLabel = if (it.monthBeforeLast != null) prevMonthLabel else null
                )
            }
            .sortedByDescending { it.predicted }

        val completeTotals = listOfNotNull(m1, m2, m3)
        val monthsWithData = byMonth.count { (month, list) -> month <= current && list.isNotEmpty() }
        val hasData = predictedTotal > 0.0 && dated.isNotEmpty()

        val confidence = when {
            !hasData -> Confidence.LOW
            completeTotals.size >= 2 && daysElapsed >= 7 && monthsWithData >= 3 -> Confidence.HIGH
            completeTotals.isNotEmpty() || daysElapsed >= 14 -> Confidence.MEDIUM
            else -> Confidence.LOW
        }

        // The more stable past months are, the narrower the estimate range.
        val margin = if (completeTotals.size >= 2) {
            val mean = completeTotals.average()
            val variance = completeTotals.sumOf { (it - mean) * (it - mean) } / completeTotals.size
            val cv = if (mean > 0.0) sqrt(variance) / mean else 0.15
            (cv * 0.7).coerceIn(0.07, 0.25)
        } else {
            when (confidence) {
                Confidence.LOW -> 0.25
                Confidence.MEDIUM -> 0.15
                Confidence.HIGH -> 0.08
            }
        }

        val hasBudget = monthlyBudget > 0.0
        val remainingDays = daysInCurrent - daysElapsed + 1
        val budgetLeft = if (hasBudget) monthlyBudget - currentSpent else null
        val safePerDay = if (hasBudget) max(0.0, monthlyBudget - currentSpent) / remainingDays else null

        val tips = if (hasData) {
            buildTips(
                categories = categories,
                predictedTotal = predictedTotal,
                monthlyBudget = monthlyBudget,
                currentExpenses = currentExpenses,
                dated = dated,
                today = today
            )
        } else {
            emptyList()
        }

        return ForecastResult(
            hasData = hasData,
            nextMonthLabel = nextLabel(next, current),
            currentMonthLabel = currentLabel(current),
            predictedTotal = predictedTotal,
            lowEstimate = predictedTotal * (1.0 - margin),
            highEstimate = predictedTotal * (1.0 + margin),
            dailyAverageNextMonth = predictedTotal / next.lengthOfMonth(),
            currentMonthSpent = currentSpent,
            currentMonthProjected = if (currentSpent > 0.0) runRate else 0.0,
            todaySpent = todaySpent,
            daysElapsed = daysElapsed,
            daysInCurrentMonth = daysInCurrent,
            monthlyBudget = monthlyBudget,
            budgetLeftThisMonth = budgetLeft,
            safeToSpendPerDay = safePerDay,
            projectedOverBudget = if (hasBudget) predictedTotal - monthlyBudget else 0.0,
            confidence = confidence,
            monthsOfHistory = monthsWithData,
            categories = categories,
            tips = tips,
            lastMonthTotal = m1,
            monthBeforeLastTotal = m2
        )
    }

    /**
     * Weighted estimate for one spending series (a category, or all spending).
     * [m1] is last complete month, [m2] two months ago, [m3] three months ago.
     * A null month means "not tracked yet" and is skipped.
     */
    private fun predictSeries(
        runRate: Double,
        currentDay: Int,
        hasCurrent: Boolean,
        m1: Double?,
        m2: Double?,
        m3: Double?
    ): Double {
        val values = mutableListOf<Double>()
        val weights = mutableListOf<Double>()

        if (m1 != null) {
            values += m1
            weights += 0.30
        }
        if (m2 != null) {
            values += m2
            weights += 0.15
        }
        if (m3 != null) {
            values += m3
            weights += 0.10
        }
        val hasHistory = values.isNotEmpty()
        if (hasCurrent && runRate > 0.0) {
            // Trust the current run rate more once the month has enough days behind it.
            val trust = when {
                !hasHistory -> 1.0
                currentDay >= 14 -> 0.45
                currentDay >= 7 -> 0.40
                else -> 0.25
            }
            values += runRate
            weights += trust
        }
        if (values.isEmpty()) return 0.0

        var base = values.indices.sumOf { values[it] * weights[it] } / weights.sum()

        // Gentle trend adjustment when two complete months exist.
        if (m1 != null && m2 != null && m2 > 0.0) {
            val trend = ((m1 - m2) / m2).coerceIn(-0.25, 0.25)
            base *= 1.0 + trend * 0.35
        }
        return max(0.0, base)
    }

    private fun buildTips(
        categories: List<CategoryForecast>,
        predictedTotal: Double,
        monthlyBudget: Double,
        currentExpenses: List<Expense>,
        dated: List<Pair<Expense, LocalDate>>,
        today: LocalDate
    ): List<Tip> {
        val money: (Double) -> String = { formatMoneyWhole(it) }
        val tips = mutableListOf<Tip>()

        // 1. The biggest category and how much a 20% cut would save.
        val top = categories.firstOrNull()
        if (top != null && top.share >= 0.25) {
            val cut = top.predicted * 0.2
            tips += Tip(
                emoji = top.category.emoji,
                title = "${top.category.label} is your biggest cost",
                detail = "It is about ${money(top.predicted)} next month (${(top.share * 100).roundToInt()}% of spending). " +
                    "Trimming it by 20% keeps ${money(cut)} with you. ${categoryAction(top.category)}",
                monthlySaving = cut
            )
        }

        // 2. Budget check for next month.
        if (monthlyBudget > 0.0) {
            val gap = predictedTotal - monthlyBudget
            tips += if (gap > 0.0) {
                Tip(
                    emoji = "🎯",
                    title = "Your forecast is over budget",
                    detail = "You plan to spend ${money(predictedTotal)} but your budget is ${money(monthlyBudget)}. " +
                        "To fit it, cut about ${money(gap / 4.0)} per week (${money(gap / 30.0)} a day).",
                    monthlySaving = gap
                )
            } else {
                Tip(
                    emoji = "✅",
                    title = "You are on track for your budget",
                    detail = "Your forecast is ${money(-gap)} under your ${money(monthlyBudget)} budget. " +
                        "Move that amount to savings on payday, before you spend it."
                )
            }
        }

        // 3. Categories that jumped last month.
        categories
            .filter {
                val prev = it.monthBeforeLastSpent
                prev != null && prev >= 100.0 && it.lastMonthSpent > prev * 1.25 && it.lastMonthSpent - prev >= 100.0
            }
            .sortedByDescending { it.lastMonthSpent - (it.monthBeforeLastSpent ?: 0.0) }
            .take(2)
            .forEach { c ->
                val prev = c.monthBeforeLastSpent ?: return@forEach
                val jump = ((c.lastMonthSpent - prev) / prev * 100).roundToInt()
                val saving = max(0.0, c.predicted - prev)
                tips += Tip(
                    emoji = "📈",
                    title = "${c.category.label} jumped $jump% last month",
                    detail = "It rose from ${money(prev)} to ${money(c.lastMonthSpent)}. " +
                        "If you bring it back to ${money(prev)}, you could save about ${money(saving)} next month.",
                    monthlySaving = if (saving > 0.0) saving else null
                )
            }

        // 4. Many small payments in the current month.
        val small = currentExpenses.filter { it.amount <= 150.0 }
        if (small.size >= 8) {
            val smallTotal = small.sumOf { it.amount }
            tips += Tip(
                emoji = "🪙",
                title = "Small payments add up",
                detail = "You made ${small.size} payments of ₹150 or less this month. They total ${money(smallTotal)}. " +
                    "Skipping half of them saves about ${money(smallTotal / 2.0)} a month.",
                monthlySaving = smallTotal / 2.0
            )
        }

        // 5. Weekend spending compared with weekdays (last 6 weeks).
        val earliest = dated.minOfOrNull { it.second }
        if (earliest != null && !earliest.isAfter(today.minusDays(13))) {
            val start = maxOf(today.minusDays(41), earliest)
            val spendByDay = dated
                .filter { !it.second.isBefore(start) }
                .groupBy({ it.second }, { it.first.amount })
                .mapValues { it.value.sum() }

            var weekendSum = 0.0
            var weekendDays = 0
            var weekdaySum = 0.0
            var weekdayDays = 0
            var day = start
            while (!day.isAfter(today)) {
                val amount = spendByDay[day] ?: 0.0
                val isWeekend = day.dayOfWeek == DayOfWeek.SATURDAY || day.dayOfWeek == DayOfWeek.SUNDAY
                if (isWeekend) {
                    weekendSum += amount
                    weekendDays++
                } else {
                    weekdaySum += amount
                    weekdayDays++
                }
                day = day.plusDays(1)
            }
            val weekendAvg = if (weekendDays > 0) weekendSum / weekendDays else 0.0
            val weekdayAvg = if (weekdayDays > 0) weekdaySum / weekdayDays else 0.0
            if (weekdayAvg > 0.0 && weekendAvg > weekdayAvg * 1.25 && weekendAvg - weekdayAvg > 40.0) {
                val saving = (weekendAvg - weekdayAvg) * (2.0 * 52.0 / 12.0)
                tips += Tip(
                    emoji = "📅",
                    title = "Weekends cost more",
                    detail = "You spend about ${money(weekendAvg)} on a weekend day and ${money(weekdayAvg)} on a weekday. " +
                        "Keeping weekends closer to weekdays would save about ${money(saving)} a month.",
                    monthlySaving = saving
                )
            }
        }

        // 6. Always give at least one easy rule of thumb.
        if (tips.size < 2 && predictedTotal > 0.0) {
            tips += Tip(
                emoji = "✂️",
                title = "Try a 10% trim",
                detail = "Cut 10% from each category next month and save about ${money(predictedTotal * 0.1)}.",
                monthlySaving = predictedTotal * 0.1
            )
        }
        if (tips.size < 2 && top != null) {
            tips += Tip(
                emoji = "📝",
                title = "Log every payment for a week",
                detail = "More data makes the forecast sharper. " +
                    "Right now it shows about ${money(top.lastMonthSpent)} for ${top.category.label} last month.",
                monthlySaving = null
            )
        }
        return tips
    }

    private fun categoryAction(category: ExpenseCategory): String = when (category) {
        ExpenseCategory.FOOD -> "Packing lunch two days a week is an easy start."
        ExpenseCategory.GROCERIES -> "Check the kitchen first and shop with a list."
        ExpenseCategory.TRANSPORT -> "Combine trips, or use a bus pass on busy days."
        ExpenseCategory.SHOPPING -> "Use a 48-hour wait rule before any online order."
        ExpenseCategory.BILLS -> "Review your plans and turn off unused subscriptions."
        ExpenseCategory.ENTERTAINMENT -> "Set a fixed fun budget for the month and pay from it."
        ExpenseCategory.HEALTH -> "Compare pharmacy prices, and buy generic when your doctor agrees."
        ExpenseCategory.EDUCATION -> "Pick one course at a time and finish it first."
        ExpenseCategory.OTHER -> "Check what is inside this group and name it clearly."
    }

    private fun nextLabel(next: YearMonth, current: YearMonth): String {
        val pattern = if (next.year == current.year) "MMMM" else "MMMM yyyy"
        return next.atDay(1).format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
    }

    private fun currentLabel(current: YearMonth): String =
        current.atDay(1).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
}
