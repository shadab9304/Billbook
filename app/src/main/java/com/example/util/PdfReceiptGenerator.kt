package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.LedgerTransactionEntity
import com.example.data.local.StbConnectionEntity
import com.example.data.local.TransactionType
import com.example.data.model.BusinessSettings
import com.example.data.model.CustomerSummary
import com.example.data.model.DaybookEntry
import com.example.data.model.LedgerTimelineEntry
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

object PdfReceiptGenerator {

    private const val PAGE_WIDTH = 595 // A4 width in points
    private const val PAGE_HEIGHT = 842 // A4 height in points
    private const val MARGIN = 36f

    private val brandTeal = Color.parseColor("#0F4245")
    private val accentGold = Color.parseColor("#D99B26")
    private val greenText = Color.parseColor("#0D7A4F")
    private val greenSoft = Color.parseColor("#E6F6EF")
    private val redText = Color.parseColor("#C62828")
    private val redSoft = Color.parseColor("#FDECEC")
    private val slateText = Color.parseColor("#1E293B")
    private val mutedText = Color.parseColor("#64748B")
    private val dividerColor = Color.parseColor("#E2E8F0")
    private val rowTint = Color.parseColor("#F8FAFC")

    fun generateTransactionReceiptPdf(
        context: Context,
        settings: BusinessSettings,
        summary: CustomerSummary,
        transaction: LedgerTransactionEntity,
        runningBalanceAfter: Double,
        matchedStb: StbConnectionEntity?
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, 680, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val isPayment = transaction.type == TransactionType.PAYMENT

        // Header Banner
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = brandTeal }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 116f, headerPaint)

        val accentBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentGold }
        canvas.drawRect(0f, 112f, PAGE_WIDTH.toFloat(), 118f, accentBar)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 11f
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brandTeal
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        canvas.drawText(settings.businessName, MARGIN, 46f, titlePaint)
        val contactLine = listOf(settings.businessPhone, settings.businessAddress)
            .filter { it.isNotBlank() }
            .joinToString("  •  ")
        if (contactLine.isNotBlank()) {
            canvas.drawText(contactLine.take(68), MARGIN, 68f, subtitlePaint)
        }
        canvas.drawText("Cable TV & DTH Billing Receipt", MARGIN, 90f, subtitlePaint)

        // Pill badge on right
        val pillRect = RectF(PAGE_WIDTH - MARGIN - 150f, 34f, PAGE_WIDTH - MARGIN, 66f)
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(pillRect, 16f, 16f, pillBg)
        canvas.drawText(
            if (isPayment) "PAYMENT RECEIPT" else "BILL / INVOICE",
            pillRect.centerX(),
            54f,
            badgeTextPaint
        )

        var y = 148f

        // Receipt Meta Row
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateText
            textSize = 12.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val boldValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateText
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        canvas.drawText("RECEIPT NO.", MARGIN, y, labelPaint)
        canvas.drawText("DATE & TIME", PAGE_WIDTH / 2f, y, labelPaint)
        y += 18f
        canvas.drawText(transaction.receiptNumber.ifBlank { "#${transaction.id}" }, MARGIN, y, boldValuePaint)
        canvas.drawText(FormatUtils.formatDateTime(transaction.transactionDate), PAGE_WIDTH / 2f, y, boldValuePaint)

        y += 26f
        drawDivider(canvas, y)
        y += 24f

        // Customer & STB Box
        val infoRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 132f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rowTint }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(infoRect, 10f, 10f, cardPaint)
        canvas.drawRoundRect(infoRect, 10f, 10f, borderPaint)

        val col1 = MARGIN + 16f
        val col2 = PAGE_WIDTH / 2f + 8f
        var iy = y + 24f

        canvas.drawText("CUSTOMER DETAILS", col1, iy, labelPaint)
        canvas.drawText("SET-TOP BOX & VIEWING CARD", col2, iy, labelPaint)
        iy += 20f
        canvas.drawText(summary.customer.name.take(30), col1, iy, boldValuePaint)
        val stbNo = transaction.stbNumberSnapshot.ifBlank { matchedStb?.stbNumber ?: summary.stbs.firstOrNull()?.stbNumber ?: "—" }
        canvas.drawText("STB No: $stbNo", col2, iy, boldValuePaint)

        iy += 19f
        canvas.drawText("Phone: ${summary.customer.phone.ifBlank { "—" }}", col1, iy, valuePaint)
        val vcNo = transaction.vcNumberSnapshot.ifBlank { matchedStb?.viewingCardNumber ?: summary.stbs.firstOrNull()?.viewingCardNumber ?: "—" }
        canvas.drawText("VC No: $vcNo", col2, iy, valuePaint)

        iy += 19f
        canvas.drawText("Area: ${summary.customer.area.ifBlank { "—" }}", col1, iy, valuePaint)
        val provider = matchedStb?.providerName ?: summary.stbs.firstOrNull()?.providerName ?: "—"
        val pack = matchedStb?.packageName ?: summary.stbs.firstOrNull()?.packageName ?: ""
        canvas.drawText("Operator: $provider ${if (pack.isNotBlank()) "($pack)" else ""}".take(34), col2, iy, valuePaint)

        if (transaction.billingMonth.isNotBlank()) {
            iy += 19f
            canvas.drawText("Billing Month: ${FormatUtils.formatBillingMonthDisplay(transaction.billingMonth)}", col2, iy, valuePaint)
        }

        y += 156f

        // Highlighted Amount Box
        val amountRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 92f)
        val amtBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isPayment) greenSoft else redSoft
        }
        canvas.drawRoundRect(amountRect, 12f, 12f, amtBgPaint)

        val amtLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isPayment) greenText else redText
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val amtBigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isPayment) greenText else redText
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        canvas.drawText(
            if (isPayment) "AMOUNT RECEIVED" else "BILL / CHARGE ADDED",
            MARGIN + 20f,
            y + 28f,
            amtLabelPaint
        )
        canvas.drawText(FormatUtils.formatRupees(transaction.amount), MARGIN + 20f, y + 66f, amtBigPaint)

        val modePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateText
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Mode: ${transaction.paymentMode.labelEn}", PAGE_WIDTH - MARGIN - 20f, y + 40f, modePaint)
        if (transaction.note.isNotBlank()) {
            val noteRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedText
                textSize = 10.5f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(transaction.note.take(40), PAGE_WIDTH - MARGIN - 20f, y + 62f, noteRight)
        }

        y += 116f

        // Balance Summary
        drawBalanceRow(canvas, y, "Balance After This Entry", runningBalanceAfter)
        y += 30f
        drawBalanceRow(canvas, y, "Current Total Account Balance", summary.balance)

        y += 46f
        drawDivider(canvas, y)
        y += 26f

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedText
            textSize = 11f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(settings.receiptFooter, PAGE_WIDTH / 2f, y, footerPaint)
        canvas.drawText("Generated offline via Khancable Billing book", PAGE_WIDTH / 2f, y + 18f, footerPaint)

        doc.finishPage(page)

        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val safeName = summary.customer.name.replace(Regex("[^A-Za-z0-9]"), "_").take(24)
        val outFile = File(dir, "Receipt_${safeName}_${FormatUtils.formatFileTimestamp()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateCustomerStatementPdf(
        context: Context,
        settings: BusinessSettings,
        summary: CustomerSummary,
        timeline: List<LedgerTimelineEntry>
    ): File {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        var y = drawReportHeader(
            canvas,
            settings.businessName,
            "Customer Ledger Statement",
            "${summary.customer.name}  •  ${summary.customer.phone.ifBlank { "No Phone" }}  •  ${summary.customer.area.ifBlank { "General" }}"
        )

        val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateText; textSize = 10f }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateText
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        // STBs section
        if (summary.stbs.isNotEmpty()) {
            canvas.drawText("Registered Set-Top Boxes (${summary.stbs.size}):", MARGIN, y, boldPaint)
            y += 15f
            summary.stbs.forEach { stb ->
                val line = "• ${stb.providerName} (${stb.status.labelEn})  |  STB: ${stb.stbNumber.ifBlank { "-" }}  |  VC: ${stb.viewingCardNumber.ifBlank { "-" }}  |  Plan: ${stb.packageName} (${FormatUtils.formatRupees(stb.monthlyCharge)}/mo)"
                canvas.drawText(line.take(96), MARGIN + 6f, y, smallPaint)
                y += 14f
            }
            y += 8f
        }

        // Totals bar
        val boxRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 44f)
        canvas.drawRoundRect(boxRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rowTint })
        canvas.drawText("Total Billed: ${FormatUtils.formatRupees(summary.totalBilled)}", MARGIN + 14f, y + 26f, boldPaint)
        canvas.drawText("Total Paid: ${FormatUtils.formatRupees(summary.totalPaid)}", MARGIN + 190f, y + 26f, boldPaint)
        val balText = balanceStatusLabel(summary.balance)
        val balPaint = Paint(boldPaint).apply { color = if (summary.balance > 0.005) redText else greenText }
        canvas.drawText("Net: $balText", MARGIN + 360f, y + 26f, balPaint)
        y += 62f

        y = drawStatementTableHeader(canvas, y)

        timeline.forEachIndexed { idx, entry ->
            if (y > PAGE_HEIGHT - 64f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                y = MARGIN + 16f
                y = drawStatementTableHeader(canvas, y)
            }

            if (idx % 2 == 1) {
                canvas.drawRect(MARGIN, y - 13f, PAGE_WIDTH - MARGIN, y + 8f, Paint().apply { color = rowTint })
            }

            val tx = entry.transaction
            val dateStr = FormatUtils.formatDateShort(tx.transactionDate)
            val desc = buildString {
                if (tx.billingMonth.isNotBlank()) append("[${FormatUtils.formatBillingMonthDisplay(tx.billingMonth)}] ")
                append(tx.note.ifBlank { tx.paymentMode.labelEn })
                if (tx.stbNumberSnapshot.isNotBlank()) append(" • STB:${tx.stbNumberSnapshot.takeLast(6)}")
            }.take(38)

            canvas.drawText(dateStr, MARGIN + 6f, y, smallPaint)
            canvas.drawText(desc, MARGIN + 68f, y, smallPaint)

            if (tx.type == TransactionType.BILL) {
                val p = Paint(smallPaint).apply { color = redText; textAlign = Paint.Align.RIGHT }
                canvas.drawText(FormatUtils.formatRupees(tx.amount), MARGIN + 356f, y, p)
            } else {
                val p = Paint(smallPaint).apply { color = greenText; textAlign = Paint.Align.RIGHT }
                canvas.drawText(FormatUtils.formatRupees(tx.amount), MARGIN + 432f, y, p)
            }

            val balP = Paint(smallPaint).apply {
                color = if (entry.runningBalance > 0.005) redText else greenText
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(balanceStatusLabel(entry.runningBalance), PAGE_WIDTH - MARGIN - 6f, y, balP)
            y += 22f
        }

        doc.finishPage(page)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = summary.customer.name.replace(Regex("[^A-Za-z0-9]"), "_").take(24)
        val outFile = File(dir, "Statement_${safeName}_${FormatUtils.formatFileTimestamp()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateDaybookPdf(
        context: Context,
        settings: BusinessSettings,
        filterLabel: String,
        entries: List<DaybookEntry>
    ): File {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        val totalBilled = entries.filter { it.transaction.type == TransactionType.BILL }.sumOf { it.transaction.amount }
        val totalPaid = entries.filter { it.transaction.type == TransactionType.PAYMENT }.sumOf { it.transaction.amount }

        var y = drawReportHeader(
            canvas,
            settings.businessName,
            "Daybook & Collection Report",
            "Filter: $filterLabel  •  Generated: ${FormatUtils.formatDateTime(System.currentTimeMillis())}"
        )

        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateText
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateText; textSize = 9.5f }

        val boxRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 44f)
        canvas.drawRoundRect(boxRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rowTint })
        canvas.drawText("Entries: ${entries.size}", MARGIN + 14f, y + 26f, boldPaint)
        canvas.drawText("Billed: ${FormatUtils.formatRupees(totalBilled)}", MARGIN + 120f, y + 26f, Paint(boldPaint).apply { color = redText })
        canvas.drawText("Collected: ${FormatUtils.formatRupees(totalPaid)}", MARGIN + 300f, y + 26f, Paint(boldPaint).apply { color = greenText })
        y += 62f

        y = drawDaybookTableHeader(canvas, y)

        entries.forEachIndexed { idx, item ->
            if (y > PAGE_HEIGHT - 64f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                y = MARGIN + 16f
                y = drawDaybookTableHeader(canvas, y)
            }
            if (idx % 2 == 1) {
                canvas.drawRect(MARGIN, y - 13f, PAGE_WIDTH - MARGIN, y + 8f, Paint().apply { color = rowTint })
            }
            val tx = item.transaction
            canvas.drawText(FormatUtils.formatDateShort(tx.transactionDate), MARGIN + 6f, y, smallPaint)
            canvas.drawText(item.customerName.take(22), MARGIN + 64f, y, boldPaint)
            canvas.drawText(tx.stbNumberSnapshot.ifBlank { item.customerArea }.take(18), MARGIN + 204f, y, smallPaint)
            canvas.drawText(tx.paymentMode.labelEn.take(14), MARGIN + 324f, y, smallPaint)
            val amtP = Paint(boldPaint).apply {
                color = if (tx.type == TransactionType.PAYMENT) greenText else redText
                textAlign = Paint.Align.RIGHT
            }
            val prefix = if (tx.type == TransactionType.PAYMENT) "+" else "-"
            canvas.drawText("$prefix${FormatUtils.formatRupees(tx.amount)}", PAGE_WIDTH - MARGIN - 6f, y, amtP)
            y += 22f
        }

        doc.finishPage(page)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "Daybook_${FormatUtils.formatFileTimestamp()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    private fun drawReportHeader(canvas: Canvas, business: String, title: String, subtitle: String): Float {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, Paint().apply { color = brandTeal })
        canvas.drawRect(0f, 92f, PAGE_WIDTH.toFloat(), 97f, Paint().apply { color = accentGold })
        canvas.drawText(
            business,
            MARGIN,
            38f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 19f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )
        canvas.drawText(
            title,
            MARGIN,
            58f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F5B841")
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )
        canvas.drawText(
            subtitle.take(86),
            MARGIN,
            78f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = 10f
            }
        )
        return 122f
    }

    private fun drawStatementTableHeader(canvas: Canvas, y: Float): Float {
        canvas.drawRect(MARGIN, y - 14f, PAGE_WIDTH - MARGIN, y + 10f, Paint().apply { color = brandTeal })
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("DATE", MARGIN + 6f, y + 2f, p)
        canvas.drawText("DETAILS / NOTE", MARGIN + 68f, y + 2f, p)
        canvas.drawText("BILLED (+)", MARGIN + 356f, y + 2f, Paint(p).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText("PAID (-)", MARGIN + 432f, y + 2f, Paint(p).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText("BALANCE", PAGE_WIDTH - MARGIN - 6f, y + 2f, Paint(p).apply { textAlign = Paint.Align.RIGHT })
        return y + 28f
    }

    private fun drawDaybookTableHeader(canvas: Canvas, y: Float): Float {
        canvas.drawRect(MARGIN, y - 14f, PAGE_WIDTH - MARGIN, y + 10f, Paint().apply { color = brandTeal })
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("DATE", MARGIN + 6f, y + 2f, p)
        canvas.drawText("CUSTOMER", MARGIN + 64f, y + 2f, p)
        canvas.drawText("STB / AREA", MARGIN + 204f, y + 2f, p)
        canvas.drawText("MODE", MARGIN + 324f, y + 2f, p)
        canvas.drawText("AMOUNT", PAGE_WIDTH - MARGIN - 6f, y + 2f, Paint(p).apply { textAlign = Paint.Align.RIGHT })
        return y + 28f
    }

    private fun drawBalanceRow(canvas: Canvas, y: Float, label: String, balance: Double) {
        val labelP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedText; textSize = 12f }
        val valP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (balance > 0.005) redText else greenText
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(label, MARGIN, y, labelP)
        canvas.drawText(balanceStatusLabel(balance), PAGE_WIDTH - MARGIN, y, valP)
    }

    private fun balanceStatusLabel(balance: Double): String = when {
        balance > 0.005 -> "${FormatUtils.formatRupees(balance)} Due"
        balance < -0.005 -> "${FormatUtils.formatRupees(abs(balance))} Adv"
        else -> "₹0 Settled"
    }

    private fun drawDivider(canvas: Canvas, y: Float) {
        val paint = Paint().apply { color = dividerColor; strokeWidth = 1f }
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, paint)
    }
}
