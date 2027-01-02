package com.motofuel.tracker.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.content.FileProvider
import com.motofuel.tracker.model.AppTheme
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.FuelStats
import com.motofuel.tracker.model.FuelType
import java.io.File
import kotlin.math.ceil

/**
 * Generates crisp 1080x1350 shareable PNG cards (Mileage summary & Trip Fuel Split)
 * ready for WhatsApp, Instagram Stories, and group-ride chats.
 */
object ShareCardExporter {

    private const val WIDTH = 1080
    private const val HEIGHT = 1350

    private data class CardColors(
        val bgTop: Int,
        val bgBottom: Int,
        val card: Int,
        val border: Int,
        val accent: Int,
        val secondary: Int,
        val text: Int,
        val muted: Int,
        val good: Int,
        val alert: Int
    )

    private fun colorsFor(theme: AppTheme): CardColors = when (theme) {
        AppTheme.TITANIUM -> CardColors(
            bgTop = Color.parseColor("#EEF4FF"),
            bgBottom = Color.parseColor("#DCE6F5"),
            card = Color.parseColor("#FFFFFF"),
            border = Color.parseColor("#CBD5E1"),
            accent = Color.parseColor("#2563EB"),
            secondary = Color.parseColor("#0F766E"),
            text = Color.parseColor("#0F172A"),
            muted = Color.parseColor("#64748B"),
            good = Color.parseColor("#15803D"),
            alert = Color.parseColor("#DC2626")
        )
        AppTheme.RALLY -> CardColors(
            bgTop = Color.parseColor("#1C130C"),
            bgBottom = Color.parseColor("#0E0A07"),
            card = Color.parseColor("#251A11"),
            border = Color.parseColor("#4A3525"),
            accent = Color.parseColor("#FF6B1A"),
            secondary = Color.parseColor("#F5C451"),
            text = Color.parseColor("#FAF5EE"),
            muted = Color.parseColor("#B8A896"),
            good = Color.parseColor("#4ADE80"),
            alert = Color.parseColor("#FB7185")
        )
        AppTheme.CYBER -> CardColors(
            bgTop = Color.parseColor("#120A2E"),
            bgBottom = Color.parseColor("#060314"),
            card = Color.parseColor("#1B1142"),
            border = Color.parseColor("#3B2D78"),
            accent = Color.parseColor("#00F0FF"),
            secondary = Color.parseColor("#FF2E93"),
            text = Color.parseColor("#F4F3FF"),
            muted = Color.parseColor("#9C96C9"),
            good = Color.parseColor("#34D399"),
            alert = Color.parseColor("#FF4D6D")
        )
        AppTheme.STEALTH -> CardColors(
            bgTop = Color.parseColor("#14161A"),
            bgBottom = Color.parseColor("#090A0C"),
            card = Color.parseColor("#1C1F24"),
            border = Color.parseColor("#2F353E"),
            accent = Color.parseColor("#A3E635"),
            secondary = Color.parseColor("#E5E7EB"),
            text = Color.parseColor("#FFFFFF"),
            muted = Color.parseColor("#9CA3AF"),
            good = Color.parseColor("#A3E635"),
            alert = Color.parseColor("#F87171")
        )
    }

    fun calculateSplitPerPerson(totalCostInr: Double, riders: Int): Double {
        val count = riders.coerceAtLeast(1)
        return ceil((totalCostInr / count) * 100.0) / 100.0
    }

    fun shareMileageCard(
        context: Context,
        vehicleName: String,
        stats: FuelStats,
        theme: AppTheme,
        currencySymbol: String = "₹",
        registrationNumber: String = "",
        fuelType: FuelType = FuelType.PETROL
    ): Boolean = runCatching {
        val effUnit = fuelType.efficiencyUnit
        val col = colorsFor(theme)
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawBackground(canvas, col)

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Header badge
        drawPill(canvas, 84f, 110f, 390f, 174f, col.accent, col.card, if (fuelType.isElectric) "MOTOFUEL • EV STATS" else "MOTOFUEL • MILEAGE", 24f)

        // Vehicle name
        p.color = col.text
        p.textSize = 68f
        p.isFakeBoldText = true
        canvas.drawText(vehicleName.take(22), 84f, 278f, p)

        p.color = col.muted
        p.textSize = 32f
        p.isFakeBoldText = false
        val subLine = if (registrationNumber.isNotBlank()) {
            "${registrationNumber.uppercase()} • ${Formatters.dateFull(System.currentTimeMillis())}"
        } else {
            "${if (fuelType.isElectric) "Verified charge-to-charge efficiency" else "Verified tank-to-tank efficiency"} • ${Formatters.dateFull(System.currentTimeMillis())}"
        }
        canvas.drawText(subLine, 84f, 330f, p)

        // Hero card
        val heroRect = RectF(72f, 390f, WIDTH - 72f, 770f)
        drawRoundedCard(canvas, heroRect, col.card, col.border, 44f)

        p.color = col.muted
        p.textSize = 30f
        p.isFakeBoldText = true
        canvas.drawText(if (fuelType.isElectric) "LAST-CHARGE EFFICIENCY" else "LAST-TANK MILEAGE", 124f, 470f, p)

        val heroValue = Formatters.mileage(stats.lastTankMileageKmPerL ?: stats.overallAvgMileageKmPerL)
        p.color = col.accent
        p.textSize = 180f
        p.isFakeBoldText = true
        canvas.drawText(heroValue, 118f, 650f, p)
        val numW = p.measureText(heroValue)

        p.color = col.text
        p.textSize = 56f
        canvas.drawText(effUnit, 138f + numW, 650f, p)

        val avgStr = if (stats.overallAvgMileageKmPerL != null) "${Formatters.mileage(stats.overallAvgMileageKmPerL)} $effUnit" else "— $effUnit"
        val bestStr = if (stats.bestTankMileageKmPerL != null) "${Formatters.mileage(stats.bestTankMileageKmPerL)} $effUnit" else "— $effUnit"

        val delta = stats.mileageDeltaVsAvg
        if (delta != null) {
            p.color = if (delta >= 0.0) col.good else col.alert
            p.textSize = 34f
            p.isFakeBoldText = true
            canvas.drawText("${Formatters.signedDelta(delta)} $effUnit vs overall avg", 124f, 720f, p)
        } else {
            p.color = col.secondary
            p.textSize = 32f
            p.isFakeBoldText = true
            canvas.drawText("Overall Avg: $avgStr", 124f, 720f, p)
        }

        // 2x2 stat grid
        drawStatBox(canvas, 72f, 816f, 524f, 1016f, col, "OVERALL AVG", avgStr, col.secondary)
        drawStatBox(canvas, 556f, 816f, WIDTH - 72f, 1016f, col, "COST / KM", Formatters.costPerKm(stats.costPerKm, currencySymbol), col.text)
        drawStatBox(canvas, 72f, 1048f, 524f, 1248f, col, if (fuelType.isElectric) "BEST CHARGE" else "BEST TANK", bestStr, col.good)
        drawStatBox(canvas, 556f, 1048f, WIDTH - 72f, 1248f, col, "THIS MONTH", Formatters.money(stats.monthlySpend, currencySymbol), col.accent)

        // Footer
        p.color = col.muted
        p.textSize = 26f
        p.isFakeBoldText = false
        p.textAlign = Paint.Align.CENTER
        canvas.drawText("Tracked 100% offline with MotoFuel • Zero Ads • ₹ INR", WIDTH / 2f, 1308f, p)

        shareBitmap(
            context = context,
            bitmap = bmp,
            fileName = "motofuel_mileage_card.png",
            subject = "$vehicleName Efficiency Card",
            caption = "$vehicleName: $heroValue $effUnit (Avg $avgStr, ${Formatters.costPerKm(stats.costPerKm, currencySymbol)}) — tracked with MotoFuel\nhttps://github.com/GuntuDurgaSaiPrasad/MotoFuel/releases/latest"
        )
    }.getOrDefault(false)

    fun shareTripSplitCard(
        context: Context,
        destination: String,
        distanceKm: Double,
        litersNeeded: Double,
        totalCostInr: Double,
        riders: Int,
        mileageKmPerL: Double,
        pricePerL: Double,
        tankOk: Boolean?,
        theme: AppTheme,
        currencySymbol: String = "₹",
        fuelType: FuelType = FuelType.PETROL
    ): Boolean = runCatching {
        val qtyUnit = fuelType.quantityUnit
        val effUnit = fuelType.efficiencyUnit
        val count = riders.coerceAtLeast(1)
        val perPerson = calculateSplitPerPerson(totalCostInr, count)
        val col = colorsFor(theme)
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawBackground(canvas, col)

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        drawPill(canvas, 84f, 110f, 410f, 174f, col.accent, col.card, "MOTOFUEL • TRIP SPLIT", 24f)

        p.color = col.text
        p.textSize = 62f
        p.isFakeBoldText = true
        canvas.drawText(destination.ifBlank { "Road Trip" }.take(24), 84f, 274f, p)

        p.color = col.muted
        p.textSize = 32f
        p.isFakeBoldText = false
        canvas.drawText("${"%.1f".format(distanceKm)} km • ${"%.1f".format(mileageKmPerL)} $effUnit • ${Formatters.money(pricePerL, currencySymbol)}/$qtyUnit", 84f, 328f, p)

        // Hero Split Box
        val heroRect = RectF(72f, 390f, WIDTH - 72f, 770f)
        drawRoundedCard(canvas, heroRect, col.card, col.border, 44f)

        p.color = col.muted
        p.textSize = 30f
        p.isFakeBoldText = true
        val costWord = if (fuelType.isElectric) "CHARGE" else "FUEL"
        canvas.drawText(if (count > 1) "EACH PERSON PAYS ($count RIDERS)" else "ESTIMATED TRIP $costWord COST", 124f, 470f, p)

        val splitStr = Formatters.moneyCompact(perPerson, currencySymbol)
        p.color = col.accent
        p.textSize = 162f
        p.isFakeBoldText = true
        canvas.drawText(splitStr, 118f, 650f, p)

        val statusMsg = when (tankOk) {
            true -> if (fuelType.isElectric) "Current charge is enough for this trip" else "Current tank is enough for this trip"
            false -> if (fuelType.isElectric) "Plan a charging stop on the way" else "Plan a refuel stop on the way"
            null -> "Estimate based on your entered efficiency"
        }
        p.color = when (tankOk) {
            true -> col.good
            false -> col.alert
            null -> col.secondary
        }
        p.textSize = 32f
        p.isFakeBoldText = true
        canvas.drawText(statusMsg, 124f, 720f, p)

        drawStatBox(canvas, 72f, 816f, 524f, 1016f, col, "TOTAL $costWord COST", Formatters.money(totalCostInr, currencySymbol), col.text)
        drawStatBox(canvas, 556f, 816f, WIDTH - 72f, 1016f, col, if (fuelType.isElectric) "ENERGY NEEDED" else "FUEL NEEDED", Formatters.quantity(litersNeeded, qtyUnit), col.secondary)
        drawStatBox(canvas, 72f, 1048f, 524f, 1248f, col, "DISTANCE", "${"%.1f".format(distanceKm)} km", col.text)
        drawStatBox(canvas, 556f, 1048f, WIDTH - 72f, 1248f, col, "SPLIT BY", if (count == 1) "Solo" else "$count riders", col.accent)

        p.color = col.muted
        p.textSize = 26f
        p.isFakeBoldText = false
        p.textAlign = Paint.Align.CENTER
        canvas.drawText("Plan trips & split costs offline with MotoFuel", WIDTH / 2f, 1308f, p)

        val splitText = if (count > 1) {
            "${Formatters.money(totalCostInr, currencySymbol)} ÷ $count = ${Formatters.money(perPerson, currencySymbol)}/person"
        } else {
            Formatters.money(totalCostInr, currencySymbol)
        }
        shareBitmap(
            context = context,
            bitmap = bmp,
            fileName = "motofuel_trip_split.png",
            subject = "Trip Split — ${destination.ifBlank { "Road Trip" }}",
            caption = "Trip to ${destination.ifBlank { "Road Trip" }} (${"%.1f".format(distanceKm)} km): ${Formatters.quantity(litersNeeded, qtyUnit)} • $splitText\nCalculated with MotoFuel: https://github.com/GuntuDurgaSaiPrasad/MotoFuel/releases/latest"
        )
    }.getOrDefault(false)

    private fun drawBackground(canvas: Canvas, col: CardColors) {
        val bgPaint = Paint().apply {
            shader = LinearGradient(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), col.bgTop, col.bgBottom, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)
    }

    private fun drawRoundedCard(canvas: Canvas, rect: RectF, fillColor: Int, borderColor: Int, radius: Float) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor; style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = borderColor; style = Paint.Style.STROKE; strokeWidth = 3f }
        canvas.drawRoundRect(rect, radius, radius, fill)
        canvas.drawRoundRect(rect, radius, radius, stroke)
    }

    private fun drawPill(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, bg: Int, fg: Int, text: String, size: Float) {
        val r = RectF(left, top, right, bottom)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg }
        canvas.drawRoundRect(r, (bottom - top) / 2f, (bottom - top) / 2f, p)
        p.color = fg
        p.textSize = size
        p.isFakeBoldText = true
        p.textAlign = Paint.Align.CENTER
        val y = (top + bottom) / 2f - (p.descent() + p.ascent()) / 2f
        canvas.drawText(text, (left + right) / 2f, y, p)
    }

    private fun drawStatBox(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        col: CardColors,
        label: String,
        value: String,
        valColor: Int
    ) {
        drawRoundedCard(canvas, RectF(left, top, right, bottom), col.card, col.border, 30f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = col.muted
        p.textSize = 24f
        p.isFakeBoldText = true
        canvas.drawText(label, left + 34f, top + 66f, p)

        p.color = valColor
        p.textSize = 50f
        p.isFakeBoldText = true
        canvas.drawText(value.take(14), left + 34f, top + 144f, p)
    }

    private fun shareBitmap(
        context: Context,
        bitmap: Bitmap,
        fileName: String,
        subject: String,
        caption: String
    ): Boolean {
        val dir = File(context.cacheDir, "share_cards").apply { mkdirs() }
        val file = File(dir, fileName)
        file.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 95, out) }
        bitmap.recycle()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, subject))
        return true
    }
}
