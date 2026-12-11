package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerDao {
    // --- Customers ---
    @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE ASC")
    fun observeAllCustomers(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE id = :customerId")
    fun observeCustomerById(customerId: Long): Flow<CustomerEntity?>

    @Query("SELECT * FROM customers WHERE id = :customerId")
    suspend fun getCustomerById(customerId: Long): CustomerEntity?

    @Query("SELECT * FROM customers ORDER BY id ASC")
    suspend fun getAllCustomersSnapshot(): List<CustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Delete
    suspend fun deleteCustomer(customer: CustomerEntity)

    @Query("DELETE FROM customers WHERE id = :customerId")
    suspend fun deleteCustomerById(customerId: Long)

    // --- STB Connections ---
    @Query("SELECT * FROM stb_connections ORDER BY id ASC")
    fun observeAllStbs(): Flow<List<StbConnectionEntity>>

    @Query("SELECT * FROM stb_connections WHERE customerId = :customerId ORDER BY id ASC")
    fun observeStbsForCustomer(customerId: Long): Flow<List<StbConnectionEntity>>

    @Query("SELECT * FROM stb_connections ORDER BY id ASC")
    suspend fun getAllStbsSnapshot(): List<StbConnectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStb(stb: StbConnectionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStbs(stbs: List<StbConnectionEntity>)

    @Update
    suspend fun updateStb(stb: StbConnectionEntity)

    @Delete
    suspend fun deleteStb(stb: StbConnectionEntity)

    @Query("DELETE FROM stb_connections WHERE id = :stbId")
    suspend fun deleteStbById(stbId: Long)

    // --- Ledger Transactions ---
    @Query("SELECT * FROM ledger_transactions ORDER BY transactionDate DESC, id DESC")
    fun observeAllTransactions(): Flow<List<LedgerTransactionEntity>>

    @Query("SELECT * FROM ledger_transactions WHERE customerId = :customerId ORDER BY transactionDate ASC, id ASC")
    fun observeTransactionsForCustomer(customerId: Long): Flow<List<LedgerTransactionEntity>>

    @Query("SELECT * FROM ledger_transactions ORDER BY transactionDate ASC, id ASC")
    suspend fun getAllTransactionsSnapshot(): List<LedgerTransactionEntity>

    @Query("SELECT * FROM ledger_transactions WHERE id = :txId")
    suspend fun getTransactionById(txId: Long): LedgerTransactionEntity?

    @Query("SELECT * FROM ledger_transactions WHERE type = 'BILL' AND billingMonth = :billingMonth")
    suspend fun getMonthlyBillsForMonth(billingMonth: String): List<LedgerTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: LedgerTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<LedgerTransactionEntity>)

    @Update
    suspend fun updateTransaction(transaction: LedgerTransactionEntity)

    @Delete
    suspend fun deleteTransaction(transaction: LedgerTransactionEntity)

    @Query("DELETE FROM ledger_transactions WHERE id = :txId")
    suspend fun deleteTransactionById(txId: Long)

    // --- Cable Packages ---
    @Query("SELECT * FROM cable_packages ORDER BY isActive DESC, name COLLATE NOCASE ASC")
    fun observeAllPackages(): Flow<List<CablePackageEntity>>

    @Query("SELECT * FROM cable_packages ORDER BY id ASC")
    suspend fun getAllPackagesSnapshot(): List<CablePackageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPackage(pkg: CablePackageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPackages(packages: List<CablePackageEntity>)

    @Update
    suspend fun updatePackage(pkg: CablePackageEntity)

    @Query("DELETE FROM cable_packages WHERE id = :packageId")
    suspend fun deletePackageById(packageId: Long)

    @Query("DELETE FROM cable_packages")
    suspend fun clearAllPackages()

    // --- Products & Services ---
    @Query("SELECT * FROM products_services ORDER BY itemType ASC, name COLLATE NOCASE ASC")
    fun observeAllProductsServices(): Flow<List<ProductServiceEntity>>

    @Query("SELECT * FROM products_services ORDER BY id ASC")
    suspend fun getAllProductsServicesSnapshot(): List<ProductServiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProductService(item: ProductServiceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProductsServices(items: List<ProductServiceEntity>)

    @Update
    suspend fun updateProductService(item: ProductServiceEntity)

    @Query("DELETE FROM products_services WHERE id = :itemId")
    suspend fun deleteProductServiceById(itemId: Long)

    @Query("DELETE FROM products_services")
    suspend fun clearAllProductsServices()

    // --- Atomic Restore Helpers ---
    @Query("DELETE FROM ledger_transactions")
    suspend fun clearAllTransactions()

    @Query("DELETE FROM stb_connections")
    suspend fun clearAllStbs()

    @Query("DELETE FROM customers")
    suspend fun clearAllCustomers()

    @Transaction
    suspend fun replaceEntireDatabase(
        customers: List<CustomerEntity>,
        stbs: List<StbConnectionEntity>,
        transactions: List<LedgerTransactionEntity>,
        packages: List<CablePackageEntity>,
        productsServices: List<ProductServiceEntity>
    ) {
        clearAllTransactions()
        clearAllStbs()
        clearAllCustomers()
        clearAllPackages()
        clearAllProductsServices()
        customers.forEach { insertCustomer(it) }
        insertStbs(stbs)
        insertTransactions(transactions)
        if (packages.isNotEmpty()) insertPackages(packages)
        if (productsServices.isNotEmpty()) insertProductsServices(productsServices)
    }

    @Transaction
    suspend fun insertCustomerWithStbs(
        customer: CustomerEntity,
        stbs: List<StbConnectionEntity>,
        openingDue: Double
    ): Long {
        val customerId = insertCustomer(customer)
        val savedStbs = stbs.map { it.copy(customerId = customerId) }
        val firstStb = savedStbs.firstOrNull()
        val insertedStbIds = savedStbs.map { insertStb(it) }
        if (openingDue != 0.0) {
            val isDue = openingDue > 0.0
            insertTransaction(
                LedgerTransactionEntity(
                    customerId = customerId,
                    stbId = insertedStbIds.firstOrNull(),
                    stbNumberSnapshot = firstStb?.stbNumber.orEmpty(),
                    vcNumberSnapshot = firstStb?.viewingCardNumber.orEmpty(),
                    type = if (isDue) TransactionType.BILL else TransactionType.PAYMENT,
                    amount = kotlin.math.abs(openingDue),
                    paymentMode = if (isDue) PaymentMode.AUTO_BILL else PaymentMode.CASH,
                    billingMonth = "",
                    receiptNumber = "OB-${customerId}",
                    note = if (isDue) "Opening Balance (Previous Due)" else "Opening Balance (Advance)",
                    transactionDate = System.currentTimeMillis()
                )
            )
        }
        return customerId
    }
}
