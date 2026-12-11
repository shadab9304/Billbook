package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.LedgerTransactionEntity
import com.example.data.local.PaymentMode
import com.example.data.local.ProductServiceEntity
import com.example.data.local.StbConnectionEntity
import com.example.data.local.TransactionType
import com.example.data.model.CustomerSummary
import com.example.ui.theme.LocalLedgerColors
import com.example.util.FormatUtils
import com.example.util.ParsedUpiQr
import com.example.util.UpiQrParser

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorSheet(
    summary: CustomerSummary,
    existingTransaction: LedgerTransactionEntity?,
    initialType: TransactionType,
    initialUpiQr: ParsedUpiQr? = null,
    productsServices: List<ProductServiceEntity> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (LedgerTransactionEntity) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
    onSharePdfReceipt: ((LedgerTransactionEntity) -> Unit)? = null,
    onPrintReceipt: ((LedgerTransactionEntity) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ledgerColors = LocalLedgerColors.current
    val isEditing = existingTransaction != null

    var type by remember { mutableStateOf(existingTransaction?.type ?: initialType) }
    var amountText by remember {
        mutableStateOf(
            when {
                existingTransaction != null -> formatCleanAmountInput(existingTransaction.amount)
                initialUpiQr?.amount != null -> formatCleanAmountInput(initialUpiQr.amount)
                else -> ""
            }
        )
    }
    var paymentMode by remember {
        mutableStateOf(
            when {
                existingTransaction != null -> existingTransaction.paymentMode
                initialUpiQr != null -> PaymentMode.UPI
                initialType == TransactionType.BILL -> PaymentMode.AUTO_BILL
                else -> PaymentMode.CASH
            }
        )
    }
    var selectedStbId by remember {
        mutableStateOf(existingTransaction?.stbId ?: summary.stbs.firstOrNull()?.id)
    }
    var transactionDate by remember {
        mutableLongStateOf(existingTransaction?.transactionDate ?: System.currentTimeMillis())
    }
    var billingMonth by remember {
        mutableStateOf(existingTransaction?.billingMonth ?: FormatUtils.currentBillingMonthKey())
    }
    var receiptNumber by remember {
        mutableStateOf(existingTransaction?.receiptNumber ?: initialUpiQr?.referenceId.orEmpty())
    }
    var note by remember {
        mutableStateOf(
            existingTransaction?.note ?: if (initialUpiQr != null) {
                listOf(
                    initialUpiQr.note,
                    if (initialUpiQr.vpa.isNotBlank()) "UPI: ${initialUpiQr.vpa}" else ""
                ).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "UPI QR Payment" }
            } else {
                ""
            }
        )
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showUpiScanner by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val months = remember { FormatUtils.recentAndUpcomingMonths(countBack = 6, countForward = 2) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEditing) "Edit Ledger Entry" else if (type == TransactionType.PAYMENT) "Record Payment Received" else "Add Bill / Charge",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (type == TransactionType.PAYMENT) {
                    AssistChip(
                        onClick = { showUpiScanner = true },
                        label = { Text("Scan UPI QR") },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.QrCodeScanner,
                                contentDescription = "Scan UPI QR",
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("tx_scan_upi_qr_chip")
                    )
                }
            }

            // Transaction Type Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = type == TransactionType.BILL,
                    onClick = {
                        type = TransactionType.BILL
                        if (paymentMode == PaymentMode.CASH) paymentMode = PaymentMode.AUTO_BILL
                    },
                    label = { Text("Bill / Charge (+ Due)", fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ledgerColors.debit,
                        selectedLabelColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tx_type_bill_chip")
                )
                FilterChip(
                    selected = type == TransactionType.PAYMENT,
                    onClick = {
                        type = TransactionType.PAYMENT
                        if (paymentMode == PaymentMode.AUTO_BILL) paymentMode = PaymentMode.CASH
                    },
                    label = { Text("Payment Got (- Due)", fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ledgerColors.credit,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tx_type_payment_chip")
                )
            }

            // Big Fast Amount Input
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("Amount (₹) *") },
                prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_amount_input")
            )

            // Quick Amount Suggestion Chips (Monthly rent & Current Due)
            val quickAmounts = remember(summary, selectedStbId) {
                val list = mutableListOf<Pair<String, Double>>()
                val selectedStb = summary.stbs.firstOrNull { it.id == selectedStbId }
                if (selectedStb != null && selectedStb.monthlyCharge > 0.0) {
                    list.add("Rent ${FormatUtils.formatRupees(selectedStb.monthlyCharge)}" to selectedStb.monthlyCharge)
                }
                if (summary.totalMonthlyRent > 0.0 && summary.stbs.size > 1) {
                    list.add("All STBs ${FormatUtils.formatRupees(summary.totalMonthlyRent)}" to summary.totalMonthlyRent)
                }
                if (summary.balance > 0.005) {
                    list.add("Full Due ${FormatUtils.formatRupees(summary.balance)}" to summary.balance)
                }
                list.distinctBy { it.second }
            }
            if (quickAmounts.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickAmounts) { (label, value) ->
                        AssistChip(
                            onClick = { amountText = formatCleanAmountInput(value) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Quick Products & Services picker when billing
            if (type == TransactionType.BILL && productsServices.isNotEmpty()) {
                Text(
                    text = "Quick Add Product / Service",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(productsServices, key = { it.id }) { item ->
                        AssistChip(
                            onClick = {
                                amountText = formatCleanAmountInput(item.price)
                                note = "${item.name} (${item.itemType.labelEn})"
                                paymentMode = PaymentMode.OTHER
                            },
                            label = { Text("${item.name} • ${FormatUtils.formatRupees(item.price)}") }
                        )
                    }
                }
            }

            // Linked STB Selector
            if (summary.stbs.isNotEmpty()) {
                Text(
                    text = "Set-Top Box (Optional)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(summary.stbs, key = { it.id }) { stb ->
                        val label = stb.stbNumber.ifBlank { "${stb.providerName} (${stb.packageName})" }
                        FilterChip(
                            selected = selectedStbId == stb.id,
                            onClick = {
                                selectedStbId = if (selectedStbId == stb.id) null else stb.id
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Payment Mode Chips
            Text(
                text = "Payment Mode",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val availableModes = if (type == TransactionType.PAYMENT) {
                listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.BANK_TRANSFER, PaymentMode.OTHER)
            } else {
                listOf(PaymentMode.AUTO_BILL, PaymentMode.OTHER)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableModes) { mode ->
                    FilterChip(
                        selected = paymentMode == mode,
                        onClick = { paymentMode = mode },
                        label = { Text(mode.labelEn) },
                        modifier = Modifier.testTag("tx_mode_${mode.name.lowercase()}")
                    )
                }
            }

            // Date & Billing Month
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("tx_date_button")
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(FormatUtils.formatDate(transactionDate))
                }
                OutlinedTextField(
                    value = receiptNumber,
                    onValueChange = { receiptNumber = it },
                    label = { Text("Receipt / Ref #") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // Billing Month chips
            Text(
                text = "Billing Month",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = billingMonth.isBlank(),
                        onClick = { billingMonth = "" },
                        label = { Text("None") }
                    )
                }
                items(months) { (key, display) ->
                    FilterChip(
                        selected = billingMonth == key,
                        onClick = { billingMonth = key },
                        label = { Text(display) }
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note / Remarks") },
                placeholder = { Text("e.g., Dec cable rent, UPI paid by son...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_note_input")
            )

            // Receipt PDF & Print Bar for Existing Transactions
            if (isEditing && existingTransaction != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onSharePdfReceipt != null) {
                            OutlinedButton(
                                onClick = { onSharePdfReceipt(existingTransaction) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tx_share_pdf_button")
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("PDF Receipt")
                            }
                        }
                        if (onPrintReceipt != null) {
                            OutlinedButton(
                                onClick = { onPrintReceipt(existingTransaction) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tx_print_pdf_button")
                            ) {
                                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Print")
                            }
                        }
                    }
                }
            }

            // Primary Save / Delete Actions
            val amountVal = amountText.toDoubleOrNull() ?: 0.0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isEditing && existingTransaction != null && onDelete != null) {
                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ledgerColors.debit),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("tx_delete_button")
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete entry")
                    }
                }
                Button(
                    onClick = {
                        if (amountVal <= 0.0) return@Button
                        val matchedStb: StbConnectionEntity? = summary.stbs.firstOrNull { it.id == selectedStbId }
                        val entity = LedgerTransactionEntity(
                            id = existingTransaction?.id ?: 0L,
                            customerId = summary.customer.id,
                            stbId = matchedStb?.id,
                            stbNumberSnapshot = matchedStb?.stbNumber ?: existingTransaction?.stbNumberSnapshot.orEmpty(),
                            vcNumberSnapshot = matchedStb?.viewingCardNumber ?: existingTransaction?.vcNumberSnapshot.orEmpty(),
                            type = type,
                            amount = amountVal,
                            paymentMode = paymentMode,
                            billingMonth = billingMonth,
                            receiptNumber = receiptNumber.trim(),
                            note = note.trim(),
                            transactionDate = transactionDate,
                            createdAt = existingTransaction?.createdAt ?: System.currentTimeMillis()
                        )
                        onSave(entity)
                    },
                    enabled = amountVal > 0.0,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (type == TransactionType.PAYMENT) ledgerColors.credit else ledgerColors.debit
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("tx_save_button")
                ) {
                    Text(
                        text = if (isEditing) "Update Entry" else if (type == TransactionType.PAYMENT) "Save Payment" else "Save Bill",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = transactionDate)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { transactionDate = it }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showUpiScanner) {
        BarcodeQrScannerDialog(
            mode = ScanTargetMode.UPI_PAYMENT_QR,
            onDismiss = { showUpiScanner = false },
            onResult = { raw ->
                val parsed = UpiQrParser.parse(raw)
                type = TransactionType.PAYMENT
                paymentMode = PaymentMode.UPI
                parsed.amount?.let { amountText = formatCleanAmountInput(it) }
                if (parsed.referenceId.isNotBlank()) receiptNumber = parsed.referenceId
                val builtNote = listOf(
                    parsed.note,
                    if (parsed.vpa.isNotBlank()) "UPI: ${parsed.vpa}" else parsed.payeeName
                ).filter { it.isNotBlank() }.joinToString(" • ")
                if (builtNote.isNotBlank()) note = builtNote
                showUpiScanner = false
            }
        )
    }

    if (showDeleteDialog && existingTransaction != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Transaction?") },
            text = { Text("This entry will be removed and the customer's balance and dashboard totals will recalculate automatically.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(existingTransaction.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ledgerColors.debit)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun formatCleanAmountInput(amount: Double): String =
    if (amount % 1.0 == 0.0) amount.toLong().toString() else amount.toString()
