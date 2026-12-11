package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.LedgerTransactionEntity
import com.example.data.local.PaymentMode
import com.example.data.local.TransactionType
import com.example.data.model.CustomerSummary
import com.example.ui.theme.LocalLedgerColors
import com.example.util.FormatUtils
import com.example.util.ParsedUpiQr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpiPaymentLogSheet(
    parsedQr: ParsedUpiQr,
    customers: List<CustomerSummary>,
    onDismiss: () -> Unit,
    onConfirmLogPayment: (LedgerTransactionEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ledgerColors = LocalLedgerColors.current

    // Try auto-matching customer by payeeName if present
    val autoMatched = remember(parsedQr, customers) {
        if (parsedQr.payeeName.isBlank()) null
        else customers.firstOrNull {
            it.customer.name.contains(parsedQr.payeeName, ignoreCase = true) ||
                parsedQr.payeeName.contains(it.customer.name, ignoreCase = true)
        }
    }

    var selectedCustomer by remember { mutableStateOf(autoMatched) }
    var searchCustomer by remember { mutableStateOf("") }
    var amountText by remember {
        mutableStateOf(
            parsedQr.amount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var receiptRef by remember { mutableStateOf(parsedQr.referenceId) }
    var noteText by remember {
        mutableStateOf(
            buildString {
                if (parsedQr.note.isNotBlank()) append(parsedQr.note)
                if (parsedQr.vpa.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append("UPI: ${parsedQr.vpa}")
                } else if (parsedQr.payeeName.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(parsedQr.payeeName)
                }
                if (isEmpty()) append("UPI QR Payment")
            }
        )
    }

    val filteredList = remember(customers, searchCustomer) {
        val q = searchCustomer.trim().lowercase()
        if (q.isEmpty()) customers
        else customers.filter { c ->
            c.customer.name.lowercase().contains(q) ||
                c.customer.phone.contains(q) ||
                c.stbs.any { it.stbNumber.lowercase().contains(q) || it.viewingCardNumber.lowercase().contains(q) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ledgerColors.creditSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = ledgerColors.credit
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Log Scanned UPI Payment",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = parsedQr.vpa.ifBlank { parsedQr.payeeName.ifBlank { parsedQr.rawValue.take(40) } },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Customer picker
            Text(
                text = "Select Customer",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedTextField(
                value = searchCustomer,
                onValueChange = { searchCustomer = it },
                placeholder = { Text("Search customer name, phone or STB...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("upi_customer_search")
            )

            if (filteredList.isEmpty()) {
                Text(
                    text = "No matching customers. Add a customer first from the dashboard.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 156.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredList, key = { it.customer.id }) { summary ->
                        val isSelected = selectedCustomer?.customer?.id == summary.customer.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedCustomer = summary
                                    if (amountText.isBlank() && summary.balance > 0.0) {
                                        val bal = summary.balance
                                        amountText = if (bal % 1.0 == 0.0) bal.toLong().toString() else bal.toString()
                                    }
                                }
                                .testTag("upi_select_customer_${summary.customer.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = summary.customer.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val firstStb = summary.stbs.firstOrNull()?.stbNumber.orEmpty()
                                    Text(
                                        text = listOf(summary.customer.area, if (firstStb.isNotBlank()) "STB: $firstStb" else "")
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • ")
                                            .ifBlank { summary.customer.phone },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (summary.balance > 0.005) {
                                        Text(
                                            text = "${FormatUtils.formatRupees(summary.balance)} Due",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ledgerColors.debit
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("upi_amount_input")
                )
                OutlinedTextField(
                    value = receiptRef,
                    onValueChange = { receiptRef = it },
                    label = { Text("UPI Ref / Receipt") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("upi_ref_input")
                )
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Payment Note") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
            val canSave = selectedCustomer != null && parsedAmount > 0.0

            Button(
                onClick = {
                    val cust = selectedCustomer ?: return@Button
                    val stb = cust.stbs.firstOrNull()
                    onConfirmLogPayment(
                        LedgerTransactionEntity(
                            customerId = cust.customer.id,
                            stbId = stb?.id,
                            stbNumberSnapshot = stb?.stbNumber.orEmpty(),
                            vcNumberSnapshot = stb?.viewingCardNumber.orEmpty(),
                            type = TransactionType.PAYMENT,
                            amount = parsedAmount,
                            paymentMode = PaymentMode.UPI,
                            billingMonth = FormatUtils.currentBillingMonthKey(),
                            receiptNumber = receiptRef.trim(),
                            note = noteText.trim(),
                            transactionDate = System.currentTimeMillis()
                        )
                    )
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = ledgerColors.credit),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_upi_payment_button")
            ) {
                Text(
                    text = if (parsedAmount > 0.0) "Record UPI Payment ${FormatUtils.formatRupees(parsedAmount)}" else "Record UPI Payment",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
