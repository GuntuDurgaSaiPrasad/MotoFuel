package com.motofuel.tracker.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.min

/**
 * Offline on-device OCR for invoice PDFs (via Android PdfRenderer) and photos/screenshots (via ML Kit).
 */
object InvoiceOcr {

    suspend fun scanInvoiceFile(path: String): ParsedServiceInfo = withContext(Dispatchers.IO) {
        if (path.isBlank()) return@withContext ParsedServiceInfo()
        val file = File(path)
        if (!file.exists()) return@withContext ParsedServiceInfo()

        val text = runCatching {
            if (file.extension.lowercase() == "pdf") {
                extractTextFromPdf(file)
            } else {
                val bmp = decodeScaledBitmap(file, maxDim = 2200) ?: return@runCatching ""
                try {
                    recognizeBitmap(bmp)
                } finally {
                    bmp.recycle()
                }
            }
        }.getOrDefault("")

        InvoiceStore.parseSharedText(text)
    }

    private suspend fun extractTextFromPdf(file: File): String {
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val sb = StringBuilder()
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val pagesToScan = min(renderer.pageCount, 2)
                for (i in 0 until pagesToScan) {
                    renderer.openPage(i).use { page ->
                        val scale = (2400f / maxOf(page.width, page.height).coerceAtLeast(1)).coerceIn(2.0f, 3.5f)
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        try {
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val pageText = recognizeBitmap(bitmap)
                            if (pageText.isNotBlank()) {
                                sb.appendLine(pageText)
                            }
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
            }
        }
        return sb.toString()
    }

    private fun decodeScaledBitmap(file: File, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private suspend fun recognizeBitmap(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result.text)
                recognizer.close()
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume("")
                recognizer.close()
            }
    }
}
