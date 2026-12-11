package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PaymentMode
import com.example.data.local.TransactionType
import com.example.data.model.BusinessSettings
import com.example.data.model.DaybookEntry
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.LocalLedgerColors
import com.example.util.FormatUtils
import com.example.util.PdfReceiptGenerator
import com.example.viewmodel.DaybookRange
import com.example.viewmodel.DaybookTypeFilter

@Composable
fun ReportsScreen(
    settings: BusinessSettings,
    entries: List<DaybookEntry>,
    selectedRange: DaybookRange,
    selectedType: DaybookTypeFilter,
    selectedMode: PaymentMode?,
    onRangeChange: (DaybookRange) -> Unit,
    onTypeChange: (DaybookTypeFilter) -> Unit,
    onModeChange: (PaymentMode?) -> Unit,
    onExportDaybookCsv: () -> Unit,
    onOpenCustomerLedger: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val ledgerColors = LocalLedgerColors.current

    val totalCollected = entries.filter { it.transaction.type == TransactionType.PAYMENT }.sumOf { it.transaction.amount }
    val totalBilled = entries.filter { it.transaction.type == TransactionType.BILL }.sumOf { it.transaction.amount }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.reportsTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                // Range Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DaybookRange.entries) { range ->
                        FilterChip(
                            selected = selectedRange == range,
                            onClick = { onRangeChange(range) },
                            label = { Text(range.labelEn) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                // Type & Mode Filters
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DaybookTypeFilter.entries) { tf ->
                        FilterChip(
                            selected = selectedType == tf,
                            onClick = { onTypeChange(tf) },
                            label = { Text(tf.labelEn) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedMode == PaymentMode.CASH,
                            onClick = { onModeChange(if (selectedMode == PaymentMode.CASH) null else PaymentMode.CASH) },
                            label = { Text("Cash") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedMode == PaymentMode.UPI,
                            onClick = { onModeChange(if (selectedMode == PaymentMode.UPI) null else PaymentMode.UPI) },
                            label = { Text("UPI") }
                        )
                    }
                }

                // Totals Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ledgerColors.creditSoft,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Collected (In)", style = MaterialTheme.typography.labelSmall, color = ledgerColors.credit)
                            Text(
                                text = FormatUtils.formatRupees(totalCollected),
                                style = MaterialTheme.typography.titleLarge,
                                color = ledgerColors.credit,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ledgerColors.debitSoft,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Billed (Out)", style = MaterialTheme.typography.labelSmall, color = ledgerColors.debit)
                            Text(
                                text = FormatUtils.formatRupees(totalBilled),
                                style = MaterialTheme.typography.titleLarge,
                                color = ledgerColors.debit,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Export Actions Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val pdf = PdfReceiptGenerator.generateDaybookPdf(
                                context, settings, "${selectedRange.labelEn} / ${selectedType.labelEn}", entries
                            )
                            FormatUtils.shareFile(context, pdf, "application/pdf", "Khancable Billing book Daybook PDF")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_daybook_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val pdf = PdfReceiptGenerator.generateDaybookPdf(
                                context, settings, "${selectedRange.labelEn} / ${selectedType.labelEn}", entries
                            )
                            FormatUtils.printPdfFile(context, pdf, "Khancable_Billing_Book_Daybook")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("print_daybook_button")
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Print", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onExportDaybookCsv,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_daybook_csv_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV", maxLines = 1)
                    }
                }
            }
        }

        if (entries.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(50.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text("No entries in this filter", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(entries, key = { it.transaction.id }) { item ->
                    val tx = item.transaction
                    val isPayment = tx.type == TransactionType.PAYMENT
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenCustomerLedger(tx.customerId) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.customerName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = listOf(
                                        FormatUtils.formatDateTime(tx.transactionDate),
                                        tx.paymentMode.labelEn,
                                        if (tx.stbNumberSnapshot.isNotBlank()) "STB:${tx.stbNumberSnapshot}" else ""
                                    ).filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (tx.note.isNotBlank()) {
                                    Text(
                                        text = tx.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = (if (isPayment) "+" else "-") + FormatUtils.formatRupees(tx.amount),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isPayment) ledgerColors.credit else ledgerColors.debit,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isPayment) "Received" else "Billed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isPayment) ledgerColors.credit else ledgerColors.debit
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
