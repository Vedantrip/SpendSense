package com.spendsense.app.util

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

private val indianLocale: Locale = Locale.Builder().setLanguage("en").setRegion("IN").build()

/** Formats an amount as Indian rupees, for example "₹1,250" or "₹99.50". */
fun formatMoney(amount: Double): String {
    val rounded = (amount * 100).roundToLong() / 100.0
    val whole = rounded % 1.0 == 0.0
    val formatter = NumberFormat.getNumberInstance(indianLocale)
    formatter.minimumFractionDigits = if (whole) 0 else 2
    formatter.maximumFractionDigits = if (whole) 0 else 2
    val sign = if (rounded < 0) "−" else ""
    return "$sign₹${formatter.format(abs(rounded))}"
}

/** Formats an amount in whole rupees, for estimates and forecasts. */
fun formatMoneyWhole(amount: Double): String {
    val rounded = amount.roundToLong()
    val sign = if (rounded < 0) "−" else ""
    val formatter = NumberFormat.getIntegerInstance(indianLocale)
    return "$sign₹${formatter.format(abs(rounded))}"
}

/** Formats a fraction (0.0 to 1.0) as a whole percentage. */
fun formatPercent(fraction: Double): String = "${(fraction * 100).roundToLong()}%"
