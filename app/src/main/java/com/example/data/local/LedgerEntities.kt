package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

enum class StbStatus(val labelEn: String, val labelHi: String) {
    ACTIVE("Active", "Chalu (Active)"),
    SUSPENDED("Suspended", "Band (Suspended)"),
    FAULTY("Faulty", "Kharab (Faulty)")
}

enum class TransactionType(val labelEn: String, val labelHi: String) {
    BILL("Monthly Bill / Charge", "Bill / Udhar (+)"),
    PAYMENT("Payment Received", "Jama / Payment (-)")
}

enum class PaymentMode(val labelEn: String, val labelHi: String) {
    CASH("Cash", "Cash (Nagad)"),
    UPI("UPI", "UPI"),
    BANK_TRANSFER("Bank Transfer", "Bank Transfer"),
    OTHER("Other", "Anya (Other)"),
    AUTO_BILL("Monthly Bill", "Masik Bill")
}

enum class CatalogItemType(val labelEn: String, val labelHi: String) {
    PRODUCT("Product", "Product (Saman)"),
    SERVICE("Service", "Service (Seva)")
}

@Entity(
    tableName = "customers",
    indices = [Index(value = ["name"]), Index(value = ["phone"]), Index(value = ["area"])]
)
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val phone: String = "",
    val area: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "stb_connections",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["customerId"]),
        Index(value = ["stbNumber"]),
        Index(value = ["viewingCardNumber"])
    ]
)
data class StbConnectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val customerId: Long,
    val stbNumber: String = "",
    val viewingCardNumber: String = "",
    val providerName: String = "RM",
    val packageName: String = "Standard Pack",
    val monthlyCharge: Double = 250.0,
    val status: StbStatus = StbStatus.ACTIVE,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ledger_transactions",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["customerId"]),
        Index(value = ["stbId"]),
        Index(value = ["billingMonth"]),
        Index(value = ["transactionDate"])
    ]
)
data class LedgerTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val customerId: Long,
    val stbId: Long? = null,
    val stbNumberSnapshot: String = "",
    val vcNumberSnapshot: String = "",
    val type: TransactionType,
    val amount: Double,
    val paymentMode: PaymentMode = PaymentMode.CASH,
    val billingMonth: String = "",
    val receiptNumber: String = "",
    val note: String = "",
    val transactionDate: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cable_packages",
    indices = [Index(value = ["name"]), Index(value = ["providerName"])]
)
data class CablePackageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val providerName: String = "RM",
    val monthlyPrice: Double = 250.0,
    val channelInfo: String = "",
    val description: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "products_services",
    indices = [Index(value = ["name"]), Index(value = ["itemType"])]
)
data class ProductServiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val itemType: CatalogItemType = CatalogItemType.PRODUCT,
    val price: Double = 0.0,
    val unit: String = "pcs",
    val stockQty: Int = 0,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

class LedgerTypeConverters {
    @TypeConverter
    fun fromStbStatus(status: StbStatus): String = status.name

    @TypeConverter
    fun toStbStatus(value: String): StbStatus =
        runCatching { StbStatus.valueOf(value) }.getOrDefault(StbStatus.ACTIVE)

    @TypeConverter
    fun fromTransactionType(type: TransactionType): String = type.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType =
        runCatching { TransactionType.valueOf(value) }.getOrDefault(TransactionType.BILL)

    @TypeConverter
    fun fromPaymentMode(mode: PaymentMode): String = mode.name

    @TypeConverter
    fun toPaymentMode(value: String): PaymentMode =
        runCatching { PaymentMode.valueOf(value) }.getOrDefault(PaymentMode.CASH)

    @TypeConverter
    fun fromCatalogItemType(type: CatalogItemType): String = type.name

    @TypeConverter
    fun toCatalogItemType(value: String): CatalogItemType =
        runCatching { CatalogItemType.valueOf(value) }.getOrDefault(CatalogItemType.PRODUCT)
}
