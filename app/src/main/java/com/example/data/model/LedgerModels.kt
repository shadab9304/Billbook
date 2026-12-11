package com.example.data.model

import com.example.data.local.CustomerEntity
import com.example.data.local.LedgerTransactionEntity
import com.example.data.local.StbConnectionEntity
import com.example.data.local.StbStatus
import com.example.data.local.TransactionType

enum class AppLanguage(val displayName: String) {
    ENGLISH("English"),
    HINGLISH("हिन्दी / Hinglish")
}

data class BusinessSettings(
    val businessName: String = "Khancable Billing book",
    val businessPhone: String = "",
    val businessAddress: String = "",
    val receiptFooter: String = "Thank you for your payment!",
    val language: AppLanguage = AppLanguage.ENGLISH
)

data class CustomerSummary(
    val customer: CustomerEntity,
    val stbs: List<StbConnectionEntity>,
    val totalBilled: Double,
    val totalPaid: Double,
    /** Positive = Due (Customer owes you), Negative = Advance (You owe customer), 0 = Settled */
    val balance: Double,
    val lastTransactionAt: Long?,
    val transactionCount: Int
) {
    val activeStbCount: Int get() = stbs.count { it.status == StbStatus.ACTIVE }
    val hasInactiveOrFaultyStb: Boolean get() = stbs.any { it.status != StbStatus.ACTIVE }
    val totalMonthlyRent: Double get() = stbs.filter { it.status == StbStatus.ACTIVE }.sumOf { it.monthlyCharge }
}

data class LedgerTimelineEntry(
    val transaction: LedgerTransactionEntity,
    val runningBalance: Double
)

data class DashboardMetrics(
    val totalReceivable: Double = 0.0,
    val totalPayableAdvance: Double = 0.0,
    val activeConnections: Int = 0,
    val totalConnections: Int = 0,
    val totalCustomers: Int = 0,
    val monthlyExpectedBilling: Double = 0.0
)

data class BulkBillingPreviewItem(
    val customer: CustomerEntity,
    val stb: StbConnectionEntity,
    val alreadyBilledForMonth: Boolean,
    val currentCustomerBalance: Double
)

data class DaybookEntry(
    val transaction: LedgerTransactionEntity,
    val customerName: String,
    val customerArea: String,
    val customerPhone: String
)

fun computeRunningTimeline(transactionsAsc: List<LedgerTransactionEntity>): List<LedgerTimelineEntry> {
    var running = 0.0
    return transactionsAsc.map { tx ->
        running += if (tx.type == TransactionType.BILL) tx.amount else -tx.amount
        LedgerTimelineEntry(transaction = tx, runningBalance = running)
    }
}
