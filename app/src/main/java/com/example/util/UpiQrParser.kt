package com.example.util

import android.net.Uri

data class ParsedUpiQr(
    val rawValue: String,
    val vpa: String = "",
    val payeeName: String = "",
    val amount: Double? = null,
    val note: String = "",
    val referenceId: String = "",
    val isValidUpi: Boolean = false
)

object UpiQrParser {

    fun parse(raw: String): ParsedUpiQr {
        val trimmed = raw.trim()
        if (!trimmed.lowercase().startsWith("upi://")) {
            // Check if raw string looks like a bare VPA (e.g., name@okaxis)
            val vpaRegex = Regex("^[a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+$")
            if (vpaRegex.matches(trimmed)) {
                return ParsedUpiQr(
                    rawValue = trimmed,
                    vpa = trimmed,
                    isValidUpi = true
                )
            }
            return ParsedUpiQr(rawValue = trimmed, isValidUpi = false)
        }

        return runCatching {
            val uri = Uri.parse(trimmed)
            val vpa = uri.getQueryParameter("pa").orEmpty().trim()
            val name = uri.getQueryParameter("pn").orEmpty().trim()
            val amountStr = uri.getQueryParameter("am")?.trim()
            val amount = amountStr?.toDoubleOrNull()?.takeIf { it > 0.0 }
            val note = uri.getQueryParameter("tn").orEmpty().trim()
            val ref = uri.getQueryParameter("tr").orEmpty()
                .ifBlank { uri.getQueryParameter("tid").orEmpty() }
                .trim()

            ParsedUpiQr(
                rawValue = trimmed,
                vpa = vpa,
                payeeName = name,
                amount = amount,
                note = note,
                referenceId = ref,
                isValidUpi = vpa.isNotBlank() || name.isNotBlank() || amount != null
            )
        }.getOrElse {
            ParsedUpiQr(rawValue = trimmed, isValidUpi = false)
        }
    }

    /** Cleans scanned STB or Viewing Card barcode values */
    fun sanitizeHardwareCode(raw: String): String {
        val trimmed = raw.trim()
        // If someone scanned a key-value QR like "STB:123456;VC:987654"
        val stbMatch = Regex("(?i)(?:stb|sn|serial)\\s*[:=]\\s*([A-Za-z0-9-]+)").find(trimmed)
        if (stbMatch != null) return stbMatch.groupValues[1].uppercase()
        return trimmed.replace("\n", " ").trim()
    }
}
