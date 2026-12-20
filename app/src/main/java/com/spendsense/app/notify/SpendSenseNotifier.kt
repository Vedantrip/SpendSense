package com.spendsense.app.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.spendsense.app.MainActivity
import com.spendsense.app.R
import com.spendsense.app.util.formatMoneyWhole
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Small on-phone notices: a budget warning and a month-end summary. */
object SpendSenseNotifier {

    private const val CHANNEL_ID = "spendsense_alerts"
    private const val BUDGET_NOTIFICATION_ID = 1001
    private const val MONTH_END_NOTIFICATION_ID = 1002

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Budget and month-end alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "A warning near your budget limit and a short summary on the last day of the month."
        }
        manager.createNotificationChannel(channel)
    }

    private fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

    /** Shows one notice. Returns false when the user did not allow notices. */
    private fun show(context: Context, id: Int, title: String, text: String): Boolean {
        if (!canNotify(context)) return false
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_spendsense)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        return runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
            true
        }.getOrDefault(false)
    }

    /** Spending reached 80% of the budget, but is still inside it. */
    fun notifyBudgetWarning(context: Context, spent: Double, budget: Double): Boolean {
        val usedPct = ((spent / budget) * 100).roundToInt().coerceIn(0, 99)
        val left = budget - spent
        return show(
            context = context,
            id = BUDGET_NOTIFICATION_ID,
            title = "You have used $usedPct% of your budget",
            text = "Spent ${formatMoneyWhole(spent)} of ${formatMoneyWhole(budget)} this month. " +
                "${formatMoneyWhole(left)} left."
        )
    }

    /** Spending is over the monthly budget. */
    fun notifyBudgetExceeded(context: Context, spent: Double, budget: Double): Boolean = show(
        context = context,
        id = BUDGET_NOTIFICATION_ID,
        title = "You are over your budget",
        text = "Spent ${formatMoneyWhole(spent)} of ${formatMoneyWhole(budget)} this month. " +
            "That is ${formatMoneyWhole(spent - budget)} over."
    )

    /** Short summary on the last day of the month. */
    fun notifyMonthEnd(context: Context, month: YearMonth, spent: Double, forecast: Double?): Boolean {
        val monthName = month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
        val text = if (forecast != null && forecast > 0.0) {
            "You spent ${formatMoneyWhole(spent)} this month. " +
                "Next month's forecast is about ${formatMoneyWhole(forecast)}."
        } else {
            "You spent ${formatMoneyWhole(spent)} this month. Open SpendSense to see what comes next."
        }
        return show(
            context = context,
            id = MONTH_END_NOTIFICATION_ID,
            title = "$monthName ends today",
            text = text
        )
    }
}
