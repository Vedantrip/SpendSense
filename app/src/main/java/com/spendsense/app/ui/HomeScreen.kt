package com.spendsense.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spendsense.app.data.Expense
import com.spendsense.app.data.ExpenseCategory
import com.spendsense.app.forecast.ForecastResult
import com.spendsense.app.util.formatMoney
import com.spendsense.app.util.formatMoneyWhole
import com.spendsense.app.util.formatMonthYear
import com.spendsense.app.util.millisToLocalDate
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun HomeScreen(
    analysis: ForecastResult,
    expenses: List<Expense>,
    today: LocalDate,
    onAddExpense: () -> Unit,
    onEditBudget: () -> Unit,
    onOpenForecast: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCategory: (ExpenseCategory) -> Unit
) {
    val recent = remember(expenses) { expenses.take(5) }
    val thisMonth = remember(today) { YearMonth.from(today) }
    val paymentsThisMonth = remember(expenses, thisMonth) {
        expenses.count { YearMonth.from(millisToLocalDate(it.timestamp)) == thisMonth }
    }
    val slices = remember(expenses, thisMonth) {
        expenses
            .filter { YearMonth.from(millisToLocalDate(it.timestamp)) == thisMonth }
            .groupBy { it.category }
            .map { (category, list) -> CategorySlice(category, list.sumOf { it.amount }) }
            .sortedByDescending { it.amount }
    }
    val monthSpent = slices.sumOf { it.amount }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column {
                Text(
                    text = "SpendSense",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = formatMonthYear(thisMonth),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item { MonthSummaryCard(analysis = analysis, onEditBudget = onEditBudget) }

        // Stats, chart and forecast only make sense after the first expense.
        if (expenses.isNotEmpty()) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        title = "Today",
                        value = formatMoney(analysis.todaySpent),
                        subtitle = "Avg ${formatMoneyWhole(analysis.avgPerDayThisMonth)} / day",
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Payments",
                        value = paymentsThisMonth.toString(),
                        subtitle = "this month",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                WeeklySpendingCard(expenses = expenses, today = today)
            }

            item {
                CategoryBreakdownCard(
                    monthName = analysis.currentMonthLabel.substringBefore(" "),
                    slices = slices,
                    total = monthSpent,
                    onCategoryClick = onOpenCategory,
                    onOpenHistory = onOpenHistory
                )
            }

            item {
                PaymentMethodCard(expenses = expenses, today = today)
            }

            val topTip = analysis.tips.firstOrNull()
            if (topTip != null) {
                item {
                    SmartTipCard(tip = topTip, onClick = onOpenForecast)
                }
            }

            item { RecurringSummaryCard(expenses = expenses) }

            item { ForecastTeaser(analysis = analysis, onClick = onOpenForecast) }
        }

        item {
            SectionTitle(
                title = "Recent expenses",
                actionLabel = if (expenses.isNotEmpty()) "See all" else null,
                onAction = if (expenses.isNotEmpty()) onOpenHistory else null
            )
        }

        if (expenses.isEmpty()) {
            item {
                EmptyState(
                    emoji = "💸",
                    title = "No expenses yet",
                    message = "Log your first payment. SpendSense will track your month and predict what comes next.",
                    actionLabel = "Add expense",
                    onAction = onAddExpense
                )
            }
        } else {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        recent.forEach { expense ->
                            ExpenseRow(expense = expense, showDate = true)
                        }
                    }
                }
            }
            if (expenses.size > recent.size) {
                item {
                    TextButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("View all ${expenses.size} payments")
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthSummaryCard(analysis: ForecastResult, onEditBudget: () -> Unit) {
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = onPrimary
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Spent in ${analysis.currentMonthLabel.substringBefore(" ")}",
                    style = MaterialTheme.typography.labelLarge,
                    color = onPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onEditBudget,
                    colors = ButtonDefaults.textButtonColors(contentColor = onPrimary)
                ) {
                    Text(if (analysis.monthlyBudget > 0.0) "Edit budget" else "Set budget")
                }
            }
            Text(
                text = formatMoney(analysis.currentMonthSpent),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (analysis.currentMonthSpent > 0.0) {
                    "On track for ${formatMoneyWhole(analysis.currentMonthProjected)} by month end"
                } else {
                    "Add your first expense to see your pace"
                },
                style = MaterialTheme.typography.bodyMedium
            )

            if (analysis.monthlyBudget > 0.0) {
                Spacer(Modifier.height(2.dp))
                val fraction = (analysis.currentMonthSpent / analysis.monthlyBudget)
                    .coerceIn(0.0, 1.0)
                    .toFloat()
                LinearProgressIndicator(
                    progress = { fraction },
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.25f),
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                val left = analysis.budgetLeftThisMonth ?: 0.0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Budget ${formatMoneyWhole(analysis.monthlyBudget)}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (left >= 0.0) {
                            "${formatMoneyWhole(left)} left"
                        } else {
                            "${formatMoneyWhole(-left)} over budget"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                val safe = analysis.safeToSpendPerDay
                if (safe != null && left >= 0.0) {
                    Text(
                        text = "Safe to spend: ${formatMoneyWhole(safe)} per day for the rest of the month",
                        style = MaterialTheme.typography.bodySmall,
                        color = onPrimary.copy(alpha = 0.85f)
                    )
                }
            } else {
                Text(
                    text = "Set a monthly budget to see your daily limit and early warnings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = onPrimary.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun CategoryBreakdownCard(
    monthName: String,
    slices: List<CategorySlice>,
    total: Double,
    onCategoryClick: (ExpenseCategory) -> Unit,
    onOpenHistory: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Spending by category",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (slices.isEmpty()) {
                            "No spending in $monthName yet"
                        } else {
                            "Tap a slice to see those payments"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onOpenHistory) { Text("History") }
            }

            if (slices.isNotEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    DonutChart(
                        slices = slices,
                        onSliceClick = onCategoryClick,
                        modifier = Modifier.size(208.dp)
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formatMoneyWhole(total),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "this month",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                slices.forEach { slice ->
                    CategoryLegendRow(
                        slice = slice,
                        share = slice.amount / total,
                        onClick = { onCategoryClick(slice.category) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ForecastTeaser(analysis: ForecastResult, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("🔮", fontSize = 20.sp)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Next month forecast · ${analysis.nextMonthLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (analysis.hasData) {
                    Text(
                        text = formatMoneyWhole(analysis.predictedTotal),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Likely ${formatMoneyWhole(analysis.lowEstimate)} to ${formatMoneyWhole(analysis.highEstimate)} · ${analysis.confidence.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Add an expense to get your forecast",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "You will also get tips to spend less.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = "Open forecast",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
