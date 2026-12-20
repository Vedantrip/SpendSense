package com.spendsense.app.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spendsense.app.data.Expense
import com.spendsense.app.data.ExpenseCategory
import com.spendsense.app.util.expensesToCsv
import com.spendsense.app.util.formatDayWithWeekday
import com.spendsense.app.util.formatMoney
import com.spendsense.app.util.formatMoneyWhole
import com.spendsense.app.util.millisToLocalDate
import java.time.LocalDate

@Composable
fun HistoryScreen(
    expenses: List<Expense>,
    categoryFilter: ExpenseCategory?,
    onCategoryFilterChange: (ExpenseCategory?) -> Unit,
    onEdit: (Expense) -> Unit,
    onDelete: (Expense) -> Unit,
    buildBackup: () -> String,
    onRestoreBackup: (String) -> Boolean
) {
    var pendingDelete by remember { mutableStateOf<Expense?>(null) }
    var pendingRestore by remember { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val today = LocalDate.now()
    val context = LocalContext.current

    // Saves all data as one JSON backup file in the place the user picks.
    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val saved = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(buildBackup().toByteArray(Charsets.UTF_8))
            } ?: error("Cannot open the file")
        }.isSuccess
        Toast.makeText(
            context,
            if (saved) "Backup saved" else "Could not save the backup",
            Toast.LENGTH_SHORT
        ).show()
    }

    // Reads a backup file, then asks before it replaces the current data.
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readBytes()
                if (bytes.size > 5 * 1024 * 1024) error("File too large")
                String(bytes, Charsets.UTF_8)
            } ?: error("Cannot open the file")
        }.getOrNull()
        if (text == null) {
            Toast.makeText(context, "Could not read this file", Toast.LENGTH_SHORT).show()
        } else {
            pendingRestore = text
        }
    }

    // Opens the phone's "Save as" screen, so the user picks where the CSV file goes.
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val saved = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(expensesToCsv(expenses).toByteArray(Charsets.UTF_8))
            } ?: error("Cannot open the file")
        }.isSuccess
        Toast.makeText(
            context,
            if (saved) "CSV file saved" else "Could not save the CSV file",
            Toast.LENGTH_SHORT
        ).show()
    }

    val filtered = remember(expenses, query, categoryFilter) {
        val q = query.trim()
        // Search amounts without commas or the rupee sign, so "1250" finds "₹1,250".
        val amountQuery = q.replace("₹", "").replace(",", "").trim()
        expenses.filter { e ->
            (categoryFilter == null || e.category == categoryFilter) &&
                (
                    q.isEmpty() ||
                        e.note.contains(q, ignoreCase = true) ||
                        e.category.label.contains(q, ignoreCase = true) ||
                        e.method.label.contains(q, ignoreCase = true) ||
                        (amountQuery.isNotEmpty() &&
                            formatMoney(e.amount).replace(",", "").contains(amountQuery))
                    )
        }
    }
    val isFiltering = query.isNotBlank() || categoryFilter != null
    val shownTotal = remember(filtered) { filtered.sumOf { it.amount } }
    val categoriesInUse = remember(expenses) {
        ExpenseCategory.entries.filter { option -> expenses.any { it.category == option } }
    }
    val grouped = remember(filtered) {
        filtered
            .sortedByDescending { it.timestamp }
            .groupBy { millisToLocalDate(it.timestamp) }
            .toList()
    }

    if (expenses.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyState(
                emoji = "🧾",
                title = "No expenses yet",
                message = "Every payment you log shows up here, grouped by day. Use the Add expense button to start."
            )
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "History",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isFiltering) {
                                "${filtered.size} of ${expenses.size} payments · ${formatMoneyWhole(shownTotal)}"
                            } else {
                                "${expenses.size} payment${if (expenses.size == 1) "" else "s"} · " +
                                    "${formatMoneyWhole(shownTotal)} in total"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = {
                            exportLauncher.launch("spendsense-expenses-$today.csv")
                        }
                    ) {
                        Text("Export CSV")
                    }
                    TextButton(
                        onClick = {
                            backupLauncher.launch("spendsense-backup-$today.json")
                        }
                    ) {
                        Text("Backup")
                    }
                    TextButton(
                        onClick = { restoreLauncher.launch(arrayOf("*/*")) }
                    ) {
                        Text("Restore")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search amount, note or category") },
                    leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(imageVector = Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (categoriesInUse.size > 1) {
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = categoryFilter == null,
                            onClick = { onCategoryFilterChange(null) },
                            label = { Text("All") }
                        )
                        categoriesInUse.forEach { option ->
                            FilterChip(
                                selected = categoryFilter == option,
                                onClick = {
                                    onCategoryFilterChange(if (categoryFilter == option) null else option)
                                },
                                label = { Text("${option.emoji} ${option.label}") }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        emoji = "🔍",
                        title = "No matches",
                        message = "No expense matches your search or category. Try a different word or clear the filter.",
                        actionLabel = "Clear search and filters",
                        onAction = {
                            query = ""
                            onCategoryFilterChange(null)
                        }
                    )
                }
            }

            items(grouped, key = { it.first.toEpochDay() }) { (date, list) ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp)
                        ) {
                            Text(
                                text = dayHeading(date, today),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = formatMoney(list.sumOf { it.amount }),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        list.forEach { expense ->
                            ExpenseRow(
                                expense = expense,
                                onClickEdit = { onEdit(expense) },
                                onClickDelete = { pendingDelete = expense }
                            )
                        }
                    }
                }
            }
        }
    }

    val restoreText = pendingRestore
    if (restoreText != null) {
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Restore this backup?") },
            text = {
                Text("All current expenses and the budget will be replaced by the backup. A safety copy of your current data is saved on this phone first.")
            },
            confirmButton = {
                TextButton(onClick = {
                    val restored = onRestoreBackup(restoreText)
                    pendingRestore = null
                    Toast.makeText(
                        context,
                        if (restored) "Backup restored" else "This file is not a SpendSense backup",
                        Toast.LENGTH_SHORT
                    ).show()
                }) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) { Text("Cancel") }
            }
        )
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete this expense?") },
            text = {
                Text(
                    buildString {
                        append(formatMoney(toDelete.amount))
                        append(" · ")
                        append(toDelete.category.label)
                        if (toDelete.note.isNotBlank()) append(" · ").append(toDelete.note)
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(toDelete)
                    pendingDelete = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

private fun dayHeading(date: LocalDate, today: LocalDate): String {
    val base = formatDayWithWeekday(date)
    return when (date) {
        today -> "Today · $base"
        today.minusDays(1) -> "Yesterday · $base"
        else -> base
    }
}
