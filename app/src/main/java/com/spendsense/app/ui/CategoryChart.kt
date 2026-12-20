package com.spendsense.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spendsense.app.data.ExpenseCategory
import com.spendsense.app.util.formatMoney
import com.spendsense.app.util.formatPercent
import kotlin.math.atan2
import kotlin.math.hypot

data class CategorySlice(
    val category: ExpenseCategory,
    val amount: Double
) {
    val color: Color get() = categoryColor(category)
}

/** A fixed colour for each category. Chosen to read well on light and dark backgrounds. */
fun categoryColor(category: ExpenseCategory): Color = when (category) {
    ExpenseCategory.FOOD -> Color(0xFF2E9E63)
    ExpenseCategory.GROCERIES -> Color(0xFF4C8DF6)
    ExpenseCategory.TRANSPORT -> Color(0xFFF2A93B)
    ExpenseCategory.SHOPPING -> Color(0xFFE4679A)
    ExpenseCategory.BILLS -> Color(0xFF8B6FE8)
    ExpenseCategory.ENTERTAINMENT -> Color(0xFFE2695A)
    ExpenseCategory.HEALTH -> Color(0xFF2BB3B1)
    ExpenseCategory.EDUCATION -> Color(0xFF8A9A2E)
    ExpenseCategory.OTHER -> Color(0xFF8D8D99)
}

private val RingStroke = 30.dp

/**
 * A ring (donut) chart. Tapping a slice calls [onSliceClick] with that category.
 * The caller draws the total in the middle of the ring.
 */
@Composable
fun DonutChart(
    slices: List<CategorySlice>,
    onSliceClick: (ExpenseCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.amount }
    if (total <= 0.0) return

    Canvas(
        modifier = modifier.pointerInput(slices) {
            detectTapGestures { tap ->
                val dx = tap.x - size.width / 2f
                val dy = tap.y - size.height / 2f
                val outer = minOf(size.width, size.height) / 2f
                val inner = outer - RingStroke.toPx()
                val distance = hypot(dx, dy)
                // Ignore taps in the middle hole or well outside the ring.
                if (distance < inner - 8.dp.toPx() || distance > outer + 8.dp.toPx()) return@detectTapGestures
                var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                if (angle < 0f) angle += 360f
                var start = 0f
                for (slice in slices) {
                    val sweep = (slice.amount / total * 360.0).toFloat()
                    if (angle >= start && angle < start + sweep) {
                        onSliceClick(slice.category)
                        return@detectTapGestures
                    }
                    start += sweep
                }
            }
        }
    ) {
        val stroke = RingStroke.toPx()
        val diameter = size.minDimension - stroke
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val arcSize = Size(diameter, diameter)
        val gap = if (slices.size > 1) 1.5f else 0f
        var start = -90f
        slices.forEach { slice ->
            val sweep = (slice.amount / total * 360.0).toFloat()
            drawArc(
                color = slice.color,
                startAngle = start + gap / 2f,
                sweepAngle = (sweep - gap).coerceAtLeast(0.5f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Butt)
            )
            start += sweep
        }
    }
}

@Composable
fun CategoryLegendRow(
    slice: CategorySlice,
    share: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp)
    ) {
        Spacer(
            Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(slice.color)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "${slice.category.emoji} ${slice.category.label}",
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = formatMoney(slice.amount),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = formatPercent(share),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .width(46.dp)
                .padding(start = 8.dp)
        )
    }
}
