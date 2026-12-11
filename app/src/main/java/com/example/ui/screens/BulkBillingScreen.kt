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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BulkBillingPreviewItem
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.FormatUtils

@Composable
fun BulkBillingScreen(
    selectedMonthKey: String,
    previewItems: List<BulkBillingPreviewItem>,
    onSelectMonth: (String) -> Unit,
    onGenerateBills: (List<BulkBillingPreviewItem>) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val ledgerColors = LocalLedgerColors.current
    val months = remember { FormatUtils.recentAndUpcomingMonths(countBack = 4, countForward = 2) }
    val selectedMap = remember { mutableStateMapOf<Long, Boolean>() }

    // Automatically select all unbilled active STBs whenever month or preview changes
    LaunchedEffect(selectedMonthKey, previewItems) {
        selectedMap.clear()
        previewItems.forEach { item ->
            if (!item.alreadyBilledForMonth) {
                selectedMap[item.stb.id] = true
            }
        }
    }

    val unbilledItems = previewItems.filter { !it.alreadyBilledForMonth }
    val billedCount = previewItems.count { it.alreadyBilledForMonth }
    val checkedItems = unbilledItems.filter { selectedMap[it.stb.id] == true }
    val totalToBill = checkedItems.sumOf { it.stb.monthlyCharge }
    val monthDisplay = FormatUtils.formatBillingMonthDisplay(selectedMonthKey)

    Column(modifier = modifier.fillMaxSize()) {
        // Header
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
                    text = strings.bulkBillingTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Generate monthly package bills for all active STBs in one tap. Duplicate bills for the same month are prevented automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Month Selector
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(months) { (key, label) ->
                        FilterChip(
                            selected = key == selectedMonthKey,
                            onClick = { onSelectMonth(key) },
                            label = { Text(label, fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("bulk_month_$key")
                        )
                    }
                }

                // Summary Strip
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Selected ($monthDisplay)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${checkedItems.size} Active STBs  •  ${FormatUtils.formatRupees(totalToBill)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (billedCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ledgerColors.creditSoft
                            ) {
                                Text(
                                    text = "$billedCount ${strings.alreadyBilled}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ledgerColors.credit,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                if (unbilledItems.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                val allChecked = checkedItems.size == unbilledItems.size
                                unbilledItems.forEach { selectedMap[it.stb.id] = !allChecked }
                            }
                        ) {
                            Text(if (checkedItems.size == unbilledItems.size) "Unselect All" else "Select All Pending")
                        }
                    }
                }
            }
        }

        // Active STBs List
        if (previewItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Rounded.Router,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(52.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "No Active STBs Found",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Add customers with Active Set-Top Boxes and a monthly charge to run bulk monthly billing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(previewItems, key = { it.stb.id }) { item ->
                    val isChecked = selectedMap[item.stb.id] == true
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (item.alreadyBilledForMonth) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !item.alreadyBilledForMonth) {
                                selectedMap[item.stb.id] = !isChecked
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (item.alreadyBilledForMonth) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = strings.alreadyBilled,
                                    tint = ledgerColors.credit,
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp)
                                        .size(24.dp)
                                )
                            } else {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { selectedMap[item.stb.id] = it }
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.customer.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "STB: ${item.stb.stbNumber.ifBlank { "-" }} • ${item.stb.providerName} (${item.stb.packageName})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (item.customer.area.isNotBlank()) {
                                    Text(
                                        text = item.customer.area,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = FormatUtils.formatRupees(item.stb.monthlyCharge),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (item.alreadyBilledForMonth) ledgerColors.credit else MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (item.alreadyBilledForMonth) ledgerColors.creditSoft else ledgerColors.goldSoft
                                ) {
                                    Text(
                                        text = if (item.alreadyBilledForMonth) strings.alreadyBilled else strings.pendingBill,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.alreadyBilledForMonth) ledgerColors.credit else ledgerColors.gold,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Generate Action
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = { onGenerateBills(checkedItems) },
                enabled = checkedItems.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(54.dp)
                    .testTag("generate_bulk_bills_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (checkedItems.isNotEmpty()) {
                        "${strings.generateBillsBtn} (${checkedItems.size} • ${FormatUtils.formatRupees(totalToBill)})"
                    } else {
                        "All Active STBs Billed for $monthDisplay"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
