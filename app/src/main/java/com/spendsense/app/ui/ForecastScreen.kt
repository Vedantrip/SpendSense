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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spendsense.app.data.Expense
import com.spendsense.app.forecast.CategoryForecast
import com.spendsense.app.forecast.ForecastResult
import com.spendsense.app.forecast.MonthInsights
import com.spendsense.app.forecast.Tip
import com.spendsense.app.forecast.computeMonthlyInsights
import com.spendsense.app.util.formatDayWithWeekday
import com.spendsense.app.util.formatMoneyWhole
import com.spendsense.app.util.formatPercent
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

private val SavingGreen = Color(0xFF2E9E63)

@Composable
fun ForecastScreen(
    analysis: ForecastResult,
    expenses: List<Expense>,
    onAddExpense: () -> Unit
) {
    if (!analysis.hasData) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyState(
                emoji = "🔮",
                title = "No forecast yet",
                message = "Add a few expenses. SpendSense will predict next month's spending and show you ways to spend less.",
                actionLabel = "Add expense",
                onAction = onAddExpense
            )
        }
        return
    }

    val today = LocalDate.now()
    val insights = remember(expenses, today) { computeMonthlyInsights(expenses, today) }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column {
                Text(
                    text = "Forecast",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Made on your phone from your own expenses",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item { ForecastHero(analysis) }
        item { TrimSimulator(analysis) }
        item { ThisMonthCard(analysis) }
        if (insights != null) item { MonthInsightsCard(insights) }

        if (analysis.categories.isNotEmpty()) {
            item { SectionTitle("Where the money will go") }
            items(analysis.categories.take(6), key = { it.category.name }) { category ->
                CategoryRow(category)
            }
        }

        if (analysis.tips.isNotEmpty()) {
            item { SectionTitle("Ways to spend less") }
            items(analysis.tips, key = { it.title }) { tip ->
                TipCard(tip)
            }
        }

        item {
            Text(
                text = "This forecast is an estimate from your past spending. It is not financial advice.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun ForecastHero(a: ForecastResult) {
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
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Next month · ${a.nextMonthLabel}",
                style = MaterialTheme.typography.labelLarge,
                color = onPrimary.copy(alpha = 0.85f)
            )
            Text(
                text = formatMoneyWhole(a.predictedTotal),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Likely between ${formatMoneyWhole(a.lowEstimate)} and ${formatMoneyWhole(a.highEstimate)}",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = onPrimary.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "● ${a.confidence.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "from ${a.monthsOfHistory} month${if (a.monthsOfHistory == 1) "" else "s"} of data",
                    style = MaterialTheme.typography.bodySmall,
                    color = onPrimary.copy(alpha = 0.85f)
                )
            }
            Text(
                text = "About ${formatMoneyWhole(a.dailyAverageNextMonth)} a day.",
                style = MaterialTheme.typography.bodySmall,
                color = onPrimary.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun TrimSimulator(a: ForecastResult) {
    val top = a.categories.firstOrNull() ?: return
    var cutPct by rememberSaveable { mutableFloatStateOf(0f) }
    val saving = top.predicted * cutPct / 100.0

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "What if you cut ${top.category.label}?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Move the slider to see how your forecast changes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Cut ${cutPct.roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Saves ${formatMoneyWhole(saving)} / month",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = cutPct,
                onValueChange = { cutPct = it },
                valueRange = 0f..40f,
                steps = 7,
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.padding(top = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "New forecast",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatMoneyWhole(a.predictedTotal - saving),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Cut amount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${formatMoneyWhole(saving)} / month",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun ThisMonthCard(a: ForecastResult) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "${a.currentMonthLabel} so far",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Spent so far",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatMoneyWhole(a.currentMonthSpent),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Month-end estimate",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatMoneyWhole(a.currentMonthProjected),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (a.monthlyBudget > 0.0) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val diff = a.currentMonthProjected - a.monthlyBudget
                Text(
                    text = if (diff > 0.0) {
                        "At this pace you may go ${formatMoneyWhole(diff)} over your ${formatMoneyWhole(a.monthlyBudget)} budget."
                    } else {
                        "At this pace you will stay ${formatMoneyWhole(-diff)} under your ${formatMoneyWhole(a.monthlyBudget)} budget."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MonthInsightsCard(m: MonthInsights) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "This month vs last month",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Last month is counted only up to today's date, for a fair comparison.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Spent so far",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatMoneyWhole(m.thisMonthSpent),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Last month by this day",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatMoneyWhole(m.lastMonthToDateSpent),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            val pct = m.changePct
            if (pct != null) {
                val up = pct > 0
                val text = when {
                    pct == 0 -> "About the same as last month."
                    up -> "${abs(pct)}% more than last month. That is ${formatMoneyWhole(abs(m.changeAmount))} more."
                    else -> "${abs(pct)}% less than last month. You kept ${formatMoneyWhole(abs(m.changeAmount))}."
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (up) MaterialTheme.colorScheme.error else SavingGreen
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Average per day",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatMoneyWhole(m.avgPerDayThisMonth),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Last month per day",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatMoneyWhole(m.avgPerDayLastMonth),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            val grew = m.grewMost
            if (grew != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Grew the most",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${grew.category.emoji} ${grew.category.label}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${formatMoneyWhole(grew.thisMonth)} now, ${formatMoneyWhole(grew.lastMonth)} last month",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "+${formatMoneyWhole(grew.change)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            val day = m.biggestDay
            if (day != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Biggest spend day",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${formatDayWithWeekday(day.date)} · ${day.count} payment${if (day.count == 1) "" else "s"}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = formatMoneyWhole(day.amount),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(c: CategoryForecast) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CategoryBadge(c.category, 36.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    text = c.category.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${formatPercent(c.share)} of forecast · last month ${formatMoneyWhole(c.lastMonthSpent)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatMoneyWhole(c.predicted),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                val change = c.changePct
                if (change != null && change != 0) {
                    val up = change > 0
                    Text(
                        text = "${if (up) "▲" else "▼"} ${abs(change)}% vs ${c.prevMonthLabel ?: "earlier"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (up) MaterialTheme.colorScheme.error else SavingGreen
                    )
                }
            }
        }
        LinearProgressIndicator(
            progress = { c.share.toFloat().coerceIn(0f, 1f) },
            gapSize = 0.dp,
            drawStopIndicator = {},
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun TipCard(tip: Tip) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(tip.emoji, fontSize = 18.sp)
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = tip.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = tip.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val saving = tip.monthlySaving
                if (saving != null && saving > 0.0) {
                    Text(
                        text = "Could save about ${formatMoneyWhole(saving)} a month",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}
