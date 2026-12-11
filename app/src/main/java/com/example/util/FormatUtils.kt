package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.AppLanguage
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object FormatUtils {
    private val indianLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()

    fun formatRupees(amount: Double, showSign: Boolean = false): String {
        val absVal = abs(amount)
        val isWhole = abs(absVal - absVal.toLong()) < 0.005
        val formatted = formatIndianNumber(absVal, includeDecimals = !isWhole)
        val prefix = when {
            showSign && amount > 0.005 -> "+₹"
            showSign && amount < -0.005 -> "-₹"
            else -> "₹"
        }
        return "$prefix$formatted"
    }

    private fun formatIndianNumber(value: Double, includeDecimals: Boolean): String {
        val whole = value.toLong()
        val fracPart = if (includeDecimals) {
            val symbols = DecimalFormatSymbols(indianLocale)
            val df = DecimalFormat(".00", symbols)
            df.format(value - whole)
        } else {
            ""
        }
        val str = whole.toString()
        if (str.length <= 3) return "$str$fracPart"
        val lastThree = str.takeLast(3)
        val rest = str.dropLast(3)
        val grouped = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$grouped,$lastThree$fracPart"
    }

    fun formatDate(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(millis))

    fun formatDateShort(millis: Long): String =
        SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(millis))

    fun formatDateTime(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(millis))

    fun formatFileTimestamp(millis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(millis))

    fun currentBillingMonthKey(millis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date(millis))

    fun formatBillingMonthDisplay(monthKey: String): String {
        if (monthKey.isBlank()) return ""
        return runCatching {
            val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey)
            if (parsed != null) SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(parsed) else monthKey
        }.getOrDefault(monthKey)
    }

    fun recentAndUpcomingMonths(countBack: Int = 6, countForward: Int = 3): List<Pair<String, String>> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, -countBack)
        val list = mutableListOf<Pair<String, String>>()
        val total = countBack + countForward + 1
        repeat(total) {
            val key = SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time)
            val display = SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(cal.time)
            list.add(key to display)
            cal.add(Calendar.MONTH, 1)
        }
        return list.reversed()
    }

    fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfWeekMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, -6)
        return cal.timeInMillis
    }

    fun startOfMonthMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun dialPhone(context: Context, phone: String) {
        val clean = phone.trim()
        if (clean.isEmpty()) {
            Toast.makeText(context, "No phone number saved", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
        runCatching { context.startActivity(intent) }
            .onFailure { Toast.makeText(context, "Unable to open dialer", Toast.LENGTH_SHORT).show() }
    }

    fun sendSmsReminder(
        context: Context,
        phone: String,
        customerName: String,
        stbNumber: String,
        balance: Double,
        businessName: String,
        language: AppLanguage
    ) {
        val clean = phone.trim()
        val message = buildReminderMessage(customerName, stbNumber, balance, businessName, language)
        val uri = Uri.parse("smsto:$clean")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", message)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { Toast.makeText(context, "No SMS app available", Toast.LENGTH_SHORT).show() }
    }

    fun openWhatsAppReminder(
        context: Context,
        phone: String,
        customerName: String,
        stbNumber: String,
        balance: Double,
        businessName: String,
        language: AppLanguage
    ) {
        val message = buildReminderMessage(customerName, stbNumber, balance, businessName, language)
        val digits = phone.filter { it.isDigit() }
        val normalized = when {
            digits.length == 10 -> "91$digits"
            else -> digits
        }
        if (normalized.isNotEmpty()) {
            val waUri = Uri.parse("https://wa.me/$normalized?text=${Uri.encode(message)}")
            val waIntent = Intent(Intent.ACTION_VIEW, waUri)
            val opened = runCatching { context.startActivity(waIntent); true }.getOrDefault(false)
            if (opened) return
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Reminder")) }
    }

    fun openGoogleMapsSearch(context: Context, query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            Toast.makeText(context, "No place or address specified", Toast.LENGTH_SHORT).show()
            return
        }
        val geoUri = Uri.parse("geo:0,0?q=${Uri.encode(clean)}")
        val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri)
        val launched = runCatching { context.startActivity(mapsIntent); true }.getOrDefault(false)
        if (!launched) {
            val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(clean)}")
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }
                .onFailure { Toast.makeText(context, "Unable to open Google Maps", Toast.LENGTH_SHORT).show() }
        }
    }

    fun openGoogleMapsDirections(context: Context, destination: String) {
        val clean = destination.trim()
        if (clean.isEmpty()) {
            Toast.makeText(context, "No destination address saved", Toast.LENGTH_SHORT).show()
            return
        }
        val webDirUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(clean)}")
        val intent = Intent(Intent.ACTION_VIEW, webDirUri)
        val launched = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        if (!launched) {
            openGoogleMapsSearch(context, clean)
        }
    }

    private fun buildReminderMessage(
        customerName: String,
        stbNumber: String,
        balance: Double,
        businessName: String,
        language: AppLanguage
    ): String {
        val stbPart = if (stbNumber.isNotBlank()) " (STB: $stbNumber)" else ""
        return if (language == AppLanguage.HINGLISH) {
            when {
                balance > 0.005 -> "Namaste $customerName ji, aapke Cable/DTH connection$stbPart ka ${formatRupees(balance)} baki (due) hai. Kripya jaldi payment kar dein. — $businessName"
                balance < -0.005 -> "Namaste $customerName ji, aapke Cable/DTH account$stbPart mein ${formatRupees(abs(balance))} advance jama hai. Dhanyawad! — $businessName"
                else -> "Namaste $customerName ji, aapka Cable/DTH account$stbPart poori tarah clear (₹0 due) hai. Dhanyawad! — $businessName"
            }
        } else {
            when {
                balance > 0.005 -> "Hello $customerName, your Cable/DTH account$stbPart has a pending balance of ${formatRupees(balance)}. Kindly pay at your earliest convenience. — $businessName"
                balance < -0.005 -> "Hello $customerName, your Cable/DTH account$stbPart has an advance credit of ${formatRupees(abs(balance))}. Thank you! — $businessName"
                else -> "Hello $customerName, your Cable/DTH account$stbPart is settled with ₹0 due. Thank you! — $businessName"
            }
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, title))
        }.onFailure {
            Toast.makeText(context, "Unable to open share sheet", Toast.LENGTH_SHORT).show()
        }
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            Toast.makeText(context, "Print service unavailable", Toast.LENGTH_SHORT).show()
            return
        }
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("Invalid output destination")
                    return
                }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        runCatching {
            printManager.print(jobName, adapter, null)
        }.onFailure {
            Toast.makeText(context, "Unable to start print job", Toast.LENGTH_SHORT).show()
        }
    }
}
