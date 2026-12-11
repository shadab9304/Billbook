package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CableKhataDatabase
import com.example.data.local.CablePackageEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.LedgerTransactionEntity
import com.example.data.local.PaymentMode
import com.example.data.local.ProductServiceEntity
import com.example.data.local.StbConnectionEntity
import com.example.data.local.TransactionType
import com.example.data.model.AppLanguage
import com.example.data.model.BulkBillingPreviewItem
import com.example.data.model.BusinessSettings
import com.example.data.model.CustomerSummary
import com.example.data.model.DashboardMetrics
import com.example.data.model.DaybookEntry
import com.example.data.model.LedgerTimelineEntry
import com.example.data.repository.LedgerRepository
import com.example.data.repository.SettingsRepository
import com.example.util.BackupRestoreManager
import com.example.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class CustomerFilter {
    ALL, DUE_PENDING, ADVANCE_PAID, INACTIVE_STB
}

enum class DaybookRange(val labelEn: String, val labelHi: String) {
    TODAY("Today", "Aaj"),
    WEEK("7 Days", "7 Din"),
    MONTH("This Month", "Is Mahine"),
    ALL("All Time", "Sabhi")
}

enum class DaybookTypeFilter(val labelEn: String) {
    ALL("All"),
    PAYMENTS("Payments"),
    BILLS("Bills")
}

class LedgerViewModel(application: Application) : AndroidViewModel(application) {

    private val database = CableKhataDatabase.getInstance(application)
    private val repository = LedgerRepository(database.ledgerDao())
    private val settingsRepository = SettingsRepository(application)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _customerFilter = MutableStateFlow(CustomerFilter.ALL)
    val customerFilter: StateFlow<CustomerFilter> = _customerFilter.asStateFlow()

    private val _selectedBillingMonth = MutableStateFlow(FormatUtils.currentBillingMonthKey())
    val selectedBillingMonth: StateFlow<String> = _selectedBillingMonth.asStateFlow()

    private val _daybookRange = MutableStateFlow(DaybookRange.MONTH)
    val daybookRange: StateFlow<DaybookRange> = _daybookRange.asStateFlow()

    private val _daybookTypeFilter = MutableStateFlow(DaybookTypeFilter.ALL)
    val daybookTypeFilter: StateFlow<DaybookTypeFilter> = _daybookTypeFilter.asStateFlow()

    private val _daybookPaymentMode = MutableStateFlow<PaymentMode?>(null)
    val daybookPaymentMode: StateFlow<PaymentMode?> = _daybookPaymentMode.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    val settings: StateFlow<BusinessSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BusinessSettings()
    )

    val allCustomers: StateFlow<List<CustomerSummary>> = repository.customerSummaries.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allPackages: StateFlow<List<CablePackageEntity>> = repository.allPackages.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allProductsServices: StateFlow<List<ProductServiceEntity>> = repository.allProductsServices.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val dashboardMetrics: StateFlow<DashboardMetrics> = repository.dashboardMetrics.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardMetrics()
    )

    val filteredCustomers: StateFlow<List<CustomerSummary>> = combine(
        repository.customerSummaries,
        _searchQuery,
        _customerFilter
    ) { list, query, filter ->
        val q = query.trim().lowercase()
        list.filter { summary ->
            val matchesFilter = when (filter) {
                CustomerFilter.ALL -> true
                CustomerFilter.DUE_PENDING -> summary.balance > 0.005
                CustomerFilter.ADVANCE_PAID -> summary.balance < -0.005
                CustomerFilter.INACTIVE_STB -> summary.hasInactiveOrFaultyStb
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) return@filter true

            summary.customer.name.lowercase().contains(q) ||
                summary.customer.phone.lowercase().contains(q) ||
                summary.customer.area.lowercase().contains(q) ||
                summary.customer.notes.lowercase().contains(q) ||
                summary.stbs.any { stb ->
                    stb.stbNumber.lowercase().contains(q) ||
                        stb.viewingCardNumber.lowercase().contains(q) ||
                        stb.providerName.lowercase().contains(q) ||
                        stb.packageName.lowercase().contains(q)
                }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val bulkBillingPreview: StateFlow<List<BulkBillingPreviewItem>> = _selectedBillingMonth
        .flatMapLatest { monthKey -> repository.observeBulkBillingPreview(monthKey) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val filteredDaybook: StateFlow<List<DaybookEntry>> = combine(
        repository.daybookEntries,
        _daybookRange,
        _daybookTypeFilter,
        _daybookPaymentMode
    ) { entries, range, typeFilter, modeFilter ->
        val cutoff = when (range) {
            DaybookRange.TODAY -> FormatUtils.startOfTodayMillis()
            DaybookRange.WEEK -> FormatUtils.startOfWeekMillis()
            DaybookRange.MONTH -> FormatUtils.startOfMonthMillis()
            DaybookRange.ALL -> 0L
        }
        entries.filter { entry ->
            val tx = entry.transaction
            val matchesTime = tx.transactionDate >= cutoff
            val matchesType = when (typeFilter) {
                DaybookTypeFilter.ALL -> true
                DaybookTypeFilter.PAYMENTS -> tx.type == TransactionType.PAYMENT
                DaybookTypeFilter.BILLS -> tx.type == TransactionType.BILL
            }
            val matchesMode = modeFilter == null || tx.paymentMode == modeFilter
            matchesTime && matchesType && matchesMode
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCustomerFilter(filter: CustomerFilter) {
        _customerFilter.value = filter
    }

    fun setSelectedBillingMonth(monthKey: String) {
        _selectedBillingMonth.value = monthKey
    }

    fun setDaybookRange(range: DaybookRange) {
        _daybookRange.value = range
    }

    fun setDaybookTypeFilter(filter: DaybookTypeFilter) {
        _daybookTypeFilter.value = filter
    }

    fun setDaybookPaymentMode(mode: PaymentMode?) {
        _daybookPaymentMode.value = mode
    }

    fun observeCustomerSummary(customerId: Long): Flow<CustomerSummary?> =
        repository.observeCustomerSummary(customerId)

    fun observeCustomerTimeline(customerId: Long): Flow<List<LedgerTimelineEntry>> =
        repository.observeCustomerTimeline(customerId)

    fun createCustomerWithStbs(
        name: String,
        phone: String,
        area: String,
        notes: String,
        stbs: List<StbConnectionEntity>,
        openingDue: Double,
        onCreated: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val id = repository.createCustomerWithStbs(name, phone, area, notes, stbs, openingDue)
            _toastEvents.tryEmit("Customer \"$name\" saved")
            onCreated(id)
        }
    }

    fun updateCustomer(customer: CustomerEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateCustomer(customer)
            _toastEvents.tryEmit("Customer profile updated")
            onDone()
        }
    }

    fun deleteCustomer(customerId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCustomer(customerId)
            _toastEvents.tryEmit("Customer deleted")
            onDone()
        }
    }

    fun saveStb(stb: StbConnectionEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveStb(stb)
            _toastEvents.tryEmit(if (stb.id == 0L) "Set-Top Box added" else "Set-Top Box updated")
            onDone()
        }
    }

    fun deleteStb(stbId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteStb(stbId)
            _toastEvents.tryEmit("Set-Top Box removed")
            onDone()
        }
    }

    fun saveTransaction(tx: LedgerTransactionEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveTransaction(tx)
            val label = if (tx.id == 0L) {
                if (tx.type == TransactionType.PAYMENT) "Payment recorded" else "Bill added"
            } else {
                "Entry updated & balance recalculated"
            }
            _toastEvents.tryEmit(label)
            onDone()
        }
    }

    fun deleteTransaction(txId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteTransaction(txId)
            _toastEvents.tryEmit("Entry deleted & balance recalculated")
            onDone()
        }
    }

    fun savePackage(pkg: CablePackageEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.savePackage(pkg)
            _toastEvents.tryEmit(if (pkg.id == 0L) "Package \"${pkg.name}\" added" else "Package updated")
            onDone()
        }
    }

    fun deletePackage(packageId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deletePackage(packageId)
            _toastEvents.tryEmit("Package deleted")
            onDone()
        }
    }

    fun saveProductService(item: ProductServiceEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveProductService(item)
            _toastEvents.tryEmit(if (item.id == 0L) "\"${item.name}\" added" else "\"${item.name}\" updated")
            onDone()
        }
    }

    fun deleteProductService(itemId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteProductService(itemId)
            _toastEvents.tryEmit("Item deleted")
            onDone()
        }
    }

    fun billCatalogItemToCustomer(
        item: ProductServiceEntity,
        summary: CustomerSummary,
        quantity: Int,
        totalAmount: Double,
        note: String
    ) {
        viewModelScope.launch {
            val firstStb = summary.stbs.firstOrNull()
            repository.saveTransaction(
                LedgerTransactionEntity(
                    customerId = summary.customer.id,
                    stbId = firstStb?.id,
                    stbNumberSnapshot = firstStb?.stbNumber.orEmpty(),
                    vcNumberSnapshot = firstStb?.viewingCardNumber.orEmpty(),
                    type = TransactionType.BILL,
                    amount = totalAmount,
                    paymentMode = PaymentMode.OTHER,
                    billingMonth = FormatUtils.currentBillingMonthKey(),
                    note = note.ifBlank { "${item.name} x$quantity" },
                    transactionDate = System.currentTimeMillis()
                )
            )
            if (item.itemType == com.example.data.local.CatalogItemType.PRODUCT && item.stockQty > 0) {
                val updatedStock = (item.stockQty - quantity).coerceAtLeast(0)
                repository.saveProductService(item.copy(stockQty = updatedStock))
            }
            _toastEvents.tryEmit("Billed ${FormatUtils.formatRupees(totalAmount)} to ${summary.customer.name}")
        }
    }

    fun runBulkBilling(selectedItems: List<BulkBillingPreviewItem>) {
        viewModelScope.launch {
            val monthKey = _selectedBillingMonth.value
            val display = FormatUtils.formatBillingMonthDisplay(monthKey)
            val count = repository.generateBulkBills(monthKey, display, selectedItems)
            if (count > 0) {
                _toastEvents.tryEmit("Generated $count monthly bills for $display")
            } else {
                _toastEvents.tryEmit("All selected active STBs are already billed for $display")
            }
        }
    }

    fun updateBusinessSettings(
        businessName: String,
        businessPhone: String,
        businessAddress: String,
        receiptFooter: String
    ) {
        viewModelScope.launch {
            settingsRepository.updateBusinessSettings(businessName, businessPhone, businessAddress, receiptFooter)
            _toastEvents.tryEmit("Business settings saved")
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            settingsRepository.setLanguage(language)
        }
    }

    fun exportJsonBackupToUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val snap = repository.getAllSnapshot()
                    val json = BackupRestoreManager.exportToJson(
                        settings = settings.value,
                        customers = snap.customers,
                        stbs = snap.stbs,
                        transactions = snap.transactions,
                        packages = snap.packages,
                        productsServices = snap.productsServices
                    )
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot write to selected file")
                    snap
                }
            }
            result.onSuccess { snap ->
                _toastEvents.tryEmit("Backup exported (${snap.customers.size} customers, ${snap.packages.size} packs, ${snap.productsServices.size} items)")
            }.onFailure { err ->
                _toastEvents.tryEmit("Backup failed: ${err.message}")
            }
        }
    }

    fun restoreJsonBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val jsonStr = getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Cannot read selected file")
                    val payload = BackupRestoreManager.parseBackupJson(jsonStr)
                    repository.restoreDatabase(
                        customers = payload.customers,
                        stbs = payload.stbs,
                        transactions = payload.transactions,
                        packages = payload.packages,
                        productsServices = payload.productsServices
                    )
                    if (!payload.businessName.isNullOrBlank()) {
                        settingsRepository.updateBusinessSettings(
                            businessName = payload.businessName,
                            businessPhone = payload.businessPhone.orEmpty(),
                            businessAddress = payload.businessAddress.orEmpty(),
                            receiptFooter = payload.receiptFooter ?: settings.value.receiptFooter
                        )
                    }
                    payload
                }
            }
            result.onSuccess { payload ->
                _toastEvents.tryEmit("Restored ${payload.customers.size} customers, ${payload.packages.size} packs, ${payload.transactions.size} entries")
            }.onFailure { err ->
                _toastEvents.tryEmit("Restore failed: ${err.message}")
            }
        }
    }

    fun exportCustomersCsvToUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val csv = BackupRestoreManager.exportCustomersCsv(allCustomers.value)
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot write CSV file")
                }
            }
            result.onSuccess {
                _toastEvents.tryEmit("Customers CSV exported")
            }.onFailure {
                _toastEvents.tryEmit("CSV export failed: ${it.message}")
            }
        }
    }

    fun exportDaybookCsvToUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val csv = BackupRestoreManager.exportDaybookCsv(filteredDaybook.value)
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot write CSV file")
                }
            }
            result.onSuccess {
                _toastEvents.tryEmit("Daybook CSV exported")
            }.onFailure {
                _toastEvents.tryEmit("CSV export failed: ${it.message}")
            }
        }
    }
}
