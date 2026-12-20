package com.spendsense.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spendsense.app.data.ReceivedPayment
import com.spendsense.app.data.WalletProfile
import com.spendsense.app.data.groupedDigits
import com.spendsense.app.data.maskedDigits
import com.spendsense.app.util.formatMoney
import com.spendsense.app.util.formatMoneyWhole
import com.spendsense.app.util.formatShortDate
import com.spendsense.app.util.millisToLocalDate
import com.spendsense.app.util.qrBitmap
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

private val White = Color.White

/** Wallet tab: debit card, UPI QR code, bank details and money received. */
@Composable
fun WalletScreen(
    wallet: WalletProfile,
    received: List<ReceivedPayment>,
    today: LocalDate,
    onSaveWallet: (WalletProfile) -> Unit,
    onRecordReceived: (ReceivedPayment) -> Unit,
    onDeleteReceived: (String) -> Unit
) {
    var showEditDetails by rememberSaveable { mutableStateOf(false) }
    var showRecord by rememberSaveable { mutableStateOf(false) }

    val thisMonth = remember(today) { YearMonth.from(today) }
    val receivedThisMonth = remember(received, thisMonth) {
        received.filter { YearMonth.from(millisToLocalDate(it.timestamp)) == thisMonth }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column {
                Text(
                    text = "Wallet",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Your card, your QR code and your bank details. All on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item { DebitCard(profile = wallet) }

        item { GetPaidCard(profile = wallet, onAddDetails = { showEditDetails = true }) }

        item { BankDetailsCard(profile = wallet, onEdit = { showEditDetails = true }) }

        item {
            SectionTitle(
                title = "Money received",
                actionLabel = "Record",
                onAction = { showRecord = true }
            )
        }

        if (received.isEmpty()) {
            item {
                EmptyState(
                    emoji = "💰",
                    title = "Nothing received yet",
                    message = "When someone sends you money, record it here. It stays separate from your spending.",
                    actionLabel = "Record money",
                    onAction = { showRecord = true }
                )
            }
        } else {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = "Received in ${thisMonth.month.name.lowercase().replaceFirstChar { it.uppercase() }}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                        )
                        Text(
                            text = formatMoney(receivedThisMonth.sumOf { it.amount }),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = "${receivedThisMonth.size} payment${if (receivedThisMonth.size == 1) "" else "s"} · " +
                                "${formatMoneyWhole(received.sumOf { it.amount })} in total",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        received.forEach { payment ->
                            ReceivedRow(
                                payment = payment,
                                onDelete = { onDeleteReceived(payment.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditDetails) {
        EditWalletDialog(
            profile = wallet,
            onDismiss = { showEditDetails = false },
            onSave = { updated ->
                onSaveWallet(updated)
                showEditDetails = false
            }
        )
    }

    if (showRecord) {
        RecordReceivedDialog(
            onDismiss = { showRecord = false },
            onSave = { amount, from, note ->
                onRecordReceived(
                    ReceivedPayment(
                        id = UUID.randomUUID().toString(),
                        amount = amount,
                        from = from.trim(),
                        note = note.trim(),
                        timestamp = System.currentTimeMillis()
                    )
                )
                showRecord = false
            }
        )
    }
}

/**
 * A debit card that shows the user's name and account number.
 * A light band moves over the card, and the number stays hidden until "Show" is tapped.
 */
@Composable
private fun DebitCard(profile: WalletProfile) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    val hasNumber = profile.accountNumber.isNotBlank()

    val shine by rememberInfiniteTransition(label = "cardShine").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shine"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.586f)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF10412F), Color(0xFF1E6B52), Color(0xFF123B48))
                )
            )
    ) {
        // Soft circles behind the text, so the card does not look flat.
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                color = White.copy(alpha = 0.06f),
                radius = size.width * 0.42f,
                center = Offset(size.width * 0.92f, size.height * 0.1f)
            )
            drawCircle(
                color = White.copy(alpha = 0.05f),
                radius = size.width * 0.3f,
                center = Offset(size.width * 0.1f, size.height * 1.05f)
            )
        }

        // The band of light that moves across the card.
        Canvas(Modifier.matchParentSize()) {
            val width = size.width
            val x = shine * (width * 1.8f) - width * 0.4f
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, White.copy(alpha = 0.20f), Color.Transparent),
                    start = Offset(x - width * 0.22f, 0f),
                    end = Offset(x + width * 0.22f, size.height)
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "SpendSense",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = White
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = { revealed = !revealed },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = White)
                ) {
                    Text(if (revealed) "Hide" else "Show")
                }
            }

            Spacer(Modifier.height(10.dp))
            // The gold chip of a real card.
            Box(
                modifier = Modifier
                    .size(width = 42.dp, height = 30.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFFF3E0AC), Color(0xFFC8A24F))
                        )
                    )
            )

            Spacer(Modifier.weight(1f))

            Text(
                text = "ACCOUNT NUMBER",
                style = MaterialTheme.typography.labelSmall,
                color = White.copy(alpha = 0.7f),
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(2.dp))
            Crossfade(targetState = revealed && hasNumber, label = "accountNumber") { showFull ->
                Text(
                    text = when {
                        !hasNumber -> "Add your account number"
                        showFull -> groupedDigits(profile.accountNumber)
                        else -> maskedDigits(profile.accountNumber)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = White
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "CARD HOLDER",
                style = MaterialTheme.typography.labelSmall,
                color = White.copy(alpha = 0.7f),
                letterSpacing = 1.sp
            )
            Text(
                text = profile.holderName.ifBlank { "Your name" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GetPaidCard(profile: WalletProfile, onAddDetails: () -> Unit) {
    val link = remember(profile) { profile.upiLink() }
    val qr = remember(link) {
        if (link.isEmpty()) null else qrBitmap(link, 720, android.graphics.Color.BLACK, android.graphics.Color.WHITE)
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    text = "Get paid",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Show this QR code to anyone who wants to send you money.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(14.dp))

            if (qr == null) {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Add your UPI ID to get your QR code",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                Surface(
                    color = White,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    androidx.compose.foundation.Image(
                        bitmap = qr.asImageBitmap(),
                        contentDescription = "UPI QR code to send money to me",
                        modifier = Modifier
                            .padding(12.dp)
                            .size(200.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = if (profile.upiId.isBlank()) "No UPI ID yet" else profile.upiId,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "UPI ID",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (profile.upiId.isBlank()) {
                TextButton(onClick = onAddDetails) { Text("Add UPI ID") }
            }
        }
    }
}

@Composable
private fun BankDetailsCard(profile: WalletProfile, onEdit: () -> Unit) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    val hasDetails = profile.holderName.isNotBlank() || profile.bankName.isNotBlank() ||
        profile.accountNumber.isNotBlank() || profile.ifsc.isNotBlank()

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Bank details",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (profile.accountNumber.isNotBlank()) {
                    TextButton(onClick = { revealed = !revealed }) {
                        Text(if (revealed) "Hide" else "Show")
                    }
                }
                TextButton(onClick = onEdit) { Text("Edit") }
            }

            if (!hasDetails) {
                Text(
                    text = "Add your bank details and account number. They stay on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                DetailRow("Account holder", profile.holderName)
                DetailRow("Bank", profile.bankName)
                DetailRow(
                    label = "Account number",
                    value = when {
                        profile.accountNumber.isBlank() -> ""
                        revealed -> groupedDigits(profile.accountNumber)
                        else -> maskedDigits(profile.accountNumber)
                    }
                )
                DetailRow("IFSC", profile.ifsc)
                DetailRow("UPI ID", profile.upiId)
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    if (value.isBlank()) return
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(130.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ReceivedRow(payment: ReceivedPayment, onDelete: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("💸", fontSize = 18.sp)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = payment.from.ifBlank { "Someone" },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    if (payment.note.isNotBlank()) append(payment.note).append(" · ")
                    append(formatShortDate(millisToLocalDate(payment.timestamp)))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "+${formatMoney(payment.amount)}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = "Delete received payment",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun EditWalletDialog(
    profile: WalletProfile,
    onDismiss: () -> Unit,
    onSave: (WalletProfile) -> Unit
) {
    var name by remember { mutableStateOf(profile.holderName) }
    var upiId by remember { mutableStateOf(profile.upiId) }
    var bankName by remember { mutableStateOf(profile.bankName) }
    var accountNumber by remember { mutableStateOf(profile.accountNumber) }
    var ifsc by remember { mutableStateOf(profile.ifsc) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("My card and bank details") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "These details show on your card and QR code. They stay on this phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Name on card") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it.filter { c -> !c.isWhitespace() }.take(60) },
                    label = { Text("UPI ID") },
                    placeholder = { Text("name@bank") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
                OutlinedTextField(
                    value = bankName,
                    onValueChange = { bankName = it.take(40) },
                    label = { Text("Bank name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { accountNumber = it.filter { c -> c.isLetterOrDigit() }.take(20) },
                    label = { Text("Account number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = ifsc,
                    onValueChange = { ifsc = it.filter { c -> c.isLetterOrDigit() }.uppercase().take(11) },
                    label = { Text("IFSC code") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    WalletProfile(
                        holderName = name,
                        upiId = upiId,
                        bankName = bankName,
                        accountNumber = accountNumber,
                        ifsc = ifsc
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RecordReceivedDialog(
    onDismiss: () -> Unit,
    onSave: (Double, String, String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var from by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val amount = amountText.toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Money received") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { value -> amountText = value.filter { it.isDigit() || it == '.' }.take(9) },
                    label = { Text("Amount") },
                    prefix = { Text("₹ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = from,
                    onValueChange = { from = it.take(40) },
                    label = { Text("From (optional)") },
                    placeholder = { Text("e.g. Rahul") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(60) },
                    label = { Text("Note (optional)") },
                    placeholder = { Text("e.g. Share of dinner") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(amount ?: return@TextButton, from, note) },
                enabled = amount != null && amount > 0.0
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
