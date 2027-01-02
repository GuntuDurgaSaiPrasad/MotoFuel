package com.motofuel.tracker.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class ParsedPumpDisplay(
    val totalCost: Double? = null,
    val liters: Double? = null,
    val pricePerLiter: Double? = null,
    val mathVerified: Boolean = false,
    val rawText: String = ""
)

data class ParsedOdoDisplay(
    val readingKm: Double? = null,
    val detectedTrip: Boolean = false,
    val odoKm: Double? = null,
    val tripKm: Double? = null,
    val rawText: String = ""
)

/**
 * Offline ML Kit OCR scanner engineered for Indian 7-segment LCD/LED petrol pump displays
 * and bike/car digital instrument clusters.
 *
 * Why vanilla ML Kit drops 7-segment numbers:
 *   1. Gaps between LCD segments look like broken dashes, not printed font strokes.
 *   2. Sky/glass reflections break global contrast thresholds.
 *   3. Sideways/tilted bike cluster photos defeat single-angle OCR.
 *
 * Fix:
 *   - EXIF upright rotation + tilted angle retries (0°, 90°, 270°, 65°, 295°).
 *   - Fast integral-image adaptive thresholding (removes uneven glare completely!).
 *   - 3×3 morphological stroke dilation (fuses broken 7-segment LCD gaps into solid digits!).
 *   - Anchor-box guided cropping around Amount / Volume / Rate / ODO / Trip labels found by ML Kit!
 */
object PumpOcr {

    fun createTempScanOutput(context: Context, prefix: String): Pair<File, Uri> {
        val dir = File(context.cacheDir, "scan_tmp").apply { mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    suspend fun recognizePumpFromFile(file: File): Pair<String, ParsedPumpDisplay> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext "" to ParsedPumpDisplay()
        val upright = decodeUprightBitmap(file, maxDim = 1400) ?: return@withContext "" to ParsedPumpDisplay()
        try {
            // Pass 1: Read raw layout + anchor bounding boxes from upright image
            val rawResult = recognizeWithBoxes(upright)
            val rawText = rawResult?.text.orEmpty()
            var best = rawText to parsePumpDisplay(rawText)
            if (best.second.mathVerified) return@withContext best

            // Pass 2: Adaptive threshold + 7-segment stroke fusion (kills sky glare & glues broken LCD bars!)
            val fused = fuseSegmentsAdaptive(upright, invert = false, thickPasses = 2, blockRadius = 22, bias = 10)
            try {
                val fusedText = recognizeWithBoxes(fused)?.text.orEmpty()
                best = pickBetterPump(best, fusedText to parsePumpDisplay(fusedText))
                if (best.second.mathVerified) return@withContext best
            } finally {
                fused.recycle()
            }

            // Pass 3: Lighter fusion (thickPasses = 1) in case thin digits merged together
            val lightFused = fuseSegmentsAdaptive(upright, invert = false, thickPasses = 1, blockRadius = 18, bias = 8)
            try {
                val t = recognizeWithBoxes(lightFused)?.text.orEmpty()
                best = pickBetterPump(best, t to parsePumpDisplay(t))
                if (best.second.mathVerified) return@withContext best
            } finally {
                lightFused.recycle()
            }

            // Pass 4: Anchor-box guided LCD window crops (crops Amount+Volume & Rate windows using label boxes!)
            if (rawResult != null) {
                val croppedText = readAnchoredPumpWindows(upright, rawResult)
                if (croppedText.isNotBlank()) {
                    val combined = "$rawText\n$croppedText"
                    best = pickBetterPump(best, combined to parsePumpDisplay(croppedText))
                    if (best.second.mathVerified) return@withContext best
                    best = pickBetterPump(best, combined to parsePumpDisplay(combined))
                    if (best.second.mathVerified) return@withContext best
                }
            }

            // Pass 5: Inverted adaptive threshold (for glowing white/red/green LEDs on dark bezel)
            val invFused = fuseSegmentsAdaptive(upright, invert = true, thickPasses = 1, blockRadius = 20, bias = 14)
            try {
                val t = recognizeWithBoxes(invFused)?.text.orEmpty()
                best = pickBetterPump(best, t to parsePumpDisplay(t))
            } finally {
                invFused.recycle()
            }

            best
        } finally {
            upright.recycle()
        }
    }

    /**
     * Uses ML Kit's accurate bounding boxes for "Amount", "Volume", "Rate" to crop ONLY
     * the LCD number panels, fuse 7-segment strokes, and re-read each number in isolation.
     */
    private suspend fun readAnchoredPumpWindows(upright: Bitmap, layout: Text): String {
        val w = upright.width
        val h = upright.height
        val lines = layout.textBlocks.flatMap { it.lines }
        val amountBox = lines.firstOrNull { "amount" in it.text.lowercase(Locale.US) || "sale" in it.text.lowercase(Locale.US) }?.boundingBox
        val volumeBox = lines.firstOrNull { "volume" in it.text.lowercase(Locale.US) || "ltr" in it.text.lowercase(Locale.US) }?.boundingBox
        val rateBox = lines.firstOrNull { "rate" in it.text.lowercase(Locale.US) || "/l" in it.text.lowercase(Locale.US) }?.boundingBox

        val results = mutableListOf<String>()

        suspend fun scanCrop(rect: Rect, label: String, invert: Boolean = false) {
            val l = rect.left.coerceIn(0, w - 2)
            val t = rect.top.coerceIn(0, h - 2)
            val r = rect.right.coerceIn(l + 1, w)
            val b = rect.bottom.coerceIn(t + 1, h)
            val cw = r - l
            val ch = b - t
            if (cw < 40 || ch < 20) return
            val crop = Bitmap.createBitmap(upright, l, t, cw, ch)
            val fused = try {
                fuseSegmentsAdaptive(crop, invert = invert, thickPasses = 2, blockRadius = max(10, min(cw, ch) / 5), bias = 9)
            } finally {
                crop.recycle()
            }
            val txt = try {
                recognizeWithBoxes(fused)?.text?.trim().orEmpty()
            } finally {
                fused.recycle()
            }
            if (txt.isNotBlank()) {
                results.add("$label: ${txt.replace("\n", " ")}")
            }
        }

        // Tokheim-style window: Amount & Volume sit stacked BETWEEN "Amount" and "Volume" labels
        if (amountBox != null && volumeBox != null && volumeBox.top > amountBox.bottom + 40) {
            val padX = (max(amountBox.width(), volumeBox.width()) * 0.65f).toInt()
            val cx = (amountBox.centerX() + volumeBox.centerX()) / 2
            val midY = (amountBox.bottom + volumeBox.top) / 2
            // Top half = Amount
            scanCrop(Rect(cx - padX, amountBox.bottom, cx + padX, midY + 12), "Amount")
            // Bottom half = Volume
            scanCrop(Rect(cx - padX, midY - 12, cx + padX, volumeBox.top), "Volume")
        }

        // Rate window sits right ABOVE "Rate (/L)" label (Tokheim) or BELOW it
        if (rateBox != null) {
            val boxH = (rateBox.height() * 2.4f).toInt().coerceAtLeast(80)
            val padX = (rateBox.width() * 0.35f).toInt().coerceAtLeast(40)
            scanCrop(Rect(rateBox.left - padX, rateBox.top - boxH, rateBox.right + padX, rateBox.top + 4), "Rate")
            scanCrop(Rect(rateBox.left - padX, rateBox.bottom - 4, rateBox.right + padX, rateBox.bottom + boxH), "Rate")
        }

        return results.joinToString("\n")
    }

    suspend fun recognizeOdoFromFile(file: File, preferTrip: Boolean): Pair<String, ParsedOdoDisplay> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext "" to ParsedOdoDisplay()
        val upright = decodeUprightBitmap(file, maxDim = 1400) ?: return@withContext "" to ParsedOdoDisplay()
        try {
            val angles = listOf(0f, 90f, 270f, 65f, 295f)
            var bestPair: Pair<String, ParsedOdoDisplay>? = null
            var bestScore = -1

            for (angle in angles) {
                val img = if (angle == 0f) upright else rotateBitmap(upright, angle)
                try {
                    // Try original rotated first
                    val raw1 = recognizeWithBoxes(img)?.text.orEmpty()
                    val p1 = parseOdometerDisplay(raw1, preferTrip)
                    val s1 = scoreOdo(p1, preferTrip)
                    if (s1 > bestScore) { bestScore = s1; bestPair = raw1 to p1 }
                    if (p1.odoKm != null && p1.tripKm != null) return@withContext raw1 to p1

                    // Adaptive fused pass on the same angle (dramatically improves LCD digits!)
                    val fused = fuseSegmentsAdaptive(img, invert = false, thickPasses = 1, blockRadius = 18, bias = 10)
                    val raw2 = try { recognizeWithBoxes(fused)?.text.orEmpty() } finally { fused.recycle() }
                    val p2 = parseOdometerDisplay(raw2, preferTrip)
                    val s2 = scoreOdo(p2, preferTrip)
                    if (s2 > bestScore) { bestScore = s2; bestPair = raw2 to p2 }
                    if (p2.odoKm != null && p2.tripKm != null) return@withContext raw2 to p2

                    // Inverted fused pass on key angles (negative white-on-black digital bike meters)
                    if (angle == 0f || angle == 90f) {
                        val inv = fuseSegmentsAdaptive(img, invert = true, thickPasses = 1, blockRadius = 18, bias = 12)
                        val raw3 = try { recognizeWithBoxes(inv)?.text.orEmpty() } finally { inv.recycle() }
                        val p3 = parseOdometerDisplay(raw3, preferTrip)
                        val s3 = scoreOdo(p3, preferTrip)
                        if (s3 > bestScore) { bestScore = s3; bestPair = raw3 to p3 }
                        if (p3.odoKm != null && p3.tripKm != null) return@withContext raw3 to p3
                    }
                } finally {
                    if (img != upright) img.recycle()
                }
            }

            bestPair ?: ("" to ParsedOdoDisplay())
        } finally {
            upright.recycle()
        }
    }

    private fun scoreOdo(p: ParsedOdoDisplay, preferTrip: Boolean): Int {
        var score = 0
        if (p.odoKm != null) score += 12
        if (p.tripKm != null) score += 10
        if (p.odoKm != null && p.tripKm != null) score += 10
        if (p.readingKm != null) score += 3
        if (preferTrip && p.tripKm != null) score += 4
        if (!preferTrip && p.odoKm != null) score += 4
        val v = p.odoKm ?: p.readingKm ?: 0.0
        if (v in 500.0..300_000.0 && !p.detectedTrip) score += 3
        return score
    }

    suspend fun recognizePumpFromUri(context: Context, uri: Uri): Pair<String, ParsedPumpDisplay> = withTempCopy(context, uri) {
        recognizePumpFromFile(it)
    } ?: ("" to ParsedPumpDisplay())

    suspend fun recognizeOdoFromUri(context: Context, uri: Uri, preferTrip: Boolean): Pair<String, ParsedOdoDisplay> = withTempCopy(context, uri) {
        recognizeOdoFromFile(it, preferTrip)
    } ?: ("" to ParsedOdoDisplay())

    private suspend fun <T> withTempCopy(context: Context, uri: Uri, block: suspend (File) -> T): T? = withContext(Dispatchers.IO) {
        val tmp = File(context.cacheDir, "scan_tmp/pick_${System.currentTimeMillis()}.jpg")
        tmp.parentFile?.mkdirs()
        try {
            val copied = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                } != null
            }.getOrDefault(false)
            if (!copied) null else block(tmp)
        } finally {
            runCatching { tmp.delete() }
        }
    }

    private fun pickBetterPump(a: Pair<String, ParsedPumpDisplay>, b: Pair<String, ParsedPumpDisplay>): Pair<String, ParsedPumpDisplay> {
        fun score(p: ParsedPumpDisplay): Int {
            var s = 0
            if (p.mathVerified) s += 30
            if (p.totalCost != null) s += 4
            if (p.liters != null) s += 4
            if (p.pricePerLiter != null) s += 3
            return s
        }
        return if (score(b.second) > score(a.second)) b else a
    }

    private fun decodeUprightBitmap(file: File, maxDim: Int = 1400): Bitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        var sample = 1
        while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
            sample *= 2
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return@runCatching null

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return@runCatching raw
        val rotated = rotateBitmap(raw, degrees)
        if (rotated != raw) raw.recycle()
        rotated
    }.getOrNull()

    private fun rotateBitmap(src: Bitmap, degrees: Float): Bitmap {
        if (degrees == 0f) return src
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    /**
     * Fast integral-image adaptive threshold + morphological dark-stroke dilation.
     * Turns broken 7-segment LCD digits (even under sky reflection glare!) into crisp solid black-on-white strokes.
     */
    private fun fuseSegmentsAdaptive(
        src: Bitmap,
        invert: Boolean,
        thickPasses: Int,
        blockRadius: Int,
        bias: Int
    ): Bitmap {
        val w = src.width
        val h = src.height
        val size = w * h
        val pixels = IntArray(size)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = IntArray(size)
        for (i in 0 until size) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val lum = (r * 299 + g * 587 + b * 114) / 1000
            gray[i] = if (invert) 255 - lum else lum
        }

        // Build integral image (row-major, (w+1) x (h+1)) for O(1) local mean per pixel
        val stride = w + 1
        val integral = LongArray(stride * (h + 1))
        for (y in 0 until h) {
            var rowSum = 0L
            val rowOff = y * w
            val intRow = (y + 1) * stride
            val prevIntRow = y * stride
            for (x in 0 until w) {
                rowSum += gray[rowOff + x]
                integral[intRow + x + 1] = integral[prevIntRow + x + 1] + rowSum
            }
        }

        // Binary mask: true = ink (dark LCD segment)
        var mask = BooleanArray(size)
        val rad = blockRadius.coerceIn(6, 40)
        for (y in 0 until h) {
            val y0 = max(0, y - rad)
            val y1 = min(h, y + rad + 1)
            val rowOff = y * w
            val i0 = y0 * stride
            val i1 = y1 * stride
            for (x in 0 until w) {
                val x0 = max(0, x - rad)
                val x1 = min(w, x + rad + 1)
                val area = (x1 - x0) * (y1 - y0)
                val sum = integral[i1 + x1] - integral[i0 + x1] - integral[i1 + x0] + integral[i0 + x0]
                val mean = (sum / area).toInt()
                mask[rowOff + x] = gray[rowOff + x] < (mean - bias)
            }
        }

        // Dilate dark pixels slightly to bridge the hairline gaps between 7-segment LCD bars!
        repeat(thickPasses.coerceIn(0, 3)) {
            val next = BooleanArray(size)
            for (y in 1 until h - 1) {
                val r0 = (y - 1) * w
                val r1 = y * w
                val r2 = (y + 1) * w
                for (x in 1 until w - 1) {
                    next[r1 + x] = mask[r1 + x] ||
                        mask[r1 + x - 1] || mask[r1 + x + 1] ||
                        mask[r0 + x] || mask[r2 + x]
                }
            }
            mask = next
        }

        val outPixels = IntArray(size)
        for (i in 0 until size) {
            outPixels[i] = if (mask[i]) Color.BLACK else Color.WHITE
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPixels, 0, w, 0, 0, w, h)
        return out
    }

    private suspend fun recognizeWithBoxes(bitmap: Bitmap): Text? = suspendCancellableCoroutine { cont ->
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(null)
            }
            .addOnCompleteListener {
                runCatching { recognizer.close() }
            }
    }

    /**
     * Parses text read from a petrol pump dispenser display (handles both labels ABOVE values
     * and Tokheim-style labels BELOW values, excludes Density/Nozzle/Kg/m³, verifies Rate × Liters ≈ Amount).
     */
    fun parsePumpDisplay(rawText: String): ParsedPumpDisplay {
        if (rawText.isBlank()) return ParsedPumpDisplay(rawText = rawText)
        val normalized = normalizeLedText(rawText)
        val lines = normalized.lines().map { it.trim() }.filter { it.isNotEmpty() }

        val cleanLines = mutableListOf<String>()
        var skipNext = false
        for (l in lines) {
            val lower = l.lowercase(Locale.US)
            if (skipNext) {
                skipNext = false
                if (!lower.any { it.isLetter() }) continue
            }
            if ("density" in lower || "kg/m" in lower || "nozzle" in lower || "batch" in lower || "pump no" in lower) {
                val withoutDensity = l.replace(Regex("""\b7\d{2}\.\d\b|\b8\d{2}\.\d\b"""), " ")
                if (Regex("""\d""").containsMatchIn(withoutDensity) && ("rate" in lower || "vol" in lower || "amt" in lower || "amount" in lower)) {
                    cleanLines.add(withoutDensity)
                }
                continue
            }
            cleanLines.add(l)
        }
        val cleanText = cleanLines.joinToString("\n")

        var cost: Double? = null
        var liters: Double? = null
        var rate: Double? = null

        val costRx = Regex("""(?:sale|amt|amount|total|rs\.?|inr|₹)\s*(?:\([^)]*\))?\s*[:=\-]?\s*([\d,]+\.\d{1,2}|\d{2,6})""", RegexOption.IGNORE_CASE)
        val volRx = Regex("""(?:vol(?:ume)?|ltrs?|liters?|litres?|qty)\s*(?:\([^)]*\))?\s*[:=\-]?\s*([\d,]+\.\d{1,3}|\d{1,3})""", RegexOption.IGNORE_CASE)
        val rateRx = Regex("""(?:rate|price|rs\s*/\s*l|₹\s*/\s*l)\s*(?:\([^)]*\))?\s*[:=\-]?\s*([\d]{2,3}\.\d{1,2})""", RegexOption.IGNORE_CASE)

        for (i in cleanLines.indices) {
            val l = cleanLines[i]
            val lower = l.lowercase(Locale.US)
            if (rate == null) {
                rateRx.find(l)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
                    ?.takeIf { it in 45.0..180.0 }?.let { rate = it }
                if (rate == null && ("rate" in lower || "/l" in lower)) {
                    extractFirstNumber(cleanLines.getOrNull(i + 1))?.takeIf { it in 45.0..180.0 }?.let { rate = it }
                    if (rate == null) {
                        extractLastNumber(cleanLines.getOrNull(i - 1))?.takeIf { it in 45.0..180.0 }?.let { rate = it }
                    }
                }
            }
            if (liters == null) {
                volRx.find(l)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
                    ?.takeIf { it in 0.2..150.0 }?.let { liters = it }
                if (liters == null && ("vol" in lower || "ltr" in lower || "liter" in lower || "litre" in lower)) {
                    extractLastNumber(cleanLines.getOrNull(i - 1))?.takeIf { it in 0.2..150.0 }?.let { liters = it }
                    if (liters == null) {
                        extractFirstNumber(cleanLines.getOrNull(i + 1))?.takeIf { it in 0.2..150.0 }?.let { liters = it }
                    }
                }
            }
            if (cost == null && "/l" !in lower) {
                costRx.find(l)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
                    ?.takeIf { it in 20.0..25_000.0 }?.let { cost = it }
                if (cost == null && ("sale" in lower || "amt" in lower || "amount" in lower)) {
                    extractFirstNumber(cleanLines.getOrNull(i + 1))?.takeIf { it in 20.0..25_000.0 }?.let { cost = it }
                }
            }
        }

        val rawNums = Regex("""(?<!\d)(\d{1,6}(?:\.\d{1,3})?)(?!\d)""")
            .findAll(cleanText.replace(",", ""))
            .mapNotNull { m ->
                val raw = m.groupValues[1]
                val v = raw.toDoubleOrNull() ?: return@mapNotNull null
                if (v <= 0.2 || v > 999_999.0) null else (raw to v)
            }
            .toList()

        val candidates = mutableListOf<Triple<Int, Double, Double>>()
        rawNums.forEachIndexed { idx, (raw, n) ->
            if (n <= 25_000.0) candidates.add(Triple(idx, n, 0.0))
            if (!raw.contains('.') && raw.length in 3..6) {
                val div100 = n / 100.0
                if (div100 in 0.5..25_000.0) candidates.add(Triple(idx, div100, 0.002))
            }
        }

        var mathVerified = false
        if (cost != null && liters != null && rate != null) {
            mathVerified = abs(rate!! * liters!! - cost!!) / cost!!.coerceAtLeast(1.0) <= 0.04
        }

        if (!mathVerified) {
            var bestScore = Double.MAX_VALUE
            var bestTriplet: Triple<Double, Double, Double>? = null
            for (i in candidates.indices) {
                val (rIdx, r, rPen) = candidates[i]
                if (r !in 45.0..180.0) continue
                for (j in candidates.indices) {
                    val (vIdx, v, vPen) = candidates[j]
                    if (vIdx == rIdx || v !in 0.2..120.0) continue
                    val prod = r * v
                    for (k in candidates.indices) {
                        val (aIdx, a, aPen) = candidates[k]
                        if (aIdx == rIdx || aIdx == vIdx) continue
                        if (a !in 20.0..25_000.0 || a < r * 0.15) continue
                        if (r < 60.0 && v in 75.0..140.0) continue
                        val relErr = abs(prod - a) / a
                        if (relErr <= 0.04) {
                            val rateBias = if (r in 80.0..135.0) 0.0 else 0.015
                            val score = relErr + rPen + vPen + aPen + rateBias
                            if (score < bestScore) {
                                bestScore = score
                                bestTriplet = Triple(a, v, r)
                            }
                        }
                    }
                }
            }
            if (bestTriplet != null) {
                cost = bestTriplet.first
                liters = bestTriplet.second
                rate = bestTriplet.third
                mathVerified = true
            }
        }

        if (!mathVerified && rate != null && rate!! > 140.0) {
            rate = null
        }
        if (cost != null && cost!! in 680.0..860.0 && liters == null && rate != null) {
            cost = null
        }
        if (cost != null && rate != null && liters == null && rate!! > 0.0) {
            liters = ((cost!! / rate!!) * 100.0).toInt() / 100.0
        } else if (cost != null && liters != null && rate == null && liters!! > 0.0) {
            rate = ((cost!! / liters!!) * 100.0).toInt() / 100.0
        } else if (liters != null && rate != null && cost == null) {
            cost = ((liters!! * rate!!) * 100.0).toInt() / 100.0
        }

        return ParsedPumpDisplay(
            totalCost = cost,
            liters = liters,
            pricePerLiter = rate,
            mathVerified = mathVerified,
            rawText = rawText.trim()
        )
    }

    /**
     * Parses text read from a bike/car digital instrument cluster.
     * Extracts BOTH ODO and Trip readings when visible, while ignoring km/h speed/avg, clock, RPM, and time.
     */
    fun parseOdometerDisplay(rawText: String, preferTrip: Boolean = false): ParsedOdoDisplay {
        if (rawText.isBlank()) return ParsedOdoDisplay(rawText = rawText)
        val normalized = normalizeLedText(rawText)
        val cleaned = normalized
            .replace(Regex("""\d+\s*km\s*/\s*h""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\b\d{1,2}\s*h\s*\d{1,2}\s*m\b""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\b\d{1,2}:\d{2}\b"""), " ")

        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotEmpty() }

        var tripVal: Double? = Regex("""trip\s*[ab12]?\s*[:=\-]?\s*(\d{1,4}(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
            .find(cleaned)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            ?.takeIf { it in 0.5..2500.0 && it != 1.0 && it != 2.0 }
        if (tripVal == null) {
            for (i in lines.indices) {
                if ("trip" in lines[i].lowercase(Locale.US)) {
                    val nextNum = extractFirstNumber(lines.getOrNull(i + 1))
                        ?.takeIf { it in 0.5..2500.0 }
                    if (nextNum != null) {
                        tripVal = nextNum
                        break
                    }
                }
            }
        }

        var odoVal: Double? = Regex("""(?:odo(?:meter)?|total)\s*[:=\-]?\s*(\d{2,6}(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
            .find(cleaned.replace(",", ""))?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            ?.takeIf { it in 10.0..999_999.0 }
        if (odoVal == null) {
            for (i in lines.indices) {
                val l = lines[i].lowercase(Locale.US)
                if ("odo" in l || "total" in l) {
                    val nextNum = extractFirstNumber(lines.getOrNull(i + 1))
                        ?.takeIf { it in 10.0..999_999.0 }
                    if (nextNum != null) {
                        odoVal = nextNum
                        break
                    }
                }
            }
        }

        val kmMatches = Regex("""(\d{1,6}(?:\.\d{1,2})?)\s*k\.?m\.?\b""", RegexOption.IGNORE_CASE)
            .findAll(cleaned.replace(",", ""))
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .toList()
        if (odoVal == null) {
            odoVal = kmMatches.filter { it >= 500.0 && it != tripVal }.maxOrNull()
        }
        if (tripVal == null) {
            tripVal = kmMatches.firstOrNull { it in 0.5..2500.0 && it != odoVal && it != it.toInt().toDouble() }
        }

        if (odoVal == null && tripVal == null) {
            val bare = Regex("""(?<!\d)(\d{1,6}(?:\.\d{1,2})?)(?!\d)""")
                .findAll(cleaned.replace(",", ""))
                .mapNotNull { it.groupValues[1].toDoubleOrNull() }
                .toList()
            if (preferTrip) {
                tripVal = bare.firstOrNull { it in 1.0..1999.9 && it != it.toInt().toDouble() }
                    ?: bare.firstOrNull { it in 1.0..1999.9 }
            } else {
                odoVal = bare.filter { it in 2500.0..999_999.0 }.maxOrNull()
                    ?: bare.filter { it in 100.0..999_999.0 }.maxOrNull()
            }
        }

        val (picked, isTrip) = when {
            preferTrip && tripVal != null -> tripVal to true
            !preferTrip && odoVal != null -> odoVal to false
            tripVal != null -> tripVal to true
            odoVal != null -> odoVal to false
            else -> null to false
        }

        return ParsedOdoDisplay(
            readingKm = picked,
            detectedTrip = isTrip,
            odoKm = odoVal,
            tripKm = tripVal,
            rawText = rawText.trim()
        )
    }

    private fun extractFirstNumber(line: String?): Double? {
        if (line.isNullOrBlank()) return null
        return Regex("""(\d{1,6}(?:\.\d{1,3})?)""").find(line.replace(",", ""))?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    }

    private fun extractLastNumber(line: String?): Double? {
        if (line.isNullOrBlank()) return null
        return Regex("""(\d{1,6}(?:\.\d{1,3})?)""").findAll(line.replace(",", "")).lastOrNull()?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    }

    private fun normalizeLedText(raw: String): String {
        val fixDots = raw
            .replace(Regex("""(?<=\d)[ \t]*\.[ \t]*(?=\d)"""), ".")
            .replace(Regex("""(?<![\d.])(\d{1,2})[ \t]+(\d{2}\.\d{1,2})(?!\d)"""), "$1$2")
        return fixDots.split(Regex("""(?<=[\s\n])|(?=[\s\n])""")).joinToString("") { token ->
            val digitCount = token.count { it.isDigit() }
            if (digitCount >= 2 && token.all { it.isDigit() || it in ".,oOQDliI|!SsBZgqb" }) {
                token
                    .replace(Regex("[oOQD]"), "0")
                    .replace(Regex("[liI|!]"), "1")
                    .replace(Regex("[Ss]"), "5")
                    .replace("B", "8")
                    .replace("Z", "2")
                    .replace("b", "6")
                    .replace(Regex("[gq]"), "9")
            } else {
                token
            }
        }
    }
}
