package com.motofuel.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motofuel.tracker.model.BikeSettings
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.FuelEntry
import com.motofuel.tracker.model.FuelStats
import com.motofuel.tracker.ui.theme.MotoFuelColors

@Composable
fun HistoryScreen(
    settings: BikeSettings,
    stats: FuelStats,
    entries: List<FuelEntry>,
    onEditEntry: (FuelEntry) -> Unit,
    onDeleteEntry: (FuelEntry) -> Unit,
    onExportCsv: () -> Unit
) {
    val c = MotoFuelColors.current
    var fuelFilter by remember { mutableStateOf<com.motofuel.tracker.model.FuelType?>(null) }
    var pendingDelete by remember { mutableStateOf<FuelEntry?>(null) }

    if (pendingDelete != null) {
        val target = pendingDelete!!
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = c.card,
            title = { Text("Delete entry?", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove ${Formatters.dateFull(target.timestampMs)} (${Formatters.quantity(target.liters, target.fuelType.quantityUnit)} • ${Formatters.money(target.totalCost, settings.currencySymbol)})?",
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { onDeleteEntry(target); pendingDelete = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = c.alert)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = c.textSecondary)
                }
            }
        )
    }

    val availableFuels = remember(entries) { entries.map { it.fuelType }.distinct() }
    val filteredEntries = remember(entries, fuelFilter) {
        if (fuelFilter == null) entries else entries.filter { it.fuelType == fuelFilter }
    }

    val segById = remember(stats.segments) { stats.segments.associateBy { it.entry.id } }
    val grouped = remember(filteredEntries) {
        filteredEntries.sortedByDescending { it.odometerKm }.groupBy { it.yearMonth }
            .entries.sortedByDescending { it.key }
    }
    val summaryByMonth = remember(stats.monthlySummaries) {
        stats.monthlySummaries.associateBy { it.yearMonth }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Fill-Up History",
                        color = c.textPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${settings.bikeName} • ${entries.size} total entries",
                        color = c.textSecondary,
                        fontSize = 12.sp
                    )
                }
                if (entries.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onExportCsv,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = null,
                            tint = c.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CSV", color = c.secondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        if (availableFuels.size >= 2) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val allSel = fuelFilter == null
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (allSel) c.primary else c.cardElevated)
                            .border(1.dp, if (allSel) c.primary else c.cardBorder, RoundedCornerShape(999.dp))
                            .clickable { fuelFilter = null }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("All", color = if (allSel) c.onPrimary else c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    availableFuels.forEach { ft ->
                        val sel = fuelFilter == ft
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (sel) c.primary else c.cardElevated)
                                .border(1.dp, if (sel) c.primary else c.cardBorder, RoundedCornerShape(999.dp))
                                .clickable { fuelFilter = ft }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(ft.label, color = if (sel) c.onPrimary else c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (entries.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No fill-ups logged yet", color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Tap the + button to log your first tank.", color = c.textSecondary, fontSize = 13.sp)
                }
            }
        }

        grouped.forEach { (ym, monthEntries) ->
            val summary = summaryByMonth[ym]
            item(key = "hdr_$ym") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.cardElevated)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Formatters.monthName(ym),
                        color = c.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (summary != null) {
                        Text(
                            text = buildString {
                                append(Formatters.money(summary.totalSpend, settings.currencySymbol))
                                append(" • ")
                                val qtyUnit = summary.unit
                                val effUnit = when (qtyUnit) {
                                    "kWh" -> "km/kWh"
                                    "kg" -> "km/kg"
                                    else -> "km/L"
                                }
                                append(Formatters.quantity(summary.totalLiters, qtyUnit))
                                summary.avgMileageKmPerL?.let {
                                    append(" • ${Formatters.mileage(it)} $effUnit")
                                }
                            },
                            color = c.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            items(monthEntries, key = { it.id }) { entry ->
                val seg = segById[entry.id]
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.card)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(16.dp))
                        .clickable { onEditEntry(entry) }
                        .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = Formatters.dateFull(entry.timestampMs),
                                    color = c.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = Formatters.km(entry.odometerKm),
                                    color = c.secondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (entry.fuelType != com.motofuel.tracker.model.FuelType.PETROL) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = entry.fuelType.label.uppercase(),
                                        color = c.secondary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (!entry.isFullTank) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "PARTIAL",
                                        color = c.primary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${Formatters.quantity(entry.liters, entry.fuelType.quantityUnit)}  •  ${Formatters.money(entry.totalCost, settings.currencySymbol)}  (${Formatters.money(entry.pricePerLiter, settings.currencySymbol)}/${entry.fuelType.quantityUnit})",
                                color = c.textSecondary,
                                fontSize = 12.sp
                            )
                            if (seg != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${Formatters.mileage(seg.mileageKmPerL)} ${seg.fuelType.efficiencyUnit}  •  +${Formatters.km(seg.distanceKm)}  •  ${Formatters.costPerKm(seg.costPerKm, settings.currencySymbol)}${if (!seg.isExactFullToFull) " (est.)" else ""}",
                                    color = c.good,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Baseline / pending next full fill",
                                    color = c.textMuted,
                                    fontSize = 11.sp
                                )
                            }
                            if (entry.note.isNotBlank()) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = entry.note,
                                    color = c.textMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        IconButton(onClick = { pendingDelete = entry }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete",
                                tint = c.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            com.motofuel.tracker.ui.components.MotoMechGFooter()
        }
    }
}
