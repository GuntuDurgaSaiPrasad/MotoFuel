package com.motofuel.tracker.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.motofuel.tracker.model.DocumentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ParsedDocInfo(
    val docNumber: String? = null,
    val expiryDateMs: Long? = null,
    val rawText: String = ""
)

object DocumentStore {

    private const val DIR_NAME = "documents"

    fun importFromUri(context: Context, uri: Uri): String? = runCatching {
        val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
        val mime = context.contentResolver.getType(uri)
        val ext = when {
            mime == "application/pdf" -> "pdf"
            mime == "image/png" -> "png"
            mime == "image/webp" -> "webp"
            mime?.startsWith("image/") == true -> "jpg"
            else -> MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "jpg"
        }
        val dest = File(dir, "doc_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        dest.absolutePath
    }.getOrNull()

    fun createCameraOutput(context: Context): Pair<File, Uri> {
        val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
        val file = File(dir, "cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    fun openDocument(context: Context, path: String): Boolean {
        if (path.isBlank()) return false
        val file = File(path)
        if (!file.exists()) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeFor(file))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open Document"))
            true
        }.getOrDefault(false)
    }

    fun shareDocument(context: Context, title: String, path: String): Boolean {
        if (path.isBlank()) return false
        val file = File(path)
        if (!file.exists()) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeFor(file)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Document"))
            true
        }.getOrDefault(false)
    }

    fun deleteFile(path: String) {
        if (path.isBlank()) return
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }

    fun fileDisplayName(path: String): String = if (path.isBlank()) "" else File(path).name

    private fun mimeFor(file: File): String = when (file.extension.lowercase()) {
        "pdf" -> "application/pdf"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "jpg", "jpeg" -> "image/jpeg"
        else -> "*/*"
    }

    suspend fun scanDocument(path: String, type: DocumentType): ParsedDocInfo = withContext(Dispatchers.IO) {
        val scanned = InvoiceOcr.scanInvoiceFile(path)
        parseDocumentText(scanned.rawText, type)
    }

    fun parseDocumentText(text: String, type: DocumentType): ParsedDocInfo {
        if (text.isBlank()) return ParsedDocInfo(rawText = text)
        val zone = ZoneId.systemDefault()

        // Extract all dates and prefer one near expiry/valid-upto/valid-till labels, else the latest future-ish date
        val dateRegexes = listOf(
            Regex("""\b(\d{1,2})[/\-.](\d{1,2})[/\-.](20\d{2})\b""") to null,
            Regex("""\b(\d{1,2})[\s/\-.]([A-Za-z]{3,9})[\s/\-.](20\d{2})\b""") to "d MMM yyyy"
        )
        val expiryKeywords = listOf("valid up", "valid till", "valid thru", "expiry", "expires", "exp date", "reg valid", "period to", "due date", "to :")
        val lines = text.lines()

        var bestExpiryMs: Long? = null
        val allDates = mutableListOf<LocalDate>()

        fun parseMatch(m: MatchResult, fmt: String?): LocalDate? = runCatching {
            if (fmt == null) {
                LocalDate.of(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt())
            } else {
                val mon = m.groupValues[2].take(3).lowercase(Locale.US).replaceFirstChar { it.uppercaseChar() }
                LocalDate.parse("${m.groupValues[1]} $mon ${m.groupValues[3]}", DateTimeFormatter.ofPattern(fmt, Locale.US))
            }
        }.getOrNull()?.takeIf { it.year in 2010..2055 }

        for (i in lines.indices) {
            val line = lines[i]
            val lower = line.lowercase(Locale.US)
            val isExpiryLine = expiryKeywords.any { it in lower }
            val lineDates = mutableListOf<LocalDate>()
            for ((rx, fmt) in dateRegexes) {
                rx.findAll(line).forEach { m ->
                    parseMatch(m, fmt)?.let { d ->
                        lineDates.add(d)
                        allDates.add(d)
                    }
                }
            }
            if (isExpiryLine) {
                val picked = lineDates.maxOrNull() ?: lines.getOrNull(i + 1)?.let { next ->
                    dateRegexes.flatMap { (rx, fmt) ->
                        rx.findAll(next).mapNotNull { parseMatch(it, fmt) }.toList()
                    }.maxOrNull()
                }
                if (picked != null) {
                    bestExpiryMs = picked.atTime(LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli()
                }
            }
        }

        if (bestExpiryMs == null && allDates.isNotEmpty()) {
            val latest = allDates.maxOrNull()!!
            bestExpiryMs = latest.atTime(LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli()
        }

        // Extract doc number (Indian plate for RC, DL format for DL, policy no for Insurance, cert no for PUC)
        val docNum: String? = when (type) {
            DocumentType.RC -> {
                val statePlate = Regex("""\b([A-Z]{2}\s?\d{2}\s?[A-Z]{1,3}\s?\d{4})\b""").find(text)?.groupValues?.getOrNull(1)
                val bhPlate = Regex("""\b(\d{2}\s?BH\s?\d{4}\s?[A-Z]{1,2})\b""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.getOrNull(1)
                (bhPlate ?: statePlate)?.replace(" ", "")?.uppercase(Locale.US)
            }
            DocumentType.DL -> Regex("""\b([A-Z]{2}[\-\s]?\d{2}[\-\s]?(?:19|20)\d{2}\d{5,8})\b""").find(text)?.groupValues?.getOrNull(1)
            else -> {
                val labeled = Regex(
                    """(?:policy|cert(?:ificate)?|puc|dl|reg|warranty|invoice|bill)\s*(?:no\.?|number|#)\s*[:#\-]?\s*([A-Z0-9][A-Z0-9\-/]{4,24})""",
                    RegexOption.IGNORE_CASE
                )
                val loose = Regex(
                    """(?:policy|cert(?:ificate)?|puc|dl|reg|warranty|invoice|bill)\s*[:#\-]\s*([A-Z0-9][A-Z0-9\-/]{4,24})""",
                    RegexOption.IGNORE_CASE
                )
                (labeled.findAll(text) + loose.findAll(text))
                    .map { it.groupValues[1].trim() }
                    .firstOrNull { it.any { ch -> ch.isDigit() } }
            }
        }

        return ParsedDocInfo(
            docNumber = docNum,
            expiryDateMs = bestExpiryMs,
            rawText = text.trim()
        )
    }
}
