package com.motofuel.tracker.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs

/**
 * Online AI Vision reader powered by Gemini Flash via the official Interactions REST API.
 * Used when mobile data / Wi-Fi is ON and the user has provided their own API key locally
 * (never hardcoded in the APK or exported in backups).
 */
object CloudVisionScanner {

    private const val PREFS_NAME = "motofuel_ai"
    private const val KEY_GEMINI_API_KEY = "gemini_api_key"
    private const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/interactions"
    private const val API_REVISION = "2026-05-20"
    private const val MODEL = "gemini-3.6-flash"
    const val API_KEY_HELP_URL = "https://aistudio.google.com/apikey"

    fun getApiKey(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_GEMINI_API_KEY, "")
            .orEmpty()
            .trim()

    fun saveApiKey(context: Context, key: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GEMINI_API_KEY, key.trim())
            .apply()
    }

    fun hasApiKey(context: Context): Boolean = getApiKey(context).isNotBlank()

    suspend fun scanPumpFile(context: Context, file: File): Result<ParsedPumpDisplay> = withContext(Dispatchers.IO) {
        val key = getApiKey(context)
        if (key.isBlank()) return@withContext Result.failure(IllegalStateException("NO_API_KEY"))
        val jpegBytes = encodeResizedUprightJpeg(file)
            ?: return@withContext Result.failure(IllegalStateException("Could not read photo"))
        val prompt = """
            Read this petrol/diesel pump dispenser display image (ignore any fuel Density Kg/m³ value, stickers, or pump numbers).
            Respond ONLY with valid compact JSON using these exact keys (use null if unreadable):
            {"amount": number_or_null, "liters": number_or_null, "rate": number_or_null}
            Ensure rate * liters is approximately equal to amount.
        """.trimIndent()
        callGeminiVision(key, jpegBytes, prompt).mapCatching { text ->
            val parsed = parsePumpJson(text)
            if (parsed.totalCost == null && parsed.liters == null && parsed.pricePerLiter == null) {
                error("Could not detect pump values")
            }
            parsed
        }
    }

    suspend fun scanPumpUri(context: Context, uri: Uri): Result<ParsedPumpDisplay> =
        withTempUriFile(context, uri) { scanPumpFile(context, it) }

    suspend fun scanOdoFile(context: Context, file: File, preferTrip: Boolean): Result<ParsedOdoDisplay> = withContext(Dispatchers.IO) {
        val key = getApiKey(context)
        if (key.isBlank()) return@withContext Result.failure(IllegalStateException("NO_API_KEY"))
        val jpegBytes = encodeResizedUprightJpeg(file)
            ?: return@withContext Result.failure(IllegalStateException("Could not read photo"))
        val prompt = """
            Read this bike or car digital instrument cluster image (it may be tilted or rotated sideways).
            Extract the total Odometer reading (ODO, in km) and any visible Trip meter reading (Trip 1 / Trip A / Trip B, in km).
            IGNORE speed (km/h), average speed (Avg km/h), clock time (e.g. 21:41 or 2141), trip duration (e.g. 9h 3m), RPM, gear, and date.
            Respond ONLY with valid compact JSON using these exact keys (use null if not visible):
            {"odo": number_or_null, "trip": number_or_null}
        """.trimIndent()
        callGeminiVision(key, jpegBytes, prompt).mapCatching { text ->
            val parsed = parseOdoJson(text, preferTrip)
            if (parsed.odoKm == null && parsed.tripKm == null) {
                error("Could not detect odometer or trip reading")
            }
            parsed
        }
    }

    suspend fun scanOdoUri(context: Context, uri: Uri, preferTrip: Boolean): Result<ParsedOdoDisplay> =
        withTempUriFile(context, uri) { scanOdoFile(context, it, preferTrip) }

    private suspend fun <T> withTempUriFile(context: Context, uri: Uri, block: suspend (File) -> Result<T>): Result<T> =
        withContext(Dispatchers.IO) {
            val tmp = File(context.cacheDir, "scan_tmp/cloud_${System.currentTimeMillis()}.jpg")
            tmp.parentFile?.mkdirs()
            try {
                val ok = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        tmp.outputStream().use { output -> input.copyTo(output) }
                    } != null
                }.getOrDefault(false)
                if (!ok) return@withContext Result.failure(IllegalStateException("Could not open photo"))
                block(tmp)
            } finally {
                runCatching { tmp.delete() }
            }
        }

    private fun callGeminiVision(apiKey: String, jpegBytes: ByteArray, prompt: String): Result<String> = runCatching {
        val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val payload = JSONObject().apply {
            put("model", MODEL)
            put(
                "input",
                JSONArray().apply {
                    put(
                        JSONObject().apply {
                            put("type", "text")
                            put("text", prompt)
                        }
                    )
                    put(
                        JSONObject().apply {
                            put("type", "image")
                            put("data", b64)
                            put("mime_type", "image/jpeg")
                        }
                    )
                }
            )
        }

        val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-goog-api-key", apiKey)
            setRequestProperty("Api-Revision", API_REVISION)
        }
        try {
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                error("AI scan failed (HTTP $code)")
            }
            extractOutputText(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun extractOutputText(rawBody: String): String {
        val root = JSONObject(rawBody)
        val direct = root.optString("output_text", "")
        if (direct.isNotBlank()) return direct

        // Fallback: walk steps[].content[] or outputs[]
        val steps = root.optJSONArray("steps")
        if (steps != null) {
            for (i in steps.length() - 1 downTo 0) {
                val step = steps.optJSONObject(i) ?: continue
                if (step.optString("type") == "model_output") {
                    val content = step.optJSONArray("content") ?: continue
                    for (j in 0 until content.length()) {
                        val c = content.optJSONObject(j) ?: continue
                        if (c.optString("type") == "text") {
                            val t = c.optString("text", "")
                            if (t.isNotBlank()) return t
                        }
                    }
                }
            }
        }
        val outputs = root.optJSONArray("outputs")
        if (outputs != null) {
            for (i in 0 until outputs.length()) {
                val o = outputs.optJSONObject(i) ?: continue
                val t = o.optString("text", "")
                if (t.isNotBlank()) return t
            }
        }
        return rawBody
    }

    fun parsePumpJson(raw: String): ParsedPumpDisplay {
        val jsonStr = extractJsonObject(raw) ?: return ParsedPumpDisplay(rawText = raw)
        val o = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return ParsedPumpDisplay(rawText = raw)
        var amount = o.optNullableDouble("amount")
        var liters = o.optNullableDouble("liters")
        var rate = o.optNullableDouble("rate")

        // Fill missing 3rd value if 2 came back cleanly
        if (amount != null && rate != null && liters == null && rate > 0.0) {
            liters = ((amount / rate) * 100.0).toInt() / 100.0
        } else if (amount != null && liters != null && rate == null && liters > 0.0) {
            rate = ((amount / liters) * 100.0).toInt() / 100.0
        } else if (liters != null && rate != null && amount == null) {
            amount = ((liters * rate) * 100.0).toInt() / 100.0
        }

        val verified = amount != null && liters != null && rate != null &&
            amount > 0.0 && abs(rate * liters - amount) / amount <= 0.04
        return ParsedPumpDisplay(
            totalCost = amount,
            liters = liters,
            pricePerLiter = rate,
            mathVerified = verified,
            rawText = raw.trim()
        )
    }

    fun parseOdoJson(raw: String, preferTrip: Boolean): ParsedOdoDisplay {
        val jsonStr = extractJsonObject(raw) ?: return ParsedOdoDisplay(rawText = raw)
        val o = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return ParsedOdoDisplay(rawText = raw)
        val odo = o.optNullableDouble("odo")
        val trip = o.optNullableDouble("trip")
        val (picked, isTrip) = when {
            preferTrip && trip != null -> trip to true
            !preferTrip && odo != null -> odo to false
            trip != null -> trip to true
            odo != null -> odo to false
            else -> null to false
        }
        return ParsedOdoDisplay(
            readingKm = picked,
            detectedTrip = isTrip,
            odoKm = odo,
            tripKm = trip,
            rawText = raw.trim()
        )
    }

    private fun extractJsonObject(text: String): String? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return text.substring(start, end + 1)
    }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDouble(key, Double.NaN)
        return if (v.isNaN() || v <= 0.0) null else v
    }

    private fun encodeResizedUprightJpeg(file: File, maxDim: Int = 1024): ByteArray? = runCatching {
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
        val deg = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val upright = if (deg != 0f) {
            val m = Matrix().apply { postRotate(deg) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true).also {
                if (it != raw) raw.recycle()
            }
        } else raw

        val baos = ByteArrayOutputStream()
        upright.compress(Bitmap.CompressFormat.JPEG, 80, baos)
        upright.recycle()
        baos.toByteArray()
    }.getOrNull()
}
