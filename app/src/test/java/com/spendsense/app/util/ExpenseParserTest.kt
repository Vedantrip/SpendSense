package com.spendsense.app.util

import com.spendsense.app.data.ExpenseCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ExpenseParserTest {

    @Test
    fun guessesCategoryFromCommonWords() {
        assertEquals(ExpenseCategory.FOOD, guessCategory("Lunch at Swiggy"))
        assertEquals(ExpenseCategory.GROCERIES, guessCategory("Milk and vegetables from Dmart"))
        assertEquals(ExpenseCategory.TRANSPORT, guessCategory("Petrol full tank"))
        assertEquals(ExpenseCategory.SHOPPING, guessCategory("Shoes from Myntra"))
        assertEquals(ExpenseCategory.BILLS, guessCategory("Electricity bill"))
        assertEquals(ExpenseCategory.HEALTH, guessCategory("Medicine from Apollo pharmacy"))
        assertEquals(ExpenseCategory.ENTERTAINMENT, guessCategory("Movie tickets"))
    }

    @Test
    fun guessIsNullWhenNothingMatches() {
        assertNull(guessCategory(""))
        assertNull(guessCategory("hello world"))
    }

    @Test
    fun readsBankMessage() {
        val parsed = parseSharedText(
            "Your a/c XX1234 debited by Rs. 450.00 to Swiggy on 12-12-2026",
            today = LocalDate.of(2026, 12, 15)
        )
        assertEquals(450.0, parsed.amount!!, 0.001)
        assertEquals(ExpenseCategory.FOOD, parsed.category)
        assertEquals(LocalDate.of(2026, 12, 12), parsed.date)
        assertEquals(true, parsed.note.isNotBlank())
    }

    @Test
    fun readsAmountWithRupeeSignAndNamedDate() {
        val parsed = parseSharedText(
            "Paid ₹1,250 to Amazon on 5 Dec 2026",
            today = LocalDate.of(2026, 12, 15)
        )
        assertEquals(1250.0, parsed.amount!!, 0.001)
        assertEquals(ExpenseCategory.SHOPPING, parsed.category)
        assertEquals(LocalDate.of(2026, 12, 5), parsed.date)
    }

    @Test
    fun readsShortNoteWithPlainNumber() {
        val parsed = parseSharedText("chai 20", today = LocalDate.of(2026, 12, 15))
        assertEquals(20.0, parsed.amount!!, 0.001)
        assertEquals("chai", parsed.note)
        assertEquals(ExpenseCategory.FOOD, parsed.category)
        assertNull(parsed.date)
    }

    @Test
    fun ignoresFutureDate() {
        val parsed = parseSharedText(
            "Rs 100 on 25-12-2026",
            today = LocalDate.of(2026, 12, 15)
        )
        assertEquals(100.0, parsed.amount!!, 0.001)
        assertNull(parsed.date)
    }
}
