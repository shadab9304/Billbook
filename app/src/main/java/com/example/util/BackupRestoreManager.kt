package com.example.util

import com.example.data.local.CablePackageEntity
import com.example.data.local.CatalogItemType
import com.example.data.local.CustomerEntity
import com.example.data.local.LedgerTransactionEntity
import com.example.data.local.PaymentMode
import com.example.data.local.ProductServiceEntity
import com.example.data.local.StbConnectionEntity
import com.example.data.local.StbStatus
import com.example.data.local.TransactionType
import com.example.data.model.BusinessSettings
import com.example.data.model.CustomerSummary
import com.example.data.model.DaybookEntry
import com.example.data.model.LedgerTimelineEntry
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val businessName: String?,
    val businessPhone: String?,
    val businessAddress: String?,
    val receiptFooter: String?,
    val customers: List<CustomerEntity>,
    val stbs: List<StbConnectionEntity>,
    val transactions: List<LedgerTransactionEntity>,
    val packages: List<CablePackageEntity> = emptyList(),
    val productsServices: List<ProductServiceEntity> = emptyList()
)

object BackupRestoreManager {

    fun exportToJson(
        settings: BusinessSettings,
        customers: List<CustomerEntity>,
        stbs: List<StbConnectionEntity>,
        transactions: List<LedgerTransactionEntity>,
        packages: List<CablePackageEntity> = emptyList(),
        productsServices: List<ProductServiceEntity> = emptyList()
    ): String {
        val root = JSONObject()
        root.put("app", "Khancable Billing book")
        root.put("schemaVersion", 2)
        root.put("exportedAt", System.currentTimeMillis())

        val settingsObj = JSONObject().apply {
            put("businessName", settings.businessName)
            put("businessPhone", settings.businessPhone)
            put("businessAddress", settings.businessAddress)
            put("receiptFooter", settings.receiptFooter)
        }
        root.put("settings", settingsObj)

        val custArray = JSONArray()
        customers.forEach { c ->
            custArray.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("phone", c.phone)
                put("area", c.area)
                put("notes", c.notes)
                put("createdAt", c.createdAt)
                put("updatedAt", c.updatedAt)
            })
        }
        root.put("customers", custArray)

        val stbArray = JSONArray()
        stbs.forEach { s ->
            stbArray.put(JSONObject().apply {
                put("id", s.id)
                put("customerId", s.customerId)
                put("stbNumber", s.stbNumber)
                put("viewingCardNumber", s.viewingCardNumber)
                put("providerName", s.providerName)
                put("packageName", s.packageName)
                put("monthlyCharge", s.monthlyCharge)
                put("status", s.status.name)
                put("notes", s.notes)
                put("createdAt", s.createdAt)
                put("updatedAt", s.updatedAt)
            })
        }
        root.put("stbs", stbArray)

        val txArray = JSONArray()
        transactions.forEach { t ->
            txArray.put(JSONObject().apply {
                put("id", t.id)
                put("customerId", t.customerId)
                put("stbId", t.stbId ?: JSONObject.NULL)
                put("stbNumberSnapshot", t.stbNumberSnapshot)
                put("vcNumberSnapshot", t.vcNumberSnapshot)
                put("type", t.type.name)
                put("amount", t.amount)
                put("paymentMode", t.paymentMode.name)
                put("billingMonth", t.billingMonth)
                put("receiptNumber", t.receiptNumber)
                put("note", t.note)
                put("transactionDate", t.transactionDate)
                put("createdAt", t.createdAt)
                put("updatedAt", t.updatedAt)
            })
        }
        root.put("transactions", txArray)

        val pkgArray = JSONArray()
        packages.forEach { p ->
            pkgArray.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("providerName", p.providerName)
                put("monthlyPrice", p.monthlyPrice)
                put("channelInfo", p.channelInfo)
                put("description", p.description)
                put("isActive", p.isActive)
                put("createdAt", p.createdAt)
                put("updatedAt", p.updatedAt)
            })
        }
        root.put("packages", pkgArray)

        val catalogArray = JSONArray()
        productsServices.forEach { item ->
            catalogArray.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("itemType", item.itemType.name)
                put("price", item.price)
                put("unit", item.unit)
                put("stockQty", item.stockQty)
                put("description", item.description)
                put("createdAt", item.createdAt)
                put("updatedAt", item.updatedAt)
            })
        }
        root.put("productsServices", catalogArray)

        return root.toString(2)
    }

    fun parseBackupJson(jsonString: String): BackupPayload {
        val root = JSONObject(jsonString)
        val settingsObj = root.optJSONObject("settings")

        val customers = mutableListOf<CustomerEntity>()
        val custArray = root.optJSONArray("customers") ?: JSONArray()
        for (i in 0 until custArray.length()) {
            val o = custArray.getJSONObject(i)
            customers.add(
                CustomerEntity(
                    id = o.getLong("id"),
                    name = o.optString("name", "Customer"),
                    phone = o.optString("phone", ""),
                    area = o.optString("area", ""),
                    notes = o.optString("notes", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }
        val validCustomerIds = customers.map { it.id }.toSet()

        val stbs = mutableListOf<StbConnectionEntity>()
        val stbArray = root.optJSONArray("stbs") ?: JSONArray()
        for (i in 0 until stbArray.length()) {
            val o = stbArray.getJSONObject(i)
            val customerId = o.getLong("customerId")
            if (customerId !in validCustomerIds) continue
            stbs.add(
                StbConnectionEntity(
                    id = o.getLong("id"),
                    customerId = customerId,
                    stbNumber = o.optString("stbNumber", ""),
                    viewingCardNumber = o.optString("viewingCardNumber", ""),
                    providerName = o.optString("providerName", "RM"),
                    packageName = o.optString("packageName", "Standard Pack"),
                    monthlyCharge = o.optDouble("monthlyCharge", 0.0),
                    status = runCatching { StbStatus.valueOf(o.optString("status", "ACTIVE")) }
                        .getOrDefault(StbStatus.ACTIVE),
                    notes = o.optString("notes", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        val transactions = mutableListOf<LedgerTransactionEntity>()
        val txArray = root.optJSONArray("transactions") ?: JSONArray()
        for (i in 0 until txArray.length()) {
            val o = txArray.getJSONObject(i)
            val customerId = o.getLong("customerId")
            if (customerId !in validCustomerIds) continue
            val stbId = if (o.isNull("stbId")) null else o.optLong("stbId")
            transactions.add(
                LedgerTransactionEntity(
                    id = o.getLong("id"),
                    customerId = customerId,
                    stbId = stbId,
                    stbNumberSnapshot = o.optString("stbNumberSnapshot", ""),
                    vcNumberSnapshot = o.optString("vcNumberSnapshot", ""),
                    type = runCatching { TransactionType.valueOf(o.optString("type", "BILL")) }
                        .getOrDefault(TransactionType.BILL),
                    amount = o.optDouble("amount", 0.0),
                    paymentMode = runCatching { PaymentMode.valueOf(o.optString("paymentMode", "CASH")) }
                        .getOrDefault(PaymentMode.CASH),
                    billingMonth = o.optString("billingMonth", ""),
                    receiptNumber = o.optString("receiptNumber", ""),
                    note = o.optString("note", ""),
                    transactionDate = o.optLong("transactionDate", System.currentTimeMillis()),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        val packages = mutableListOf<CablePackageEntity>()
        val pkgArray = root.optJSONArray("packages") ?: JSONArray()
        for (i in 0 until pkgArray.length()) {
            val o = pkgArray.getJSONObject(i)
            packages.add(
                CablePackageEntity(
                    id = o.optLong("id", 0L),
                    name = o.optString("name", "Standard Pack"),
                    providerName = o.optString("providerName", "RM"),
                    monthlyPrice = o.optDouble("monthlyPrice", 250.0),
                    channelInfo = o.optString("channelInfo", ""),
                    description = o.optString("description", ""),
                    isActive = o.optBoolean("isActive", true),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        val productsServices = mutableListOf<ProductServiceEntity>()
        val catalogArray = root.optJSONArray("productsServices") ?: JSONArray()
        for (i in 0 until catalogArray.length()) {
            val o = catalogArray.getJSONObject(i)
            productsServices.add(
                ProductServiceEntity(
                    id = o.optLong("id", 0L),
                    name = o.optString("name", "Item"),
                    itemType = runCatching { CatalogItemType.valueOf(o.optString("itemType", "PRODUCT")) }
                        .getOrDefault(CatalogItemType.PRODUCT),
                    price = o.optDouble("price", 0.0),
                    unit = o.optString("unit", "pcs"),
                    stockQty = o.optInt("stockQty", 0),
                    description = o.optString("description", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        return BackupPayload(
            businessName = settingsObj?.optString("businessName")?.takeIf { it.isNotBlank() },
            businessPhone = settingsObj?.optString("businessPhone"),
            businessAddress = settingsObj?.optString("businessAddress"),
            receiptFooter = settingsObj?.optString("receiptFooter")?.takeIf { it.isNotBlank() },
            customers = customers,
            stbs = stbs,
            transactions = transactions,
            packages = packages,
            productsServices = productsServices
        )
    }

    fun exportCustomersCsv(summaries: List<CustomerSummary>): String {
        val sb = StringBuilder()
        sb.appendLine("Customer ID,Name,Phone,Area/Colony,Active STBs,STB Numbers,Viewing Card Numbers,Providers,Monthly Rent (INR),Total Billed,Total Paid,Balance (+Due / -Advance),Notes")
        summaries.forEach { s ->
            val stbNos = s.stbs.joinToString(" | ") { it.stbNumber.ifBlank { "-" } }
            val vcNos = s.stbs.joinToString(" | ") { it.viewingCardNumber.ifBlank { "-" } }
            val providers = s.stbs.joinToString(" | ") { "${it.providerName} (${it.status.name})" }
            sb.appendLine(
                listOf(
                    s.customer.id.toString(),
                    csvEscape(s.customer.name),
                    csvEscape(s.customer.phone),
                    csvEscape(s.customer.area),
                    s.activeStbCount.toString(),
                    csvEscape(stbNos),
                    csvEscape(vcNos),
                    csvEscape(providers),
                    s.totalMonthlyRent.toString(),
                    s.totalBilled.toString(),
                    s.totalPaid.toString(),
                    s.balance.toString(),
                    csvEscape(s.customer.notes)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun exportDaybookCsv(entries: List<DaybookEntry>): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Receipt No,Customer Name,Phone,Area,STB No,Viewing Card No,Type,Amount (INR),Payment Mode,Billing Month,Note")
        entries.forEach { e ->
            val tx = e.transaction
            sb.appendLine(
                listOf(
                    csvEscape(FormatUtils.formatDateTime(tx.transactionDate)),
                    csvEscape(tx.receiptNumber),
                    csvEscape(e.customerName),
                    csvEscape(e.customerPhone),
                    csvEscape(e.customerArea),
                    csvEscape(tx.stbNumberSnapshot),
                    csvEscape(tx.vcNumberSnapshot),
                    csvEscape(tx.type.labelEn),
                    tx.amount.toString(),
                    csvEscape(tx.paymentMode.labelEn),
                    csvEscape(FormatUtils.formatBillingMonthDisplay(tx.billingMonth)),
                    csvEscape(tx.note)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun exportCustomerStatementCsv(
        summary: CustomerSummary,
        timeline: List<LedgerTimelineEntry>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Customer,${csvEscape(summary.customer.name)},Phone,${csvEscape(summary.customer.phone)},Area,${csvEscape(summary.customer.area)}")
        sb.appendLine("Date,Receipt No,Type,STB No,Viewing Card No,Billing Month,Payment Mode,Billed (+),Paid (-),Running Balance,Note")
        timeline.forEach { entry ->
            val tx = entry.transaction
            val billed = if (tx.type == TransactionType.BILL) tx.amount.toString() else ""
            val paid = if (tx.type == TransactionType.PAYMENT) tx.amount.toString() else ""
            sb.appendLine(
                listOf(
                    csvEscape(FormatUtils.formatDate(tx.transactionDate)),
                    csvEscape(tx.receiptNumber),
                    csvEscape(tx.type.labelEn),
                    csvEscape(tx.stbNumberSnapshot),
                    csvEscape(tx.vcNumberSnapshot),
                    csvEscape(FormatUtils.formatBillingMonthDisplay(tx.billingMonth)),
                    csvEscape(tx.paymentMode.labelEn),
                    billed,
                    paid,
                    entry.runningBalance.toString(),
                    csvEscape(tx.note)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun csvEscape(raw: String): String {
        val clean = raw.replace("\r\n", " ").replace("\n", " ")
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
