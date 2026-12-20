package com.spendsense.app.util

import com.spendsense.app.data.ExpenseCategory
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What SpendSense could read from text shared by another app. */
data class ParsedExpense(
    val amount: Double?,
    val note: String,
    val category: ExpenseCategory?,
    val date: LocalDate?
)

private val amountWithCurrency = Regex("""(?i)(?:₹|rs\.?|inr)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")
private val amountAfterKeyword = Regex(
    """(?i)\b(?:debited|credited|paid|spent|sent|received|withdrawn|transferred|amount|txn|transaction)\b[^0-9]{0,25}([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
)
private val anyAmount = Regex("""\b([0-9][0-9,]*(?:\.[0-9]{1,2})?)\b""")
private val numericDate = Regex("""\b(\d{1,2})[/-](\d{1,2})[/-](\d{4}|\d{2})\b""")
private val namedDate = Regex("""\b(\d{1,2})[\s/-]([A-Za-z]{3,9})[\s/-](\d{4})\b""")
private val paidTo = Regex(
    """(?i)\b(?:paid to|sent to|payment to|towards|to)\s+([A-Za-z][A-Za-z0-9&._-]*(?:\s+[A-Za-z][A-Za-z0-9&._-]*){0,2})"""
)
private val spaces = Regex("""\s+""")

/**
 * Reads an amount, a date, a note and a likely category from text someone
 * shared to SpendSense (a payment message, a bank SMS, a short note).
 * Every value can still be changed in the Add form before saving.
 */
fun parseSharedText(text: String, today: LocalDate = LocalDate.now()): ParsedExpense {
    val cleaned = text.replace(spaces, " ").trim()
    val dateMatch = findDate(cleaned, today)
    val textWithoutDate = if (dateMatch != null) cleaned.replace(dateMatch.value, " ") else cleaned
    val amountMatch = findAmount(textWithoutDate)
    val note = buildNote(textWithoutDate, amountMatch?.value)
    return ParsedExpense(
        amount = amountMatch?.let { valueOf(it) },
        note = note,
        category = guessCategory(cleaned),
        date = dateMatch?.let { parseDate(it, today) }
    )
}

private fun valueOf(match: MatchResult): Double? {
    val value = match.groupValues[1].replace(",", "").toDoubleOrNull()
    return value?.takeIf { it > 0.0 && it < 10_000_000.0 }
}

private fun findAmount(text: String): MatchResult? {
    for (regex in listOf(amountWithCurrency, amountAfterKeyword)) {
        regex.findAll(text).forEach { match ->
            if (valueOf(match) != null) return match
        }
    }
    // No currency sign or payment word: take the largest plain number in the text.
    return anyAmount.findAll(text)
        .filter { valueOf(it) != null }
        .maxByOrNull { valueOf(it) ?: 0.0 }
}

private fun findDate(text: String, today: LocalDate): MatchResult? {
    for (regex in listOf(numericDate, namedDate)) {
        regex.findAll(text).forEach { match ->
            if (parseDate(match, today) != null) return match
        }
    }
    return null
}

private fun parseDate(match: MatchResult, today: LocalDate): LocalDate? {
    val date = runCatching {
        if (match.groupValues[2].all { it.isDigit() }) {
            val day = match.groupValues[1].toInt()
            val month = match.groupValues[2].toInt()
            val yearText = match.groupValues[3]
            val year = if (yearText.length == 2) 2000 + yearText.toInt() else yearText.toInt()
            LocalDate.of(year, month, day)
        } else {
            val day = match.groupValues[1].toInt()
            val monthWord = match.groupValues[2].lowercase(Locale.ENGLISH)
                .replaceFirstChar { it.uppercase() }
            val year = match.groupValues[3].toInt()
            LocalDate.parse("$day $monthWord $year", DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
        }
    }.getOrNull() ?: return null
    // Only dates from the last year and not in the future make sense for an expense.
    return date.takeIf { !it.isAfter(today) && !it.isBefore(today.minusYears(1)) }
}

private fun buildNote(text: String, amountToken: String?): String {
    val base = if (text.length <= 80) {
        val withoutAmount = if (amountToken != null) text.replace(amountToken, " ") else text
        withoutAmount.replace(spaces, " ").trim(' ', '-', '–', ',', '.', ';', ':', '|', '@', '*')
    } else {
        paidTo.find(text)?.groupValues?.get(1)?.trim() ?: text.take(60).trim()
    }
    return base.take(60).trim()
}

private val categoryPatterns: List<Pair<ExpenseCategory, List<Regex>>> = mapOf(
    ExpenseCategory.FOOD to listOf(
        "swiggy", "zomato", "restaurant", "cafe", "coffee", "tea", "chai", "lunch", "dinner",
        "breakfast", "snack", "food", "pizza", "burger", "domino", "kfc", "mcdonald", "bakery",
        "dining", "eat", "hotel"
    ),
    ExpenseCategory.GROCERIES to listOf(
        "grocery", "groceries", "supermarket", "dmart", "bigbasket", "blinkit", "zepto", "instamart",
        "vegetable", "sabzi", "milk", "kirana", "provision", "ration"
    ),
    ExpenseCategory.TRANSPORT to listOf(
        "uber", "ola", "auto", "rickshaw", "petrol", "diesel", "fuel", "cng", "metro", "bus",
        "train", "irctc", "cab", "taxi", "parking", "toll", "rapido", "flight", "indigo", "redbus", "travel"
    ),
    ExpenseCategory.SHOPPING to listOf(
        "amazon", "flipkart", "myntra", "ajio", "meesho", "clothes", "shirt", "shoes", "shopping",
        "mall", "nykaa", "decathlon", "dress", "jeans"
    ),
    ExpenseCategory.BILLS to listOf(
        "electricity", "bill", "recharge", "jio", "airtel", "vodafone", "broadband", "wifi", "rent",
        "emi", "insurance", "gas", "water", "postpaid", "maintenance", "dth", "tata sky", "subscription"
    ),
    ExpenseCategory.ENTERTAINMENT to listOf(
        "movie", "cinema", "pvr", "inox", "netflix", "spotify", "prime", "hotstar", "game", "gaming",
        "concert", "party", "bar", "pub", "club"
    ),
    ExpenseCategory.HEALTH to listOf(
        "pharmacy", "medical", "medicine", "doctor", "hospital", "clinic", "lab", "chemist", "apollo",
        "pharma", "dentist", "gym", "health", "tablet", "checkup"
    ),
    ExpenseCategory.EDUCATION to listOf(
        "school", "college", "fee", "fees", "course", "book", "books", "udemy", "coursera", "tuition",
        "exam", "class", "stationery"
    ),
    ExpenseCategory.OTHER to listOf("gift", "donation")
).map { (category, words) ->
    category to words.map { word ->
        Regex("""(?i)(?<![a-z])${Regex.escape(word)}s?(?![a-z])""")
    }
}

/** Guesses a category from words in a note, like "swiggy" or "petrol". Null when nothing matches. */
fun guessCategory(text: String): ExpenseCategory? {
    if (text.isBlank()) return null
    var best: ExpenseCategory? = null
    var bestScore = 0
    categoryPatterns.forEach { (category, patterns) ->
        val score = patterns.count { it.containsMatchIn(text) }
        if (score > bestScore) {
            best = category
            bestScore = score
        }
    }
    return best
}
