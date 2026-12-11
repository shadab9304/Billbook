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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.CablePackageEntity
import com.example.data.local.CatalogItemType
import com.example.data.local.ProductServiceEntity
import com.example.data.model.CustomerSummary
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.LocalLedgerColors
import com.example.util.FormatUtils

private enum class CatalogSection { PACKAGES, PRODUCTS_SERVICES }

private val PACKAGE_PROVIDERS = listOf("RM", "Gospell", "All")
private val PACKAGE_QUICK_NAMES = listOf("Basic FTA Pack", "Hindi Family SD", "Family HD Pack", "Sports + HD Pack", "All-in-One Pack")
private val PRODUCT_QUICK_NAMES = listOf("RM Set-Top Box", "Gospell Set-Top Box", "STB Remote Control", "12V Power Adapter", "AV / HDMI Cable", "Coaxial Cable")
private val SERVICE_QUICK_NAMES = listOf("New Connection Installation", "STB Repair / Replacement", "Cable Re-wiring", "Connection Shifting", "Reconnection Charge")
private val UNIT_PRESETS = listOf("pcs", "box", "meter", "visit", "job")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    packages: List<CablePackageEntity>,
    productsServices: List<ProductServiceEntity>,
    customers: List<CustomerSummary>,
    onSavePackage: (CablePackageEntity) -> Unit,
    onDeletePackage: (Long) -> Unit,
    onSaveProductService: (ProductServiceEntity) -> Unit,
    onDeleteProductService: (Long) -> Unit,
    onBillCatalogItem: (ProductServiceEntity, CustomerSummary, Int, Double, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val ledgerColors = LocalLedgerColors.current

    var activeSection by remember { mutableStateOf(CatalogSection.PACKAGES) }
    var searchQuery by remember { mutableStateOf("") }
    var providerFilter by remember { mutableStateOf("All") }
    var itemTypeFilter by remember { mutableStateOf<CatalogItemType?>(null) }

    var editingPackage by remember { mutableStateOf<CablePackageEntity?>(null) }
    var showPackageSheet by remember { mutableStateOf(false) }

    var editingItem by remember { mutableStateOf<ProductServiceEntity?>(null) }
    var showItemSheet by remember { mutableStateOf(false) }

    var billingItem by remember { mutableStateOf<ProductServiceEntity?>(null) }

    val filteredPackages = remember(packages, searchQuery, providerFilter) {
        val q = searchQuery.trim().lowercase()
        packages.filter { pkg ->
            val matchesProvider = providerFilter == "All" || pkg.providerName.equals(providerFilter, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                pkg.name.lowercase().contains(q) ||
                pkg.providerName.lowercase().contains(q) ||
                pkg.channelInfo.lowercase().contains(q) ||
                pkg.description.lowercase().contains(q)
            matchesProvider && matchesQuery
        }
    }

    val filteredItems = remember(productsServices, searchQuery, itemTypeFilter) {
        val q = searchQuery.trim().lowercase()
        productsServices.filter { item ->
            val matchesType = itemTypeFilter == null || item.itemType == itemTypeFilter
            val matchesQuery = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.description.lowercase().contains(q) ||
                item.unit.lowercase().contains(q)
            matchesType && matchesQuery
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header with Segmented Switcher & Search
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = strings.catalogTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = activeSection == CatalogSection.PACKAGES,
                            onClick = { activeSection = CatalogSection.PACKAGES },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = { Icon(Icons.Rounded.Subscriptions, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("tab_packages")
                        ) {
                            Text("Packages (${packages.size})", fontWeight = FontWeight.SemiBold)
                        }
                        SegmentedButton(
                            selected = activeSection == CatalogSection.PRODUCTS_SERVICES,
                            onClick = { activeSection = CatalogSection.PRODUCTS_SERVICES },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = { Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("tab_products_services")
                        ) {
                            Text("Products & Services (${productsServices.size})", maxLines = 1, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                if (activeSection == CatalogSection.PACKAGES) "Search packages, RM, Gospell..."
                                else "Search boxes, remotes, cables, repair..."
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("catalog_search_input")
                    )

                    if (activeSection == CatalogSection.PACKAGES) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("All", "RM", "Gospell")) { p ->
                                FilterChip(
                                    selected = providerFilter == p,
                                    onClick = { providerFilter = p },
                                    label = { Text(p) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = itemTypeFilter == null,
                                    onClick = { itemTypeFilter = null },
                                    label = { Text("All") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                            items(CatalogItemType.entries) { type ->
                                FilterChip(
                                    selected = itemTypeFilter == type,
                                    onClick = { itemTypeFilter = type },
                                    label = { Text(type.labelEn + "s") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Section Content
            if (activeSection == CatalogSection.PACKAGES) {
                if (filteredPackages.isEmpty()) {
                    EmptyCatalogState(
                        icon = Icons.Rounded.Tv,
                        title = if (packages.isEmpty()) "No Packages Created Yet" else "No Matching Packages",
                        subtitle = "Add your RM and Gospell monthly channel packs here. Saved packages appear directly when assigning or editing customer Set-Top Boxes.",
                        buttonText = "Add Package",
                        onAction = {
                            editingPackage = null
                            showPackageSheet = true
                        }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredPackages, key = { it.id }) { pkg ->
                            PackageCard(
                                pkg = pkg,
                                onEdit = {
                                    editingPackage = pkg
                                    showPackageSheet = true
                                },
                                onToggleActive = {
                                    onSavePackage(pkg.copy(isActive = !pkg.isActive))
                                }
                            )
                        }
                    }
                }
            } else {
                if (filteredItems.isEmpty()) {
                    EmptyCatalogState(
                        icon = Icons.Rounded.Inventory2,
                        title = if (productsServices.isEmpty()) "No Products or Services Yet" else "No Matching Items",
                        subtitle = "Add Set-Top Boxes, remotes, power adapters, coaxial cables, or installation & repair services to track stock and bill customers in one tap.",
                        buttonText = "Add Product / Service",
                        onAction = {
                            editingItem = null
                            showItemSheet = true
                        }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredItems, key = { it.id }) { item ->
                            ProductServiceCard(
                                item = item,
                                onEdit = {
                                    editingItem = item
                                    showItemSheet = true
                                },
                                onAdjustStock = { delta ->
                                    val next = (item.stockQty + delta).coerceAtLeast(0)
                                    onSaveProductService(item.copy(stockQty = next))
                                },
                                onBillToCustomer = { billingItem = item }
                            )
                        }
                    }
                }
            }
        }

        // Primary Add FAB
        ExtendedFloatingActionButton(
            onClick = {
                if (activeSection == CatalogSection.PACKAGES) {
                    editingPackage = null
                    showPackageSheet = true
                } else {
                    editingItem = null
                    showItemSheet = true
                }
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            icon = { Icon(Icons.Rounded.Add, contentDescription = "Add catalog item") },
            text = {
                Text(
                    text = if (activeSection == CatalogSection.PACKAGES) "Add Package" else "Add Item",
                    fontWeight = FontWeight.Bold
                )
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("catalog_add_fab")
        )
    }

    if (showPackageSheet) {
        PackageEditorSheet(
            existing = editingPackage,
            onDismiss = { showPackageSheet = false },
            onSave = { pkg ->
                onSavePackage(pkg)
                showPackageSheet = false
            },
            onDelete = { id ->
                onDeletePackage(id)
                showPackageSheet = false
            }
        )
    }

    if (showItemSheet) {
        ProductServiceEditorSheet(
            existing = editingItem,
            onDismiss = { showItemSheet = false },
            onSave = { item ->
                onSaveProductService(item)
                showItemSheet = false
            },
            onDelete = { id ->
                onDeleteProductService(id)
                showItemSheet = false
            }
        )
    }

    billingItem?.let { item ->
        QuickBillCatalogSheet(
            item = item,
            customers = customers,
            onDismiss = { billingItem = null },
            onConfirmBill = { customer, qty, total, note ->
                onBillCatalogItem(item, customer, qty, total, note)
                billingItem = null
            }
        )
    }
}

@Composable
private fun PackageCard(
    pkg: CablePackageEntity,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit
) {
    val ledgerColors = LocalLedgerColors.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("package_card_${pkg.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = pkg.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = pkg.providerName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (pkg.channelInfo.isNotBlank()) {
                        Text(
                            text = pkg.channelInfo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${FormatUtils.formatRupees(pkg.monthlyPrice)}/mo",
                        style = MaterialTheme.typography.titleMedium,
                        color = ledgerColors.credit,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (pkg.isActive) ledgerColors.creditSoft else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = if (pkg.isActive) "Active" else "Hidden",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (pkg.isActive) ledgerColors.credit else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (pkg.description.isNotBlank()) {
                Text(
                    text = pkg.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onToggleActive) {
                    Text(if (pkg.isActive) "Disable Pack" else "Enable Pack")
                }
                OutlinedButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit Package")
                }
            }
        }
    }
}

@Composable
private fun ProductServiceCard(
    item: ProductServiceEntity,
    onEdit: () -> Unit,
    onAdjustStock: (Int) -> Unit,
    onBillToCustomer: () -> Unit
) {
    val ledgerColors = LocalLedgerColors.current
    val isProduct = item.itemType == CatalogItemType.PRODUCT
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("catalog_item_card_${item.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isProduct) MaterialTheme.colorScheme.primaryContainer else ledgerColors.goldSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isProduct) Icons.Rounded.Inventory2 else Icons.Rounded.Build,
                            contentDescription = null,
                            tint = if (isProduct) MaterialTheme.colorScheme.primary else ledgerColors.gold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isProduct) MaterialTheme.colorScheme.surfaceVariant else ledgerColors.goldSoft
                        ) {
                            Text(
                                text = item.itemType.labelEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isProduct) MaterialTheme.colorScheme.onSurfaceVariant else ledgerColors.gold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = FormatUtils.formatRupees(item.price),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "per ${item.unit.ifBlank { "unit" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isProduct) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Stock:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(
                            onClick = { onAdjustStock(-1) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease stock", modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = "${item.stockQty}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (item.stockQty > 0) ledgerColors.credit else ledgerColors.debit
                        )
                        IconButton(
                            onClick = { onAdjustStock(1) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase stock", modifier = Modifier.size(16.dp))
                        }
                    }
                } else {
                    TextButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isProduct) {
                        OutlinedButton(onClick = onEdit) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                    Button(
                        onClick = onBillToCustomer,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.testTag("bill_catalog_item_${item.id}")
                    ) {
                        Icon(Icons.Rounded.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Bill Customer", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCatalogState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    buttonText: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(68.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAction) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(buttonText, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PackageEditorSheet(
    existing: CablePackageEntity?,
    onDismiss: () -> Unit,
    onSave: (CablePackageEntity) -> Unit,
    onDelete: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ledgerColors = LocalLedgerColors.current

    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var providerName by remember { mutableStateOf(existing?.providerName ?: "RM") }
    var priceText by remember {
        mutableStateOf(
            existing?.monthlyPrice?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: "250"
        )
    }
    var channelInfo by remember { mutableStateOf(existing?.channelInfo.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) "Add Cable Package" else "Edit Cable Package",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (existing == null) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PACKAGE_QUICK_NAMES) { preset ->
                        AssistChip(onClick = { name = preset }, label = { Text(preset) })
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Package Name *") },
                placeholder = { Text("e.g., RM Family HD Pack") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("package_name_input")
            )

            Text("Box Provider / Operator", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PACKAGE_PROVIDERS.forEach { p ->
                    FilterChip(
                        selected = providerName.equals(p, ignoreCase = true),
                        onClick = { providerName = p },
                        label = { Text(p) }
                    )
                }
            }
            OutlinedTextField(
                value = providerName,
                onValueChange = { providerName = it },
                label = { Text("Operator / Provider") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Monthly Price (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("package_price_input")
                )
                OutlinedTextField(
                    value = channelInfo,
                    onValueChange = { channelInfo = it },
                    label = { Text("Channels / Validity") },
                    placeholder = { Text("200+ HD / 30d") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Package Details / Notes") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show package in STB selector", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = isActive, onCheckedChange = { isActive = it })
            }

            val price = priceText.toDoubleOrNull() ?: 0.0
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (existing != null) {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ledgerColors.debit),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete package")
                    }
                }
                Button(
                    onClick = {
                        if (name.isBlank()) return@Button
                        onSave(
                            CablePackageEntity(
                                id = existing?.id ?: 0L,
                                name = name.trim(),
                                providerName = providerName.trim().ifBlank { "RM" },
                                monthlyPrice = price,
                                channelInfo = channelInfo.trim(),
                                description = description.trim(),
                                isActive = isActive,
                                createdAt = existing?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    },
                    enabled = name.isNotBlank() && price >= 0.0,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_package_button")
                ) {
                    Text(if (existing == null) "Save Package" else "Update Package", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showDeleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Package?") },
            text = { Text("Remove \"${existing.name}\" from your saved packages? Existing customer STBs keep their saved rent.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existing.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ledgerColors.debit)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductServiceEditorSheet(
    existing: ProductServiceEntity?,
    onDismiss: () -> Unit,
    onSave: (ProductServiceEntity) -> Unit,
    onDelete: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ledgerColors = LocalLedgerColors.current

    var itemType by remember { mutableStateOf(existing?.itemType ?: CatalogItemType.PRODUCT) }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var priceText by remember {
        mutableStateOf(
            existing?.price?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            }.orEmpty()
        )
    }
    var unit by remember { mutableStateOf(existing?.unit ?: "pcs") }
    var stockText by remember { mutableStateOf((existing?.stockQty ?: 0).toString()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) "Add Product or Service" else "Edit Product / Service",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                CatalogItemType.entries.forEach { t ->
                    FilterChip(
                        selected = itemType == t,
                        onClick = {
                            itemType = t
                            if (existing == null) {
                                unit = if (t == CatalogItemType.SERVICE) "visit" else "pcs"
                            }
                        },
                        label = { Text(t.labelEn, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (existing == null) {
                val presets = if (itemType == CatalogItemType.PRODUCT) PRODUCT_QUICK_NAMES else SERVICE_QUICK_NAMES
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(presets) { preset ->
                        AssistChip(onClick = { name = preset }, label = { Text(preset) })
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Item Name *") },
                placeholder = { Text(if (itemType == CatalogItemType.PRODUCT) "e.g., Gospell HD Box" else "e.g., New Installation") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("catalog_item_name_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Price (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("catalog_item_price_input")
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Unit") },
                    singleLine = true,
                    modifier = Modifier.weight(0.75f)
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(UNIT_PRESETS) { u ->
                    FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) })
                }
            }

            if (itemType == CatalogItemType.PRODUCT) {
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Available Stock Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description / Model / Warranty Note") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            val price = priceText.toDoubleOrNull() ?: 0.0
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (existing != null) {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ledgerColors.debit),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete item")
                    }
                }
                Button(
                    onClick = {
                        if (name.isBlank()) return@Button
                        onSave(
                            ProductServiceEntity(
                                id = existing?.id ?: 0L,
                                name = name.trim(),
                                itemType = itemType,
                                price = price,
                                unit = unit.trim().ifBlank { "pcs" },
                                stockQty = if (itemType == CatalogItemType.PRODUCT) stockText.toIntOrNull() ?: 0 else 0,
                                description = description.trim(),
                                createdAt = existing?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_catalog_item_button")
                ) {
                    Text(if (existing == null) "Save Item" else "Update Item", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showDeleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${existing.itemType.labelEn}?") },
            text = { Text("Remove \"${existing.name}\" from Products & Services?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existing.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ledgerColors.debit)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickBillCatalogSheet(
    item: ProductServiceEntity,
    customers: List<CustomerSummary>,
    onDismiss: () -> Unit,
    onConfirmBill: (CustomerSummary, Int, Double, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ledgerColors = LocalLedgerColors.current

    var search by remember { mutableStateOf("") }
    var selectedCustomer by remember { mutableStateOf<CustomerSummary?>(null) }
    var qty by remember { mutableIntStateOf(1) }
    var customTotalText by remember(qty) {
        val total = item.price * qty
        mutableStateOf(if (total % 1.0 == 0.0) total.toLong().toString() else total.toString())
    }
    var note by remember { mutableStateOf("${item.name} (${item.itemType.labelEn})") }

    val filtered = remember(customers, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) customers
        else customers.filter { c ->
            c.customer.name.lowercase().contains(q) ||
                c.customer.phone.contains(q) ||
                c.customer.area.lowercase().contains(q)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Bill \"${item.name}\" to Customer",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search customer name, phone or area...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (filtered.isEmpty()) {
                Text(
                    text = "No customers found. Add a customer in Khata first.",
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
                    items(filtered, key = { it.customer.id }) { summary ->
                        val isSelected = selectedCustomer?.customer?.id == summary.customer.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedCustomer = summary }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(summary.customer.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = summary.customer.area.ifBlank { summary.customer.phone },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Qty:", style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = { if (qty > 1) qty-- }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                    }
                    Text("$qty", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { qty++ }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                    }
                }
                OutlinedTextField(
                    value = customTotalText,
                    onValueChange = { customTotalText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Total Bill (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Bill Description") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            val totalVal = customTotalText.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    val c = selectedCustomer ?: return@Button
                    if (totalVal > 0.0) {
                        onConfirmBill(c, qty, totalVal, "${note.trim()} (x$qty ${item.unit})")
                    }
                },
                enabled = selectedCustomer != null && totalVal > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = ledgerColors.debit),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = if (totalVal > 0.0) "Add ${FormatUtils.formatRupees(totalVal)} Bill to Ledger" else "Add Bill to Ledger",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
