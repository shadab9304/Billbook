package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LedgerTransactionEntity
import com.example.data.local.ProductServiceEntity
import com.example.data.local.StbStatus
import com.example.data.local.TransactionType
import com.example.data.model.BusinessSettings
import com.example.data.model.CustomerSummary
import com.example.data.model.LedgerTimelineEntry
import com.example.ui.components.BarcodeQrScannerDialog
import com.example.ui.components.ScanTargetMode
import com.example.ui.components.TransactionEditorSheet
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.BrandTealDeep
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.FormatUtils
import com.example.util.ParsedUpiQr
import com.example.util.PdfReceiptGenerator
import com.example.util.UpiQrParser
import kotlin.math.abs

private data class TxModalState(
    val existing: LedgerTransactionEntity? = null,
    val runningBalanceAfter: Double = 0.0,
    val initialType: TransactionType = TransactionType.PAYMENT,
    val initialUpiQr: ParsedUpiQr? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerLedgerScreen(
    summary: CustomerSummary?,
    timeline: List<LedgerTimelineEntry>,
    settings: BusinessSettings,
    productsServices: List<ProductServiceEntity> = emptyList(),
    onBack: () -> Unit,
    onEditCustomer: (Long) -> Unit,
    onSaveTransaction: (LedgerTransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val ledgerColors = LocalLedgerColors.current

    var modalState by remember { mutableStateOf<TxModalState?>(null) }
    var showUpiScanner by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    LaunchedEffect(timeline.size) {
        if (timeline.isNotEmpty()) {
            listState.animateScrollToItem(timeline.lastIndex)
        }
    }

    if (summary == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Customer not found")
        }
        return
    }

    val primaryStbNo = summary.stbs.firstOrNull()?.stbNumber.orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(
                        modifier = Modifier.clickable { onEditCustomer(summary.customer.id) }
                    ) {
                        Text(
                            text = summary.customer.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOf(summary.customer.area, summary.customer.phone)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                                .ifBlank { "Tap to edit profile & STBs" },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("ledger_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onEditCustomer(summary.customer.id) },
                        modifier = Modifier.testTag("ledger_edit_customer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_customer),
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BrandTealDeep
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Add Bill / Charge (+) in Red
                    Button(
                        onClick = {
                            modalState = TxModalState(initialType = TransactionType.BILL)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ledgerColors.debit),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("add_bill_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.addBillAction, fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    // Got Payment (-) in Green
                    Button(
                        onClick = {
                            modalState = TxModalState(initialType = TransactionType.PAYMENT)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ledgerColors.credit),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("add_payment_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.addPaymentAction, fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    // Direct Scan UPI QR button for this customer
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .size(50.dp)
                            .clickable { showUpiScanner = true }
                            .testTag("ledger_scan_upi_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = "Scan UPI Payment QR",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Balance + Quick Communications + STB Cards Strip
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Balance Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = when {
                                    summary.balance > 0.005 -> "Net Balance Due"
                                    summary.balance < -0.005 -> "Advance Paid"
                                    else -> "Account Settled"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = FormatUtils.formatRupees(abs(summary.balance)),
                                style = MaterialTheme.typography.headlineMedium,
                                color = if (summary.balance > 0.005) ledgerColors.debit else ledgerColors.credit,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Quick Action Icon Buttons (Call, SMS, WhatsApp, Statement PDF)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuickActionPill(
                                icon = Icons.Rounded.Call,
                                label = "Call",
                                tint = MaterialTheme.colorScheme.primary,
                                onClick = { FormatUtils.dialPhone(context, summary.customer.phone) },
                                tag = "quick_call_button"
                            )
                            QuickActionPill(
                                icon = Icons.Rounded.Sms,
                                label = "SMS",
                                tint = MaterialTheme.colorScheme.secondary,
                                onClick = {
                                    FormatUtils.sendSmsReminder(
                                        context,
                                        summary.customer.phone,
                                        summary.customer.name,
                                        primaryStbNo,
                                        summary.balance,
                                        settings.businessName,
                                        settings.language
                                    )
                                },
                                tag = "quick_sms_button"
                            )
                            QuickActionPill(
                                icon = Icons.Rounded.Chat,
                                label = "WA",
                                tint = ledgerColors.credit,
                                onClick = {
                                    FormatUtils.openWhatsAppReminder(
                                        context,
                                        summary.customer.phone,
                                        summary.customer.name,
                                        primaryStbNo,
                                        summary.balance,
                                        settings.businessName,
                                        settings.language
                                    )
                                },
                                tag = "quick_wa_button"
                            )
                            QuickActionPill(
                                icon = Icons.Rounded.PictureAsPdf,
                                label = "PDF",
                                tint = ledgerColors.debit,
                                onClick = {
                                    val pdf = PdfReceiptGenerator.generateCustomerStatementPdf(
                                        context, settings, summary, timeline
                                    )
                                    FormatUtils.shareFile(
                                        context,
                                        pdf,
                                        "application/pdf",
                                        "${summary.customer.name} Statement"
                                    )
                                },
                                tag = "quick_statement_pdf_button"
                            )
                            if (summary.customer.area.isNotBlank()) {
                                QuickActionPill(
                                    icon = Icons.Rounded.Directions,
                                    label = "Map",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    onClick = {
                                        FormatUtils.openGoogleMapsDirections(context, summary.customer.area)
                                    },
                                    tag = "quick_map_button"
                                )
                            }
                        }
                    }

                    // STB & Viewing Card Detail Chips (Tappable to edit)
                    if (summary.stbs.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(summary.stbs, key = { it.id }) { stb ->
                                val statusColor = when (stb.status) {
                                    StbStatus.ACTIVE -> ledgerColors.credit
                                    StbStatus.SUSPENDED -> ledgerColors.debit
                                    StbStatus.FAULTY -> ledgerColors.warning
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.clickable { onEditCustomer(summary.customer.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .background(statusColor, CircleShape)
                                        )
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Router,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = "STB: ${stb.stbNumber.ifBlank { "Not Set" }}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "• ${stb.providerName} (${FormatUtils.formatRupees(stb.monthlyCharge)}/m)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (stb.viewingCardNumber.isNotBlank()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.CreditCard,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.secondary,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Text(
                                                        text = "VC: ${stb.viewingCardNumber}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Chat-Style Chronological Khata Timeline
            if (timeline.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "No entries yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap Add Bill (+) or Got Payment (-) below to record the first entry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(timeline, key = { it.transaction.id }) { entry ->
                        LedgerBubbleItem(
                            entry = entry,
                            onClick = {
                                modalState = TxModalState(
                                    existing = entry.transaction,
                                    runningBalanceAfter = entry.runningBalance,
                                    initialType = entry.transaction.type
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    // Add / Edit Transaction Modal Sheet
    modalState?.let { st ->
        TransactionEditorSheet(
            summary = summary,
            existingTransaction = st.existing,
            initialType = st.initialType,
            initialUpiQr = st.initialUpiQr,
            productsServices = productsServices,
            onDismiss = { modalState = null },
            onSave = { tx ->
                onSaveTransaction(tx)
                modalState = null
            },
            onDelete = { txId ->
                onDeleteTransaction(txId)
                modalState = null
            },
            onSharePdfReceipt = { tx ->
                val matchedStb = summary.stbs.firstOrNull { it.id == tx.stbId }
                val pdf = PdfReceiptGenerator.generateTransactionReceiptPdf(
                    context = context,
                    settings = settings,
                    summary = summary,
                    transaction = tx,
                    runningBalanceAfter = st.runningBalanceAfter,
                    matchedStb = matchedStb
                )
                FormatUtils.shareFile(context, pdf, "application/pdf", "Receipt ${tx.receiptNumber}")
            },
            onPrintReceipt = { tx ->
                val matchedStb = summary.stbs.firstOrNull { it.id == tx.stbId }
                val pdf = PdfReceiptGenerator.generateTransactionReceiptPdf(
                    context = context,
                    settings = settings,
                    summary = summary,
                    transaction = tx,
                    runningBalanceAfter = st.runningBalanceAfter,
                    matchedStb = matchedStb
                )
                FormatUtils.printPdfFile(context, pdf, "Receipt_${tx.receiptNumber}")
            }
        )
    }

    // Direct UPI QR Scanner inside Customer Ledger
    if (showUpiScanner) {
        BarcodeQrScannerDialog(
            mode = ScanTargetMode.UPI_PAYMENT_QR,
            onDismiss = { showUpiScanner = false },
            onResult = { raw ->
                val parsed = UpiQrParser.parse(raw)
                showUpiScanner = false
                modalState = TxModalState(
                    initialType = TransactionType.PAYMENT,
                    initialUpiQr = parsed
                )
            }
        )
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = tint.copy(alpha = 0.12f),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun LedgerBubbleItem(
    entry: LedgerTimelineEntry,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val ledgerColors = LocalLedgerColors.current
    val tx = entry.transaction
    val isPayment = tx.type == TransactionType.PAYMENT

    val alignment = if (isPayment) Alignment.Start else Alignment.End
    val accentColor = if (isPayment) ledgerColors.credit else ledgerColors.debit
    val bubbleBg = if (isPayment) ledgerColors.creditSoft else ledgerColors.debitSoft
    val bubbleShape = if (isPayment) {
        RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Card(
            shape = bubbleShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier
                .widthIn(min = 210.dp, max = 304.dp)
                .clickable(onClick = onClick)
                .testTag("ledger_entry_${tx.id}")
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = RoundedCornerShape(6.dp), color = bubbleBg) {
                        Text(
                            text = if (isPayment) strings.paymentTag else strings.billedTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = FormatUtils.formatDate(tx.transactionDate),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = FormatUtils.formatRupees(tx.amount),
                        style = MaterialTheme.typography.headlineSmall,
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = tx.paymentMode.labelEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (tx.billingMonth.isNotBlank() || tx.stbNumberSnapshot.isNotBlank()) {
                    val meta = listOf(
                        if (tx.billingMonth.isNotBlank()) FormatUtils.formatBillingMonthDisplay(tx.billingMonth) else "",
                        if (tx.stbNumberSnapshot.isNotBlank()) "STB: ${tx.stbNumberSnapshot}" else ""
                    ).filter { it.isNotBlank() }.joinToString(" • ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (tx.note.isNotBlank()) {
                    Text(
                        text = tx.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (tx.receiptNumber.isNotBlank()) "#${tx.receiptNumber}" else "Tap to edit / PDF",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Edit / PDF",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Running Balance right under each entry
        val balColor = if (entry.runningBalance > 0.005) ledgerColors.debit else ledgerColors.credit
        val balText = when {
            entry.runningBalance > 0.005 -> "${strings.runningBalPrefix} ${FormatUtils.formatRupees(entry.runningBalance)} ${strings.dueLabel}"
            entry.runningBalance < -0.005 -> "${strings.runningBalPrefix} ${FormatUtils.formatRupees(abs(entry.runningBalance))} ${strings.advanceLabel}"
            else -> "${strings.runningBalPrefix} ₹0 ${strings.settledLabel}"
        }
        Text(
            text = balText,
            style = MaterialTheme.typography.labelSmall,
            color = balColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp)
        )
    }
}
