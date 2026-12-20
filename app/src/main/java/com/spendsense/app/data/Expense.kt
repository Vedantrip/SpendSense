package com.spendsense.app.data

import org.json.JSONObject

enum class ExpenseCategory(val label: String, val emoji: String) {
    FOOD("Food & Dining", "🍔"),
    GROCERIES("Groceries", "🛒"),
    TRANSPORT("Transport", "🚌"),
    SHOPPING("Shopping", "🛍️"),
    BILLS("Bills & Rent", "🧾"),
    ENTERTAINMENT("Fun", "🎬"),
    HEALTH("Health", "💊"),
    EDUCATION("Education", "📚"),
    OTHER("Other", "📦");

    companion object {
        fun fromName(name: String?): ExpenseCategory =
            entries.firstOrNull { it.name == name } ?: OTHER
    }
}

enum class PaymentMethod(val label: String, val emoji: String) {
    UPI("UPI", "📲"),
    CASH("Cash", "💵"),
    CARD("Card", "💳");

    companion object {
        fun fromName(name: String?): PaymentMethod =
            entries.firstOrNull { it.name == name } ?: UPI
    }
}

data class Expense(
    val id: String,
    val amount: Double,
    val category: ExpenseCategory,
    val note: String,
    val timestamp: Long,
    val method: PaymentMethod,
    val recurring: Boolean = false,
    val recurringParentId: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("amount", amount)
        put("category", category.name)
        put("note", note)
        put("timestamp", timestamp)
        put("method", method.name)
        put("recurring", recurring)
        put("recurringParentId", recurringParentId ?: JSONObject.NULL)
    }

    companion object {
        fun fromJson(json: JSONObject): Expense = Expense(
            id = json.optString("id"),
            amount = json.optDouble("amount", 0.0),
            category = ExpenseCategory.fromName(json.optString("category")),
            note = json.optString("note"),
            timestamp = json.optLong("timestamp"),
            method = PaymentMethod.fromName(json.optString("method")),
            recurring = json.optBoolean("recurring", false),
            recurringParentId = if (json.isNull("recurringParentId")) null else json.optString("recurringParentId")
        )
    }
}
