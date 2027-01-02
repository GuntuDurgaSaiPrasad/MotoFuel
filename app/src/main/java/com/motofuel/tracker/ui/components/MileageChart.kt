package com.motofuel.tracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.FuelEntry
import com.motofuel.tracker.model.MonthSummary
import com.motofuel.tracker.model.TankSegment
import com.motofuel.tracker.ui.theme.MotoFuelColors

@Composable
fun MileageTrendChart(
    segments: List<TankSegment>,
    overallAvg: Double?,
    modifier: Modifier = Modifier
) {
    val c = MotoFuelColors.current
    val recent = segments.takeLast(8)
    if (recent.isEmpty()) return

    val maxVal = (recent.maxOf { it.mileageKmPerL }.coerceAtLeast(overallAvg ?: 0.0) * 1.15).coerceAtLeast(10.0)
    val minVal = (recent.minOf { it.mileageKmPerL } * 0.7).coerceAtLeast(0.0)
    val span = (maxVal - minVal).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .padding(top = 6.dp, bottom = 4.dp)
        ) {
            val chartH = size.height
            val chartW = size.width
            val count = recent.size
            val slotW = chartW / count
            val barW = (slotW * 0.52f).coerceAtMost(36.dp.toPx())

            drawLine(
                color = c.cardBorder,
                start = Offset(0f, chartH),
                end = Offset(chartW, chartH),
                strokeWidth = 1.dp.toPx()
            )

            recent.forEachIndexed { idx, seg ->
                val ratio = ((seg.mileageKmPerL - minVal) / span).toFloat().coerceIn(0.08f, 1f)
                val barH = ratio * chartH
                val left = idx * slotW + (slotW - barW) / 2f
                val top = chartH - barH
                val color = if (idx == recent.lastIndex) {
                    c.primary
                } else if (overallAvg != null && seg.mileageKmPerL >= overallAvg) {
                    c.good.copy(alpha = 0.85f)
                } else {
                    c.secondary.copy(alpha = 0.75f)
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }

            if (overallAvg != null) {
                val avgRatio = ((overallAvg - minVal) / span).toFloat().coerceIn(0f, 1f)
                val avgY = chartH - avgRatio * chartH
                drawLine(
                    color = c.textSecondary.copy(alpha = 0.75f),
                    start = Offset(0f, avgY),
                    end = Offset(chartW, avgY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            recent.forEach { seg ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = Formatters.mileage(seg.mileageKmPerL),
                        color = c.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = Formatters.dateShort(seg.entry.timestampMs).substringBefore(" "),
                        color = c.textMuted,
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}

@Composable
fun MonthlySpendChart(
    summaries: List<MonthSummary>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val c = MotoFuelColors.current
    val recent = summaries.sortedBy { it.yearMonth }.takeLast(6)
    if (recent.isEmpty()) return

    val maxVal = recent.maxOf { it.totalSpend }.coerceAtLeast(1.0) * 1.12

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .padding(top = 6.dp, bottom = 4.dp)
        ) {
            val chartH = size.height
            val chartW = size.width
            val count = recent.size
            val slotW = chartW / count
            val barW = (slotW * 0.50f).coerceAtMost(40.dp.toPx())

            drawLine(
                color = c.cardBorder,
                start = Offset(0f, chartH),
                end = Offset(chartW, chartH),
                strokeWidth = 1.dp.toPx()
            )

            recent.forEachIndexed { idx, summary ->
                val ratio = (summary.totalSpend / maxVal).toFloat().coerceIn(0.06f, 1f)
                val barH = ratio * chartH
                val left = idx * slotW + (slotW - barW) / 2f
                val top = chartH - barH
                val color = if (idx == recent.lastIndex) c.primary else c.secondary.copy(alpha = 0.78f)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            recent.forEach { summary ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = Formatters.moneyCompact(summary.totalSpend, currencySymbol),
                        color = c.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = Formatters.shortMonth(summary.yearMonth),
                        color = c.textMuted,
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}

@Composable
fun PriceTrendChart(
    entries: List<FuelEntry>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val c = MotoFuelColors.current
    val recent = entries.filter { it.pricePerLiter > 0.0 }.sortedBy { it.odometerKm }.takeLast(8)
    if (recent.size < 2) return

    val maxVal = recent.maxOf { it.pricePerLiter } * 1.03
    val minVal = (recent.minOf { it.pricePerLiter } * 0.94).coerceAtLeast(0.0)
    val span = (maxVal - minVal).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .padding(top = 6.dp, bottom = 4.dp)
        ) {
            val chartH = size.height
            val chartW = size.width
            val count = recent.size
            val stepX = if (count > 1) chartW / (count - 1) else chartW

            drawLine(
                color = c.cardBorder,
                start = Offset(0f, chartH),
                end = Offset(chartW, chartH),
                strokeWidth = 1.dp.toPx()
            )

            val pts = recent.mapIndexed { idx, e ->
                val ratio = ((e.pricePerLiter - minVal) / span).toFloat().coerceIn(0.05f, 0.95f)
                Offset(idx * stepX, chartH - ratio * chartH)
            }
            for (i in 0 until pts.lastIndex) {
                drawLine(
                    color = c.secondary,
                    start = pts[i],
                    end = pts[i + 1],
                    strokeWidth = 2.5.dp.toPx()
                )
            }
            pts.forEachIndexed { idx, pt ->
                drawCircle(
                    color = if (idx == pts.lastIndex) c.primary else c.secondary,
                    radius = if (idx == pts.lastIndex) 5.dp.toPx() else 3.5.dp.toPx(),
                    center = pt
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            recent.forEach { e ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$currencySymbol${"%.1f".format(e.pricePerLiter)}",
                        color = c.textSecondary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = Formatters.dateShort(e.timestampMs).substringBefore(" "),
                        color = c.textMuted,
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}
