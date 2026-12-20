package com.spendsense.app.data

import org.json.JSONObject
import java.net.URLEncoder

/**
 * The money details the user fills in once: name, UPI ID and bank account.
 * They stay on the phone and are only shown in the Wallet tab.
 */
data class WalletProfile(
    val holderName: String = "",
    val upiId: String = "",
    val bankName: String = "",
    val accountNumber: String = "",
    val ifsc: String = ""
) {
    /** UPI payment link that the QR code holds. Empty when there is no UPI ID. */
    fun upiLink(): String {
        val id = upiId.trim()
        if (id.isEmpty()) return ""
        val name = holderName.trim().ifEmpty { "SpendSense" }
        val encodedName = URLEncoder.encode(name, "UTF-8").replace("+", "%20")
        return "upi://pay?pa=$id&pn=$encodedName&cu=INR"
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("holderName", holderName)
        put("upiId", upiId)
        put("bankName", bankName)
        put("accountNumber", accountNumber)
        put("ifsc", ifsc)
    }

    companion object {
        fun fromJson(json: JSONObject): WalletProfile = WalletProfile(
            holderName = json.optString("holderName"),
            upiId = json.optString("upiId"),
            bankName = json.optString("bankName"),
            accountNumber = json.optString("accountNumber"),
            ifsc = json.optString("ifsc")
        )
    }
}

/** One payment that someone sent to the user, kept in a small log. */
data class ReceivedPayment(
    val id: String,
    val amount: Double,
    val from: String,
    val note: String,
    val timestamp: Long
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("amount", amount)
        put("from", from)
        put("note", note)
        put("timestamp", timestamp)
    }

    companion object {
        fun fromJson(json: JSONObject): ReceivedPayment = ReceivedPayment(
            id = json.optString("id"),
            amount = json.optDouble("amount", 0.0),
            from = json.optString("from"),
            note = json.optString("note"),
            timestamp = json.optLong("timestamp")
        )
    }
}

/** Shows a number in groups of four, for example "5271 0423 8891". */
fun groupedDigits(value: String): String {
    val clean = value.filter { it.isLetterOrDigit() }
    if (clean.isEmpty()) return ""
    return clean.chunked(4).joinToString(" ")
}

/** Hides all but the last four characters, for example "•••• •••• 8891". */
fun maskedDigits(value: String): String {
    val clean = value.filter { it.isLetterOrDigit() }
    if (clean.isEmpty()) return ""
    val last = clean.takeLast(4)
    val hiddenGroups = (clean.length - last.length + 3) / 4
    return (List(hiddenGroups) { "••••" } + last).joinToString(" ")
}
