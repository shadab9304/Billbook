package com.example.data.repository

import com.example.data.local.CablePackageEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.LedgerDao
import com.example.data.local.LedgerTransactionEntity
import com.example.data.local.PaymentMode
import com.example.data.local.ProductServiceEntity
import com.example.data.local.StbConnectionEntity
import com.example.data.local.StbStatus
import com.example.data.local.TransactionType
import com.example.data.model.BulkBillingPreviewItem
import com.example.data.model.CustomerSummary
import com.example.data.model.DashboardMetrics
import com.example.data.model.DaybookEntry
import com.example.data.model.LedgerTimelineEntry
import com.example.data.model.computeRunningTimeline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class FullDatabaseSnapshot(
    val customers: List<CustomerEntity>,
    val stbs: List<StbConnectionEntity>,
    val transactions: List<LedgerTransactionEntity>,
    val packages: List<CablePackageEntity>,
    val productsServices: List<ProductServiceEntity>
)

class LedgerRepository(private val dao: LedgerDao) {

    val allPackages: Flow<List<CablePackageEntity>> = dao.observeAllPackages()

    val allProductsServices: Flow<List<ProductServiceEntity>> = dao.observeAllProductsServices()

    val customerSummaries: Flow<List<CustomerSummary>> = combine(
        dao.observeAllCustomers(),
        dao.observeAllStbs(),
        dao.observeAllTransactions()
    ) { customers, stbs, transactions ->
        val stbsByCustomer = stbs.groupBy { it.customerId }
        val txByCustomer = transactions.groupBy { it.customerId }

        customers.map { customer ->
            val customerStbs = stbsByCustomer[customer.id].orEmpty()
            val customerTxs = txByCustomer[customer.id].orEmpty()
            val totalBilled = customerTxs.filter { it.type == TransactionType.BILL }.sumOf { it.amount }
            val totalPaid = customerTxs.filter { it.type == TransactionType.PAYMENT }.sumOf { it.amount }
            val lastTx = customerTxs.maxOfOrNull { it.transactionDate }
            CustomerSummary(
                customer = customer,
                stbs = customerStbs,
                totalBilled = totalBilled,
                totalPaid = totalPaid,
                balance = totalBilled - totalPaid,
                lastTransactionAt = lastTx,
                transactionCount = customerTxs.size
            )
        }
    }

    val dashboardMetrics: Flow<DashboardMetrics> = customerSummaries.map { summaries ->
        var receivable = 0.0
        var payableAdvance = 0.0
        var activeConns = 0
        var totalConns = 0
        var monthlyExpected = 0.0

        summaries.forEach { s ->
            if (s.balance > 0.005) {
                receivable += s.balance
            } else if (s.balance < -0.005) {
                payableAdvance += abs(s.balance)
            }
            activeConns += s.activeStbCount
            totalConns += s.stbs.size
            monthlyExpected += s.totalMonthlyRent
        }

        DashboardMetrics(
            totalReceivable = receivable,
            totalPayableAdvance = payableAdvance,
            activeConnections = activeConns,
            totalConnections = totalConns,
            totalCustomers = summaries.size,
            monthlyExpectedBilling = monthlyExpected
        )
    }

    val daybookEntries: Flow<List<DaybookEntry>> = combine(
        dao.observeAllTransactions(),
        dao.observeAllCustomers()
    ) { txs, customers ->
        val customerMap = customers.associateBy { it.id }
        txs.map { tx ->
            val cust = customerMap[tx.customerId]
            DaybookEntry(
                transaction = tx,
                customerName = cust?.name ?: "Unknown Customer",
                customerArea = cust?.area.orEmpty(),
                customerPhone = cust?.phone.orEmpty()
            )
        }
    }

    fun observeCustomerSummary(customerId: Long): Flow<CustomerSummary?> =
        customerSummaries.map { list -> list.firstOrNull { it.customer.id == customerId } }

    fun observeCustomerTimeline(customerId: Long): Flow<List<LedgerTimelineEntry>> =
        dao.observeTransactionsForCustomer(customerId).map { txsAsc ->
            computeRunningTimeline(txsAsc)
        }

    fun observeBulkBillingPreview(billingMonth: String): Flow<List<BulkBillingPreviewItem>> = combine(
        customerSummaries,
        dao.observeAllTransactions()
    ) { summaries, allTxs ->
        val billedStbIds = allTxs
            .filter { it.type == TransactionType.BILL && it.billingMonth == billingMonth && it.stbId != null }
            .mapNotNull { it.stbId }
            .toSet()

        val billedCustomerIdsWithoutStb = allTxs
            .filter { it.type == TransactionType.BILL && it.billingMonth == billingMonth && it.stbId == null }
            .map { it.customerId }
            .toSet()

        summaries.flatMap { summary ->
            summary.stbs
                .filter { it.status == StbStatus.ACTIVE }
                .map { stb ->
                    BulkBillingPreviewItem(
                        customer = summary.customer,
                        stb = stb,
                        alreadyBilledForMonth = (stb.id in billedStbIds) || (summary.customer.id in billedCustomerIdsWithoutStb),
                        currentCustomerBalance = summary.balance
                    )
                }
        }
    }

    suspend fun createCustomerWithStbs(
        name: String,
        phone: String,
        area: String,
        notes: String,
        stbs: List<StbConnectionEntity>,
        openingDue: Double = 0.0
    ): Long {
        val now = System.currentTimeMillis()
        val customer = CustomerEntity(
            name = name.trim(),
            phone = phone.trim(),
            area = area.trim(),
            notes = notes.trim(),
            createdAt = now,
            updatedAt = now
        )
        return dao.insertCustomerWithStbs(customer, stbs, openingDue)
    }

    suspend fun updateCustomer(customer: CustomerEntity) {
        dao.updateCustomer(customer.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteCustomer(customerId: Long) {
        dao.deleteCustomerById(customerId)
    }

    suspend fun saveStb(stb: StbConnectionEntity): Long {
        val now = System.currentTimeMillis()
        return if (stb.id == 0L) {
            dao.insertStb(stb.copy(createdAt = now, updatedAt = now))
        } else {
            dao.updateStb(stb.copy(updatedAt = now))
            stb.id
        }
    }

    suspend fun deleteStb(stbId: Long) {
        dao.deleteStbById(stbId)
    }

    suspend fun saveTransaction(tx: LedgerTransactionEntity): Long {
        val now = System.currentTimeMillis()
        val receipt = tx.receiptNumber.ifBlank {
            val stamp = SimpleDateFormat("yyMMdd-HHmm", Locale.US).format(Date(now))
            val prefix = if (tx.type == TransactionType.PAYMENT) "RCP" else "BIL"
            "$prefix-$stamp"
        }
        return if (tx.id == 0L) {
            dao.insertTransaction(tx.copy(receiptNumber = receipt, createdAt = now, updatedAt = now))
        } else {
            dao.updateTransaction(tx.copy(receiptNumber = receipt, updatedAt = now))
            tx.id
        }
    }

    suspend fun deleteTransaction(txId: Long) {
        dao.deleteTransactionById(txId)
    }

    suspend fun savePackage(pkg: CablePackageEntity): Long {
        val now = System.currentTimeMillis()
        return if (pkg.id == 0L) {
            dao.insertPackage(pkg.copy(createdAt = now, updatedAt = now))
        } else {
            dao.updatePackage(pkg.copy(updatedAt = now))
            pkg.id
        }
    }

    suspend fun deletePackage(packageId: Long) {
        dao.deletePackageById(packageId)
    }

    suspend fun saveProductService(item: ProductServiceEntity): Long {
        val now = System.currentTimeMillis()
        return if (item.id == 0L) {
            dao.insertProductService(item.copy(createdAt = now, updatedAt = now))
        } else {
            dao.updateProductService(item.copy(updatedAt = now))
            item.id
        }
    }

    suspend fun deleteProductService(itemId: Long) {
        dao.deleteProductServiceById(itemId)
    }

    suspend fun generateBulkBills(
        billingMonth: String,
        billingMonthDisplay: String,
        selectedItems: List<BulkBillingPreviewItem>
    ): Int {
        val existingBills = dao.getMonthlyBillsForMonth(billingMonth)
        val alreadyBilledStbIds = existingBills.mapNotNull { it.stbId }.toSet()
        val now = System.currentTimeMillis()
        val monthShort = billingMonth.replace("-", "")

        val toInsert = selectedItems
            .filter { it.stb.status == StbStatus.ACTIVE && it.stb.monthlyCharge > 0.0 && it.stb.id !in alreadyBilledStbIds }
            .mapIndexed { idx, item ->
                LedgerTransactionEntity(
                    customerId = item.customer.id,
                    stbId = item.stb.id,
                    stbNumberSnapshot = item.stb.stbNumber,
                    vcNumberSnapshot = item.stb.viewingCardNumber,
                    type = TransactionType.BILL,
                    amount = item.stb.monthlyCharge,
                    paymentMode = PaymentMode.AUTO_BILL,
                    billingMonth = billingMonth,
                    receiptNumber = "MB-$monthShort-${String.format(Locale.US, "%03d", idx + 1)}",
                    note = "${item.stb.providerName} ${item.stb.packageName} — $billingMonthDisplay Bill",
                    transactionDate = now,
                    createdAt = now,
                    updatedAt = now
                )
            }

        if (toInsert.isNotEmpty()) {
            dao.insertTransactions(toInsert)
        }
        return toInsert.size
    }

    suspend fun getAllSnapshot(): FullDatabaseSnapshot {
        return FullDatabaseSnapshot(
            customers = dao.getAllCustomersSnapshot(),
            stbs = dao.getAllStbsSnapshot(),
            transactions = dao.getAllTransactionsSnapshot(),
            packages = dao.getAllPackagesSnapshot(),
            productsServices = dao.getAllProductsServicesSnapshot()
        )
    }

    suspend fun restoreDatabase(
        customers: List<CustomerEntity>,
        stbs: List<StbConnectionEntity>,
        transactions: List<LedgerTransactionEntity>,
        packages: List<CablePackageEntity>,
        productsServices: List<ProductServiceEntity>
    ) {
        dao.replaceEntireDatabase(customers, stbs, transactions, packages, productsServices)
    }
}
