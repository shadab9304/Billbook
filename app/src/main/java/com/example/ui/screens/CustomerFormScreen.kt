package com.example.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CablePackageEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.StbConnectionEntity
import com.example.data.local.StbStatus
import com.example.data.model.CustomerSummary
import com.example.ui.components.BarcodeQrScannerDialog
import com.example.ui.components.ScanTargetMode
import com.example.ui.theme.LocalLedgerColors
import com.example.util.FormatUtils
import com.example.util.UpiQrParser

private val OPERATOR_PRESETS = listOf(
    "RM", "Gospell"
)

private data class EditableStbDraft(
    val id: Long = 0L,
    val stbNumber: String = "",
    val viewingCardNumber: String = "",
    val providerName: String = "RM",
    val packageName: String = "Family Pack",
    val monthlyChargeText: String = "250",
    val status: StbStatus = StbStatus.ACTIVE,
    val notes: String = ""
)

private data class ActiveScannerRequest(
    val stbIndex: Int,
    val mode: ScanTargetMode
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerFormScreen(
    existingSummary: CustomerSummary?,
    savedPackages: List<CablePackageEntity> = emptyList(),
    onBack: () -> Unit,
    onCreateCustomer: (
        name: String,
        phone: String,
        area: String,
        notes: String,
        stbs: List<StbConnectionEntity>,
        openingDue: Double
    ) -> Unit,
    onUpdateCustomerAndStbs: (
        customer: CustomerEntity,
        updatedStbs: List<StbConnectionEntity>,
        deletedStbIds: List<Long>
    ) -> Unit,
    onDeleteCustomer: ((Long) -> Unit)? = null
) {
    val isEditMode = existingSummary != null
    val ledgerColors = LocalLedgerColors.current

    var initialized by remember(existingSummary?.customer?.id) { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var openingBalanceText by remember { mutableStateOf("") }
    var openingIsAdvance by remember { mutableStateOf(false) }

    val stbDrafts = remember { mutableStateListOf<EditableStbDraft>() }
    val deletedStbIds = remember { mutableStateListOf<Long>() }

    var scannerRequest by remember { mutableStateOf<ActiveScannerRequest?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(existingSummary) {
        if (!initialized) {
            if (existingSummary != null) {
                name = existingSummary.customer.name
                phone = existingSummary.customer.phone
                area = existingSummary.customer.area
                notes = existingSummary.customer.notes
                stbDrafts.clear()
                if (existingSummary.stbs.isEmpty()) {
                    stbDrafts.add(EditableStbDraft())
                } else {
                    existingSummary.stbs.forEach { s ->
                        stbDrafts.add(
                            EditableStbDraft(
                                id = s.id,
                                stbNumber = s.stbNumber,
                                viewingCardNumber = s.viewingCardNumber,
                                providerName = s.providerName,
                                packageName = s.packageName,
                                monthlyChargeText = if (s.monthlyCharge % 1.0 == 0.0) s.monthlyCharge.toLong().toString() else s.monthlyCharge.toString(),
                                status = s.status,
                                notes = s.notes
                            )
                        )
                    }
                }
            } else {
                stbDrafts.clear()
                stbDrafts.add(EditableStbDraft())
            }
            initialized = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEditMode) "Edit Customer & STB" else "Add Customer & STB",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("form_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    if (isEditMode && onDeleteCustomer != null) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("delete_customer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.cd_delete_item),
                                tint = ledgerColors.debit
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Customer Profile Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Customer Profile",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Full Name *") },
                            placeholder = { Text("e.g., Rajesh Sharma") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customer_name_input")
                        )

                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' } },
                            label = { Text("Mobile Number") },
                            placeholder = { Text("10-digit mobile number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customer_phone_input")
                        )

                        OutlinedTextField(
                            value = area,
                            onValueChange = { area = it },
                            label = { Text("Area / Colony / Route Tag") },
                            placeholder = { Text("e.g., Shastri Nagar, Lane 4") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customer_area_input")
                        )

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Custom Notes") },
                            placeholder = { Text("Pole no., floor, billing preference...") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (!isEditMode) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Opening Balance (Optional)",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = openingBalanceText,
                                    onValueChange = { openingBalanceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                    label = { Text("Amount (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("opening_balance_input")
                                )
                                FilterChip(
                                    selected = !openingIsAdvance,
                                    onClick = { openingIsAdvance = false },
                                    label = { Text("Due (+)") }
                                )
                                FilterChip(
                                    selected = openingIsAdvance,
                                    onClick = { openingIsAdvance = true },
                                    label = { Text("Adv (-)") }
                                )
                            }
                        }
                    }
                }
            }

            // Section Header for Multiple STBs
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Router,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Set-Top Boxes (${stbDrafts.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = { stbDrafts.add(EditableStbDraft()) },
                        modifier = Modifier.testTag("add_another_stb_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add STB")
                    }
                }
            }

            // STB Cards (Fully Editable + Barcode Scan Buttons!)
            itemsIndexed(stbDrafts) { index, draft ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "STB Connection #${index + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (stbDrafts.size > 1) {
                                TextButton(
                                    onClick = {
                                        if (draft.id != 0L) deletedStbIds.add(draft.id)
                                        stbDrafts.removeAt(index)
                                    },
                                    modifier = Modifier.testTag("remove_stb_button_$index")
                                ) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Remove STB",
                                        tint = ledgerColors.debit,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remove", color = ledgerColors.debit)
                                }
                            }
                        }

                        // STB Number + Instant Camera Barcode Scanner Button
                        OutlinedTextField(
                            value = draft.stbNumber,
                            onValueChange = { stbDrafts[index] = draft.copy(stbNumber = it) },
                            label = { Text("STB Number") },
                            placeholder = { Text("Scan barcode or enter STB serial no.") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        scannerRequest = ActiveScannerRequest(index, ScanTargetMode.STB_BARCODE)
                                    },
                                    modifier = Modifier.testTag("scan_stb_barcode_button_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCodeScanner,
                                        contentDescription = stringResource(R.string.cd_scan_barcode),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("stb_number_input_$index")
                        )

                        // Viewing Card (VC) Number + Camera Barcode Scanner Button
                        OutlinedTextField(
                            value = draft.viewingCardNumber,
                            onValueChange = { stbDrafts[index] = draft.copy(viewingCardNumber = it) },
                            label = { Text("Viewing Card (VC) / Smart Card No.") },
                            placeholder = { Text("Scan or enter VC number") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        scannerRequest = ActiveScannerRequest(index, ScanTargetMode.VIEWING_CARD)
                                    },
                                    modifier = Modifier.testTag("scan_vc_barcode_button_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCodeScanner,
                                        contentDescription = stringResource(R.string.cd_scan_barcode),
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vc_number_input_$index")
                        )

                        // Box Provider quick chips + editable field
                        Text(
                            text = "Box Provider / Operator",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(OPERATOR_PRESETS) { op ->
                                FilterChip(
                                    selected = draft.providerName.equals(op, ignoreCase = true),
                                    onClick = { stbDrafts[index] = draft.copy(providerName = op) },
                                    label = { Text(op) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = draft.providerName,
                            onValueChange = { stbDrafts[index] = draft.copy(providerName = it) },
                            label = { Text("Operator / Provider Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Saved Packages Quick Picker
                        val activePackages = remember(savedPackages) { savedPackages.filter { it.isActive } }
                        if (activePackages.isNotEmpty()) {
                            Text(
                                text = "Select Saved Package",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(activePackages, key = { it.id }) { pkg ->
                                    val isSelected = draft.packageName.equals(pkg.name, ignoreCase = true)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            val priceStr = if (pkg.monthlyPrice % 1.0 == 0.0) {
                                                pkg.monthlyPrice.toLong().toString()
                                            } else {
                                                pkg.monthlyPrice.toString()
                                            }
                                            stbDrafts[index] = draft.copy(
                                                packageName = pkg.name,
                                                monthlyChargeText = priceStr,
                                                providerName = if (pkg.providerName.equals("All", ignoreCase = true)) {
                                                    draft.providerName
                                                } else {
                                                    pkg.providerName
                                                }
                                            )
                                        },
                                        label = { Text("${pkg.name} (${FormatUtils.formatRupees(pkg.monthlyPrice)})") }
                                    )
                                }
                            }
                        }

                        // Monthly Package + Monthly Rent
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = draft.packageName,
                                onValueChange = { stbDrafts[index] = draft.copy(packageName = it) },
                                label = { Text("Package / Plan") },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f)
                            )
                            OutlinedTextField(
                                value = draft.monthlyChargeText,
                                onValueChange = {
                                    stbDrafts[index] = draft.copy(
                                        monthlyChargeText = it.filter { ch -> ch.isDigit() || ch == '.' }
                                    )
                                },
                                label = { Text("Monthly ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(0.8f)
                                    .testTag("stb_monthly_charge_input_$index")
                            )
                        }

                        // Connection Status Toggle
                        Text(
                            text = "Connection Status",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StbStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = draft.status == st,
                                    onClick = { stbDrafts[index] = draft.copy(status = st) },
                                    label = { Text(st.labelEn) },
                                    modifier = Modifier.testTag("stb_status_${st.name.lowercase()}_$index")
                                )
                            }
                        }
                    }
                }
            }

            // Save Button
            item {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        val cleanName = name.trim()
                        if (cleanName.isEmpty()) return@Button
                        val customerId = existingSummary?.customer?.id ?: 0L
                        val entities = stbDrafts.map { d ->
                            StbConnectionEntity(
                                id = d.id,
                                customerId = customerId,
                                stbNumber = d.stbNumber.trim(),
                                viewingCardNumber = d.viewingCardNumber.trim(),
                                providerName = d.providerName.trim().ifBlank { "Cable TV" },
                                packageName = d.packageName.trim().ifBlank { "Standard Pack" },
                                monthlyCharge = d.monthlyChargeText.toDoubleOrNull() ?: 0.0,
                                status = d.status,
                                notes = d.notes.trim()
                            )
                        }
                        if (existingSummary == null) {
                            val rawOpening = openingBalanceText.toDoubleOrNull() ?: 0.0
                            val signedOpening = if (openingIsAdvance) -rawOpening else rawOpening
                            onCreateCustomer(cleanName, phone.trim(), area.trim(), notes.trim(), entities, signedOpening)
                        } else {
                            val updatedCust = existingSummary.customer.copy(
                                name = cleanName,
                                phone = phone.trim(),
                                area = area.trim(),
                                notes = notes.trim()
                            )
                            onUpdateCustomerAndStbs(updatedCust, entities, deletedStbIds.toList())
                        }
                    },
                    enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_customer_button")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isEditMode) "Save Profile & STB Changes" else "Save Customer & STB",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // Active Barcode Scanner Modal for STB No or Viewing Card No
    scannerRequest?.let { req ->
        BarcodeQrScannerDialog(
            mode = req.mode,
            onDismiss = { scannerRequest = null },
            onResult = { rawScanned ->
                val cleaned = UpiQrParser.sanitizeHardwareCode(rawScanned)
                if (req.stbIndex in stbDrafts.indices) {
                    val current = stbDrafts[req.stbIndex]
                    stbDrafts[req.stbIndex] = when (req.mode) {
                        ScanTargetMode.STB_BARCODE -> current.copy(stbNumber = cleaned)
                        ScanTargetMode.VIEWING_CARD -> current.copy(viewingCardNumber = cleaned)
                        else -> current
                    }
                }
                scannerRequest = null
            }
        )
    }

    if (showDeleteConfirm && existingSummary != null && onDeleteCustomer != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Customer?") },
            text = {
                Text("This will permanently delete ${existingSummary.customer.name}, all linked Set-Top Boxes, and all ledger transactions.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteCustomer(existingSummary.customer.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ledgerColors.debit)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
