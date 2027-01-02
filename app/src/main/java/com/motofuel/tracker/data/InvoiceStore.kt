package com.motofuel.tracker.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ParsedServiceInfo(
    val cost: Double? = null,
    val invoiceNumber: String? = null,
    val odometerKm: Double? = null,
    val dealerHint: String? = null,
    val dateMs: Long? = null,
    val rawText: String = ""
)

object InvoiceStore {

    private const val DIR_NAME = "invoices"

    fun importFromUri(context: Context, uri: Uri): String? = runCatching {
        val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
        val mime = context.contentResolver.getType(uri)
        val ext = when {
            mime == "application/pdf" -> "pdf"
            mime == "image/png" -> "png"
            mime == "image/webp" -> "webp"
            mime?.startsWith("image/") == true -> "jpg"
            else -> MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "pdf"
        }
        val dest = File(dir, "inv_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        dest.absolutePath
    }.getOrNull()

    fun openInvoice(context: Context, path: String): Boolean {
        if (path.isBlank()) return false
        val file = File(path)
        if (!file.exists()) return false
        val ext = file.extension.lowercase()
        val mime = when (ext) {
            "pdf" -> "application/pdf"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "jpg", "jpeg" -> "image/jpeg"
            else -> "*/*"
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open Invoice"))
            true
        }.getOrDefault(false)
    }

    fun deleteFileIfUnused(path: String) {
        if (path.isBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }

    fun fileDisplayName(path: String): String {
        if (path.isBlank()) return ""
        return File(path).name
    }

    /**
     * Enhanced parser tuned for Indian bike & car workshop tax invoices, PDFs, screenshots & SMS.
     */
    fun parseSharedText(text: String): ParsedServiceInfo {
        if (text.isBlank()) return ParsedServiceInfo(rawText = text)
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val lower = text.lowercase(Locale.US)

        val dealer = when {
            "authorized service" in lower || "authorised service" in lower || "service centre" in lower || "service center" in lower -> "Authorized Service"
            else -> null
        }

        // 1. Invoice / Bill / Job Card number
        val invRegex = Regex(
            """(?:tax\s*invoice|invoice|inv|bill|job\s*card|jc|receipt)\s*(?:no\.?|number|#)?\s*[:#\-]?\s*([A-Z0-9][A-Z0-9\-/]{3,24})""",
            RegexOption.IGNORE_CASE
        )
        val invNo = invRegex.findAll(text)
            .map { it.groupValues[1].trim() }
            .firstOrNull { candidate ->
                candidate.any { it.isDigit() } && !candidate.equals("DATE", ignoreCase = true)
            }

        // 2. Total Cost (multi-tier strategy for tabular & OCR service invoices)
        val cost = extractTotalCost(text, lines)

        // 3. Odometer / KM reading (handles ODO(KM), Odo Read, KMs, Meter, Speedo, multiline tables)
        val odo = extractOdometer(text, lines)

        // 4. Service / Invoice Date
        val dateMs = extractDateMs(text)

        return ParsedServiceInfo(
            cost = cost,
            invoiceNumber = invNo,
            odometerKm = odo,
            dealerHint = dealer,
            dateMs = dateMs,
            rawText = text.trim()
        )
    }

    private fun extractTotalCost(text: String, lines: List<String>): Double? {
        val numberRegex = Regex("""(?<!\d)([\d]{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|[\d]+(?:\.\d{1,2})?)(?!\d)""")

        fun pickValidAmount(segment: String): Double? {
            return numberRegex.findAll(segment)
                .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
                .filter { it in 10.0..500_000.0 }
                .lastOrNull()
        }

        // Tier 1: explicit same-line total label + amount
        val totalLabelRegex = Regex(
            """(?:grand\s*total|net\s*(?:payable|amount|total|bill\s*amount|bill)|total\s*invoice\s*(?:value|amount|amt)|invoice\s*(?:total|value|amount)|amount\s*payable|payable\s*amount|rounded\s*total|final\s*(?:total|amount)|total\s*(?:payable|amount|amt|value|bill)|bill\s*(?:total|amount|value)|total\s*\(?\s*(?:rs\.?|inr|₹|incl\.?\s*gst)?\s*\)?)\s*[:=\-]?\s*(?:₹|rs\.?|inr)?\s*([\d,]+(?:\.\d{1,2})?)""",
            RegexOption.IGNORE_CASE
        )
        totalLabelRegex.findAll(text)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .filter { it in 10.0..500_000.0 }
            .lastOrNull()
            ?.let { return it }

        // Tier 2: tabular PDF where label is on line i and value is on line i+1 or i+2
        val totalKeywords = listOf(
            "grand total", "total invoice", "invoice value", "invoice total",
            "net payable", "net amount", "net bill", "amount payable",
            "payable amount", "total amount", "total payable", "bill amount",
            "rounded total", "total (rs", "total(rs", "total value", "total amt"
        )
        for (i in lines.indices.reversed()) {
            val l = lines[i].lowercase(Locale.US)
            if (totalKeywords.any { it in l }) {
                pickValidAmount(lines[i])?.let { return it }
                // Look ahead up to 2 lines (skipping tiny round-off like 0.42 or tax labels)
                for (offset in 1..2) {
                    val next = lines.getOrNull(i + offset) ?: continue
                    val nextAmt = numberRegex.findAll(next)
                        .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
                        .filter { it in 20.0..500_000.0 }
                        .lastOrNull()
                    if (nextAmt != null) return nextAmt
                }
            }
        }

        // Tier 3: explicit currency prefix (₹ / Rs / INR) anywhere — prefer max
        val currencyRegex = Regex("""(?:₹|rs\.?|inr)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
        currencyRegex.findAll(text)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .filter { it in 20.0..500_000.0 }
            .maxOrNull()
            ?.let { return it }

        // Tier 4: decimal money values (e.g. "1,498.00" or "2350.50") in the bottom 60% of invoice
        val decimalMoneyRegex = Regex("""(?<!\d)([\d]{1,3}(?:,\d{2,3})*\.\d{2}|[\d]{2,6}\.\d{2})(?!\d)""")
        val startIdx = (lines.size * 0.4).toInt()
        val bottomText = lines.subList(startIdx, lines.size).joinToString("\n")
        return decimalMoneyRegex.findAll(bottomText)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .filter { it in 20.0..200_000.0 }
            .maxOrNull()
    }

    private fun extractOdometer(text: String, lines: List<String>): Double? {
        // Tier 1: explicit labeled reading (handles Odo., ODO(KM), Odo Read, KM Reading, Kms, Meter, Speedo, Run Km)
        val odoLabeledRegex = Regex(
            """(?:odometer|odo\.?(?:\s*read(?:ing)?\.?|\s*mtr\.?|\s*meter)?|meter\s*reading|speedo(?:meter)?|vehicle\s*kms?|run(?:ning)?\s*kms?|current\s*kms?|kms?\s*read(?:ing)?|k\.?m\.?\s*run|mileage|\bk\.?m\.?s\.?(?!\s*/))\s*(?:\(\s*k\.?m\.?s?\.?\s*\))?\s*[:=\-.]?\s*([\d][\d,\s]{0,7}(?:\.\d{1,2})?)\s*(?:k\.?m\.?s?)?""",
            RegexOption.IGNORE_CASE
        )
        for (match in odoLabeledRegex.findAll(text)) {
            val cleaned = match.groupValues[1].replace(",", "").replace(" ", "")
            val valNum = cleaned.toDoubleOrNull()
            if (valNum != null && valNum in 10.0..999_999.0) {
                return valNum
            }
        }

        // Tier 2: tabular PDF where header ("ODO", "Odometer", "KM Reading", "Mileage") is on line i and value is on line i+1
        val odoKeywords = listOf("odometer", "odo", "km reading", "kms reading", "mileage", "meter reading", "speedo")
        val plainNumRegex = Regex("""\b([\d]{1,3}(?:,\d{3})+|\d{2,6})(?:\.\d{1,2})?\b""")
        for (i in lines.indices) {
            val l = lines[i].lowercase(Locale.US)
            // Avoid matching "kmpl" / "km/l"
            if ("km/l" in l || "kmpl" in l) continue
            if (odoKeywords.any { it in l }) {
                val nextLine = lines.getOrNull(i + 1) ?: continue
                val candidate = plainNumRegex.findAll(nextLine)
                    .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
                    .firstOrNull { it in 50.0..500_000.0 && !looksLikeYear(it) }
                if (candidate != null) return candidate
            }
        }

        // Tier 3: standalone "<number> km" / "<number> kms" (ignore "km/l" and tiny numbers)
        val suffixRegex = Regex("""\b([\d][\d,]{1,6}(?:\.\d{1,2})?)\s*k\.?m\.?s?\b(?!\s*/)""", RegexOption.IGNORE_CASE)
        return suffixRegex.findAll(text)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .firstOrNull { it in 50.0..500_000.0 && !looksLikeYear(it) }
    }

    private fun looksLikeYear(v: Double): Boolean = v in 2018.0..2035.0 && v == v.toLong().toDouble()

    private fun extractDateMs(text: String): Long? {
        val zone = ZoneId.systemDefault()
        val formats = listOf(
            Regex("""\b(\d{1,2})[/\-.](\d{1,2})[/\-.](20\d{2})\b""") to null,
            Regex("""\b(\d{1,2})[\s/\-.]([A-Za-z]{3,9})[\s/\-.](20\d{2})\b""") to "d MMM yyyy"
        )
        for ((regex, fmtName) in formats) {
            val match = regex.find(text) ?: continue
            val parsed = runCatching {
                if (fmtName == null) {
                    val d = match.groupValues[1].toInt()
                    val m = match.groupValues[2].toInt()
                    val y = match.groupValues[3].toInt()
                    LocalDate.of(y, m, d)
                } else {
                    val d = match.groupValues[1]
                    val mon = match.groupValues[2].take(3).lowercase(Locale.US)
                        .replaceFirstChar { it.uppercaseChar() }
                    val y = match.groupValues[3]
                    LocalDate.parse("$d $mon $y", DateTimeFormatter.ofPattern(fmtName, Locale.US))
                }
            }.getOrNull()
            if (parsed != null && parsed.year in 2015..2035) {
                return parsed.atTime(LocalTime.of(10, 0)).atZone(zone).toInstant().toEpochMilli()
            }
        }
        return null
    }
}
