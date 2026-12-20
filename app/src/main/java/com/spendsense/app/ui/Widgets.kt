package com.spendsense.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spendsense.app.data.Expense
import com.spendsense.app.data.PaymentMethod
import com.spendsense.app.forecast.Tip
import com.spendsense.app.util.formatMoney
import com.spendsense.app.util.formatMoneyWhole
import com.spendsense.app.util.formatPercent
import com.spendsense.app.util.millisToLocalDate
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class DayTotal(val date: LocalDate, val total: Double)

/** A small bar chart of the last 7 days of spending. */
@Composable
fun WeeklySpendingCard(expenses: List<Expense>, today: LocalDate) {
    val days = remember(expenses, today) {
        (6 downTo 0).map { back ->
            val date = today.minusDays(back.toLong())
            val total = expenses
                .filter { it.amount > 0.0 && millisToLocalDate(it.timestamp) == date }
                .sumOf { it.amount }
            DayTotal(date, total)
        }
    }
    val total = days.sumOf { it.total }
    val max = days.maxOfOrNull { it.total } ?: 0.0
    val weekdayFormat = remember { DateTimeFormatter.ofPattern("EEEEE", Locale.getDefault()) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Last 7 days",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "How much you spent each day",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = formatMoneyWhole(total),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEach { day ->
                    val fraction = if (max > 0.0) (day.total / max).toFloat() else 0f
                    val barHeight = if (day.total <= 0.0) 4.dp else (82.dp * fraction).coerceAtLeast(8.dp)
                    val isToday = day.date == today
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(barHeight)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isToday) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                )
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = day.date.format(weekdayFormat),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isToday) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

/** Shows how the month's spending is split across payment methods. */
@Composable
fun PaymentMethodCard(expenses: List<Expense>, today: LocalDate) {
    val month = YearMonth.from(today)
    val rows = remember(expenses, month) {
        val monthly = expenses.filter {
            it.amount > 0.0 && YearMonth.from(millisToLocalDate(it.timestamp)) == month
        }
        val total = monthly.sumOf { it.amount }
        if (total <= 0.0) {
            emptyList()
        } else {
            PaymentMethod.entries
                .map { method -> method to monthly.filter { it.method == method }.sumOf { it.amount } }
                .filter { it.second > 0.0 }
                .sortedByDescending { it.second }
        }
    }
    if (rows.isEmpty()) return
    val total = rows.sumOf { it.second }
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary
    )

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
                text = "How you paid this month",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            rows.forEachIndexed { index, (method, amount) ->
                val color = colors[index % colors.size]
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${method.emoji} ${method.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatMoney(amount),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = formatPercent(amount / total),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .width(46.dp)
                                .padding(start = 8.dp)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (amount / total).toFloat().coerceIn(0f, 1f) },
                        color = color,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        }
    }
}

/** One forecast tip, shown on the Home screen. Tapping it opens the Forecast tab. */
@Composable
fun SmartTipCard(tip: Tip, onClick: () -> Unit) {
    val content = MaterialTheme.colorScheme.onSecondaryContainer
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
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
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(tip.emoji, fontSize = 19.sp)
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Smart tip",
                    style = MaterialTheme.typography.labelMedium,
                    color = content.copy(alpha = 0.75f)
                )
                Text(
                    text = tip.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = content
                )
                Text(
                    text = tip.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = content.copy(alpha = 0.85f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = "Open forecast",
                tint = content
            )
        }
    }
}

/** Lists how many repeating expenses exist and their total for one month. */
@Composable
fun RecurringSummaryCard(expenses: List<Expense>) {
    val templates = remember(expenses) {
        expenses.filter { it.recurring && it.recurringParentId == null && it.amount > 0.0 }
    }
    if (templates.isEmpty()) return
    val monthly = templates.sumOf { it.amount }

    Card(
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
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("🔁", fontSize = 19.sp)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Monthly repeats",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${templates.size} repeating expense${if (templates.size == 1) "" else "s"} · " +
                        "about ${formatMoneyWhole(monthly)} each month",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
