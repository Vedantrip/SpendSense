package com.spendsense.app.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.spendsense.app.data.Expense
import com.spendsense.app.data.ExpenseCategory
import com.spendsense.app.data.PaymentMethod
import com.spendsense.app.util.ParsedExpense
import com.spendsense.app.util.formatShortDate
import com.spendsense.app.util.guessCategory
import com.spendsense.app.util.millisToLocalDate
import kotlinx.coroutines.delay
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseSheet(
    existing: Expense? = null,
    draft: ParsedExpense? = null,
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        AddExpenseForm(existing = existing, draft = draft, onDismiss = onDismiss, onSave = onSave)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddExpenseForm(
    existing: Expense?,
    draft: ParsedExpense?,
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit
) {
    val today = remember { LocalDate.now() }
    var amountText by rememberSaveable {
        mutableStateOf(
            existing?.let { BigDecimal.valueOf(it.amount).stripTrailingZeros().toPlainString() }
                ?: draft?.amount?.let { BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() }
                ?: ""
        )
    }
    var category by rememberSaveable {
        mutableStateOf<ExpenseCategory?>(existing?.category ?: draft?.category)
    }
    // True after the user picks a category. Until then, the note can pick one.
    var categoryPicked by rememberSaveable {
        mutableStateOf(existing != null || draft?.category != null)
    }
    var note by rememberSaveable { mutableStateOf(existing?.note ?: draft?.note ?: "") }
    var dateEpochDay by rememberSaveable {
        mutableLongStateOf(
            existing?.let { millisToLocalDate(it.timestamp).toEpochDay() }
                ?: draft?.date?.toEpochDay()
                ?: today.toEpochDay()
        )
    }
    var method by rememberSaveable { mutableStateOf(existing?.method ?: PaymentMethod.UPI) }
    // A copy made by a repeating expense starts as a normal expense.
    // Turn the switch on to make it its own repeating expense.
    var recurring by rememberSaveable {
        mutableStateOf(existing != null && existing.recurring && existing.recurringParentId == null)
    }
    val isEdit = existing != null

    val date = LocalDate.ofEpochDay(dateEpochDay)
    val amount = amountText.toDoubleOrNull()
    val canSave = amount != null && amount > 0.0 && category != null

    val focusRequester = remember { FocusRequester() }
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()

    fun openDatePicker() {
        val picker = DatePickerDialog(
            context,
            { _, year, month, day ->
                dateEpochDay = LocalDate.of(year, month + 1, day).toEpochDay()
            },
            date.year,
            date.monthValue - 1,
            date.dayOfMonth
        )
        picker.datePicker.maxDate = System.currentTimeMillis()
        picker.show()
    }

    LaunchedEffect(Unit) {
        // When editing, the user already knows the form. Do not pop the keyboard.
        if (!isEdit) {
            delay(350)
            runCatching { focusRequester.requestFocus() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isEdit) "Edit expense" else "Add expense",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = amountText,
            onValueChange = { value -> amountText = value.filter { it.isDigit() || it == '.' }.take(9) },
            label = { Text("Amount") },
            prefix = { Text("₹ ", style = MaterialTheme.typography.titleLarge) },
            textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
        )

        Text("Category", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpenseCategory.entries.forEach { option ->
                FilterChip(
                    selected = category == option,
                    onClick = {
                        category = option
                        categoryPicked = true
                    },
                    label = { Text("${option.emoji} ${option.label}") }
                )
            }
        }
        if (!categoryPicked && category != null) {
            Text(
                text = "Category picked from the note. Tap another one to change it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OutlinedTextField(
            value = note,
            onValueChange = { value ->
                note = value.take(60)
                // Guess the category from the note until the user picks one.
                if (!categoryPicked) category = guessCategory(note)
            },
            label = { Text("Note (optional)") },
            placeholder = { Text("e.g. Lunch with team") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("When", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val yesterday = today.minusDays(1)
            FilterChip(
                selected = date == today,
                onClick = { dateEpochDay = today.toEpochDay() },
                label = { Text("Today") }
            )
            FilterChip(
                selected = date == yesterday,
                onClick = { dateEpochDay = yesterday.toEpochDay() },
                label = { Text("Yesterday") }
            )
            val otherDay = date != today && date != yesterday
            FilterChip(
                selected = otherDay,
                onClick = { openDatePicker() },
                label = { Text(if (otherDay) "📅 ${formatShortDate(date)}" else "📅 Pick date") }
            )
        }

        Text("Paid with", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PaymentMethod.entries.forEach { option ->
                FilterChip(
                    selected = method == option,
                    onClick = { method = option },
                    label = { Text("${option.emoji} ${option.label}") }
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("Repeat every month", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = "SpendSense adds a copy on this day each month.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = recurring, onCheckedChange = { recurring = it })
        }

        Button(
            onClick = {
                val chosenCategory = category ?: return@Button
                val value = amount ?: return@Button
                val originalDate = existing?.let { millisToLocalDate(it.timestamp) }
                val timestamp = when {
                    existing != null && date == originalDate -> existing.timestamp
                    date == today -> System.currentTimeMillis()
                    else -> date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
                }
                val parentId = existing?.recurringParentId
                onSave(
                    Expense(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        amount = value,
                        category = chosenCategory,
                        note = note.trim(),
                        timestamp = timestamp,
                        method = method,
                        recurring = recurring,
                        // Turning repeat on for a monthly copy makes it a new repeating expense.
                        recurringParentId = if (recurring && parentId != null) null else parentId
                    )
                )
                onDismiss()
            },
            enabled = canSave,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text(
                text = if (isEdit) "Save changes" else "Save expense",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (category == null) {
            Text(
                text = "Pick a category to save.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
