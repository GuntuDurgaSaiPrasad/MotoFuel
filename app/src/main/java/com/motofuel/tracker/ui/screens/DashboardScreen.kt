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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalContext
import com.motofuel.tracker.data.ShareCardExporter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motofuel.tracker.model.AlertStatus
import com.motofuel.tracker.model.BikeSettings
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.FuelEntry
import com.motofuel.tracker.model.FuelStats
import com.motofuel.tracker.model.Vehicle
import com.motofuel.tracker.ui.components.MileageTrendChart
import com.motofuel.tracker.ui.components.MonthlySpendChart
import com.motofuel.tracker.ui.components.MotoMechGFooter
import com.motofuel.tracker.ui.components.PriceTrendChart
import com.motofuel.tracker.ui.theme.MotoFuelColors

@Composable
fun DashboardScreen(
    settings: BikeSettings,
    stats: FuelStats,
    entries: List<FuelEntry>,
    vehicles: List<Vehicle> = emptyList(),
    activeVehicleId: Long = 1L,
    onSelectVehicle: (Long) -> Unit = {},
    onQuickFill: () -> Unit,
    onEditEntry: (FuelEntry) -> Unit,
    onUpdateOdometer: (Double) -> Unit,
    onLoadSample: () -> Unit,
    smartSuggestion: com.motofuel.tracker.data.SmartSuggestion? = null,
    onBrowseShop: () -> Unit = {},
    onOpenLogs: (Int) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onDismissSuggestion: () -> Unit = {},
    registrationNumber: String = "",
    defaultFuelType: com.motofuel.tracker.model.FuelType = com.motofuel.tracker.model.FuelType.PETROL,
    maintenanceCount: Int = 0,
    gigModeEnabled: Boolean = false,
    earnings: List<com.motofuel.tracker.model.EarningsEntry> = emptyList(),
    maintReservePerKm: Double = 0.40,
    onLogEarnings: () -> Unit = {},
    onOpenEarnings: () -> Unit = {}
) {
    val c = MotoFuelColors.current
    var showOdoDialog by remember { mutableStateOf(false) }

    if (showOdoDialog) {
        UpdateOdometerDialog(
            currentOdometerKm = stats.currentOdometerKm,
            onSave = {
                onUpdateOdometer(it)
                showOdoDialog = false
            },
            onDismiss = { showOdoDialog = false }
        )
    }

    val segByEntryId = remember(stats.segments) {
        stats.segments.associateBy { it.entry.id }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Compact Home top bar with Settings button on the top-left
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.card)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(12.dp))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = c.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "MotoFuel",
                    color = c.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f)
                )
                if (vehicles.size >= 2) {
                    val activeV = vehicles.firstOrNull { it.id == activeVehicleId }
                    if (activeV != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.primarySoft)
                                .border(1.dp, c.primary.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                                .clickable {
                                    val idx = vehicles.indexOfFirst { it.id == activeVehicleId }
                                    val next = vehicles[(idx + 1) % vehicles.size]
                                    onSelectVehicle(next.id)
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "${activeV.name} ⇄",
                                color = c.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Multi-vehicle switcher strip
        if (vehicles.size >= 2) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    vehicles.forEach { v ->
                        val selected = v.id == activeVehicleId
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) c.primary else c.card)
                                .border(1.dp, if (selected) c.primary else c.cardBorder, RoundedCornerShape(999.dp))
                                .clickable { onSelectVehicle(v.id) }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "${v.type.label} • ${v.name}",
                                color = if (selected) c.onPrimary else c.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        item {
            HeroMileageCard(
                settings = settings,
                stats = stats,
                registrationNumber = registrationNumber,
                defaultFuelType = defaultFuelType,
                onQuickFill = onQuickFill
            )
        }

        if (entries.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.card)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Get started in seconds",
                        color = c.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Log two full-tank fill-ups to calculate exact tank-to-tank mileage, estimated range, and cost per km — or preview right away with sample data.",
                        color = c.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onQuickFill,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.primary,
                                contentColor = c.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Log Fill-Up", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onLoadSample,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Try Sample", color = c.secondary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item {
            RangeAndServiceCard(
                settings = settings,
                stats = stats,
                defaultFuelType = defaultFuelType,
                onUpdateOdoClick = { showOdoDialog = true }
            )
        }

        if (gigModeEnabled) {
            item {
                GigProfitSummaryCard(
                    earnings = earnings,
                    stats = stats,
                    maintReservePerKm = maintReservePerKm,
                    currencySymbol = settings.currencySymbol,
                    onLogDay = onLogEarnings,
                    onOpenEarnings = onOpenEarnings
                )
            }
        }

        if (smartSuggestion != null) {
            item {
                SmartSuggestionBanner(
                    suggestion = smartSuggestion,
                    onBrowseShop = onBrowseShop,
                    onDismiss = onDismissSuggestion
                )
            }
        }

        item {
            MonthlyStatsCard(
                settings = settings,
                stats = stats,
                defaultFuelType = defaultFuelType
            )
        }

        // Combined tabbed Analytics card (reduces vertical scrolling on Home!)
        val hasMileageChart = stats.segments.size >= 2
        val hasSpendChart = stats.monthlySummaries.isNotEmpty() && entries.isNotEmpty()
        val hasPriceChart = entries.count { it.pricePerLiter > 0.0 } >= 2
        if (hasMileageChart || hasSpendChart || hasPriceChart) {
            item {
                var chartTab by remember(hasMileageChart, hasSpendChart, hasPriceChart) {
                    mutableIntStateOf(
                        when {
                            hasMileageChart -> 0
                            hasSpendChart -> 1
                            else -> 2
                        }
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.card)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Analytics", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.cardElevated)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            listOfNotNull(
                                if (hasMileageChart) 0 to "Mileage" else null,
                                if (hasSpendChart) 1 to "Spend" else null,
                                if (hasPriceChart) 2 to "Price" else null
                            ).forEach { (idx, label) ->
                                val active = chartTab == idx
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (active) c.primary else c.cardElevated)
                                        .clickable { chartTab = idx }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (active) c.onPrimary else c.textSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    when (chartTab) {
                        0 -> {
                            Text(
                                text = "Avg ${stats.overallAvgMileageKmPerL?.let { "${Formatters.mileage(it)} ${defaultFuelType.efficiencyUnit}" } ?: "— ${defaultFuelType.efficiencyUnit}"}",
                                color = c.textSecondary,
                                fontSize = 11.sp
                            )
                            MileageTrendChart(segments = stats.segments, overallAvg = stats.overallAvgMileageKmPerL)
                        }
                        1 -> {
                            Text(
                                text = "Lifetime ${Formatters.money(stats.lifetimeFuelSpend, settings.currencySymbol)}",
                                color = c.textSecondary,
                                fontSize = 11.sp
                            )
                            MonthlySpendChart(summaries = stats.monthlySummaries, currencySymbol = settings.currencySymbol)
                        }
                        2 -> {
                            Text(
                                text = stats.avgPricePerLiter?.let { "Avg ${Formatters.money(it, settings.currencySymbol)}/${defaultFuelType.quantityUnit}" } ?: "",
                                color = c.textSecondary,
                                fontSize = 11.sp
                            )
                            PriceTrendChart(entries = entries, currencySymbol = settings.currencySymbol)
                        }
                    }
                }
            }
        }

        // Fuel Type Comparison (when 2+ types logged)
        if (stats.fuelTypeAverages.size >= 2) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.card)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Mileage by Fuel Type", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        stats.fuelTypeAverages.forEach { (ft, avg) ->
                            StatTile(
                                label = ft.label.uppercase(),
                                value = "${Formatters.mileage(avg)} ${ft.efficiencyUnit}",
                                valueColor = c.secondary
                            )
                        }
                    }
                }
            }
        }

        // Efficiency Insights Card (Best / Worst tank, avg km/day, lifetime)
        if (stats.segments.isNotEmpty()) {
            item {
                InsightsCard(settings = settings, stats = stats, defaultFuelType = defaultFuelType)
            }
        }

        // Quick shortcuts to Fill-Up History & Service Logs (comfortable, informative cards on Home)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.card)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(18.dp))
                        .clickable { onOpenLogs(0) }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.primarySoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (defaultFuelType.isElectric) Icons.Rounded.Bolt else Icons.Rounded.LocalGasStation,
                                contentDescription = null,
                                tint = c.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.cardElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = c.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (defaultFuelType.isElectric) "Charge History" else "Fill-Up History",
                            color = c.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (entries.isEmpty()) {
                                "No logs yet"
                            } else {
                                "${entries.size} ${if (entries.size == 1) "entry" else "entries"} • ${Formatters.moneyCompact(stats.lifetimeFuelSpend, settings.currencySymbol)}"
                            },
                            color = c.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.card)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(18.dp))
                        .clickable { onOpenLogs(1) }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    when {
                                        stats.overdueMaintenanceCount > 0 -> c.alertSoft
                                        stats.dueMaintenanceCount > 0 -> c.primarySoft
                                        else -> c.secondarySoft
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Build,
                                contentDescription = null,
                                tint = when {
                                    stats.overdueMaintenanceCount > 0 -> c.alert
                                    stats.dueMaintenanceCount > 0 -> c.primary
                                    else -> c.secondary
                                },
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.cardElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = c.secondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Service Logs",
                            color = c.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        val svcSub = when {
                            stats.overdueMaintenanceCount > 0 -> "${stats.overdueMaintenanceCount} overdue • $maintenanceCount logged"
                            stats.dueMaintenanceCount > 0 -> "${stats.dueMaintenanceCount} due soon • $maintenanceCount logged"
                            maintenanceCount == 0 -> "No records yet"
                            else -> "$maintenanceCount ${if (maintenanceCount == 1) "record" else "records"} • ${Formatters.moneyCompact(stats.lifetimeMaintenanceSpend, settings.currencySymbol)}"
                        }
                        Text(
                            text = svcSub,
                            color = when {
                                stats.overdueMaintenanceCount > 0 -> c.alert
                                stats.dueMaintenanceCount > 0 -> c.primary
                                else -> c.textSecondary
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        if (entries.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 2.dp, end = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (defaultFuelType.isElectric) "Recent Charges" else "Recent Fill-Ups",
                        color = c.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "View All →",
                        color = c.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onOpenLogs(0) }
                    )
                }
            }
            items(entries.take(5), key = { it.id }) { entry ->
                val seg = segByEntryId[entry.id]
                CompactFillRow(
                    entry = entry,
                    mileage = seg?.mileageKmPerL,
                    distanceKm = seg?.distanceKm,
                    currency = settings.currencySymbol,
                    onClick = { onEditEntry(entry) }
                )
            }
        }

        item {
            MotoMechGFooter()
        }
    }
}

@Composable
private fun HeroMileageCard(
    settings: BikeSettings,
    stats: FuelStats,
    registrationNumber: String = "",
    defaultFuelType: com.motofuel.tracker.model.FuelType = com.motofuel.tracker.model.FuelType.PETROL,
    onQuickFill: () -> Unit
) {
    val c = MotoFuelColors.current
    val context = LocalContext.current
    val (pillText, pillBg, pillColor) = when (stats.status) {
        AlertStatus.LOW_FUEL -> Triple(if (defaultFuelType.isElectric) "LOW CHARGE" else "LOW FUEL", c.alertSoft, c.alert)
        AlertStatus.SERVICE_OVERDUE -> Triple("SERVICE DUE", c.alertSoft, c.alert)
        AlertStatus.SERVICE_DUE -> Triple("SERVICE SOON", c.primarySoft, c.primary)
        AlertStatus.NO_DATA -> Triple("READY", c.cardElevated, c.textSecondary)
        AlertStatus.GOOD -> Triple("GOOD", c.goodSoft, c.good)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(colors = listOf(c.heroStart, c.heroEnd)))
            .border(1.dp, c.cardBorder, RoundedCornerShape(24.dp))
            .padding(20.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalGasStation,
                    contentDescription = null,
                    tint = c.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = settings.bikeName,
                    color = c.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.secondarySoft)
                        .border(1.dp, c.secondary.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                        .clickable {
                            if (stats.lastTankMileageKmPerL != null || stats.overallAvgMileageKmPerL != null) {
                                ShareCardExporter.shareMileageCard(
                                    context = context,
                                    vehicleName = settings.bikeName,
                                    stats = stats,
                                    theme = settings.theme,
                                    currencySymbol = settings.currencySymbol,
                                    registrationNumber = registrationNumber,
                                    fuelType = defaultFuelType
                                )
                            } else {
                                android.widget.Toast.makeText(
                                    context,
                                    "Log 2 fill-ups first to generate your mileage card!",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share mileage card",
                        tint = c.secondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Share",
                        color = c.secondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(pillBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = pillText,
                        color = pillColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = when {
                            defaultFuelType.isElectric && stats.lastTankIsEstimated -> "LAST EFFICIENCY (EST.)"
                            defaultFuelType.isElectric -> "LAST-CHARGE EFFICIENCY"
                            stats.lastTankIsEstimated -> "LAST MILEAGE (EST.)"
                            else -> "LAST-TANK MILEAGE"
                        },
                        color = c.textMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = Formatters.mileage(stats.lastTankMileageKmPerL),
                            color = c.textPrimary,
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 44.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = defaultFuelType.efficiencyUnit,
                            color = c.textSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    val delta = stats.mileageDeltaVsAvg
                    if (delta != null) {
                        Text(
                            text = "${Formatters.signedDelta(delta)} ${defaultFuelType.efficiencyUnit} vs overall avg",
                            color = if (delta >= 0.0) c.good else c.alert,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "OVERALL AVG",
                        color = c.textMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${Formatters.mileage(stats.overallAvgMileageKmPerL)} ${defaultFuelType.efficiencyUnit}",
                        color = c.secondary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onQuickFill,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.primary,
                            contentColor = c.onPrimary
                        ),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(defaultFuelType.actionLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeAndServiceCard(
    settings: BikeSettings,
    stats: FuelStats,
    defaultFuelType: com.motofuel.tracker.model.FuelType = com.motofuel.tracker.model.FuelType.PETROL,
    onUpdateOdoClick: () -> Unit
) {
    val c = MotoFuelColors.current
    val barColor = when {
        stats.isLowFuel || (stats.estimatedRangeKm != null && stats.rangeFraction <= 0.2f) -> c.alert
        stats.rangeFraction <= 0.4f -> c.primary
        else -> c.good
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.card)
            .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Speed,
                contentDescription = null,
                tint = c.secondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Range & Reminders",
                color = c.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.cardElevated)
                    .clickable(onClick = onUpdateOdoClick)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = c.primary,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (stats.currentOdometerKm > 0) Formatters.km(stats.currentOdometerKm) else "Set Odo",
                    color = c.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (stats.estimatedRangeKm != null) {
                        val daysPart = stats.estimatedDaysLeft?.let { " (~${it}d)" } ?: ""
                        "Est. range ~${Formatters.km(stats.estimatedRangeKm)}$daysPart"
                    } else {
                        "Est. range: —"
                    },
                    color = if (stats.isLowFuel) c.alert else c.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (stats.estimatedFuelRemainingL != null) {
                        "${Formatters.quantity(stats.estimatedFuelRemainingL, defaultFuelType.quantityUnit)} / ${Formatters.quantity(settings.tankCapacityL, defaultFuelType.quantityUnit)}"
                    } else {
                        "${if (defaultFuelType.isElectric) "Battery" else "Tank"} ${Formatters.quantity(settings.tankCapacityL, defaultFuelType.quantityUnit)}"
                    },
                    color = c.textSecondary,
                    fontSize = 12.sp
                )
            }
            LinearProgressIndicator(
                progress = { stats.rangeFraction },
                color = barColor,
                trackColor = c.cardElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
            if (stats.isLowFuel) {
                Text(
                    text = "Below reserve threshold (${Formatters.km(settings.lowFuelWarningKm)}) — plan your next ${if (defaultFuelType.isElectric) "charge" else "fill-up"}.",
                    color = c.alert,
                    fontSize = 11.sp
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    when {
                        stats.isServiceOverdue -> c.alertSoft
                        stats.isServiceDueSoon -> c.primarySoft
                        else -> c.cardElevated
                    }
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Build,
                contentDescription = null,
                tint = when {
                    stats.isServiceOverdue -> c.alert
                    stats.isServiceDueSoon -> c.primary
                    else -> c.textSecondary
                },
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = when {
                    stats.isServiceOverdue && stats.kmToService <= 0.0 -> "Service overdue by ${Formatters.km(-stats.kmToService)}"
                    stats.isServiceOverdue && stats.daysToService != null && stats.daysToService < 0L -> "Service overdue by ${-stats.daysToService} day(s)"
                    stats.isServiceDueSoon && stats.daysToService != null && stats.daysToService in 0L..14L && stats.kmToService > 250.0 -> "Service due soon — ${stats.daysToService} day(s) left"
                    stats.isServiceDueSoon -> "Service due soon — ${Formatters.km(stats.kmToService)} left"
                    stats.daysToService != null -> "Next service in ${Formatters.km(stats.kmToService)} or ${stats.daysToService}d"
                    else -> "Next service in ${Formatters.km(stats.kmToService)} (at ${Formatters.km(stats.nextServiceOdometerKm)})"
                },
                color = when {
                    stats.isServiceOverdue -> c.alert
                    stats.isServiceDueSoon -> c.primary
                    else -> c.textPrimary
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun MonthlyStatsCard(
    settings: BikeSettings,
    stats: FuelStats,
    defaultFuelType: com.motofuel.tracker.model.FuelType = com.motofuel.tracker.model.FuelType.PETROL
) {
    val c = MotoFuelColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.card)
            .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "This Month & Cost",
            color = c.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatTile(
                label = "MONTHLY SPEND",
                value = Formatters.money(stats.monthlySpend, settings.currencySymbol),
                valueColor = c.primary,
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = "COST / KM",
                value = Formatters.costPerKm(stats.costPerKm, settings.currencySymbol),
                valueColor = c.secondary,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatTile(
                label = if (defaultFuelType.isElectric) "ENERGY THIS MONTH" else "FUEL THIS MONTH",
                value = Formatters.quantity(stats.monthlyLiters, defaultFuelType.quantityUnit),
                valueColor = c.textPrimary,
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = "DISTANCE",
                value = Formatters.km(stats.monthlyDistanceKm),
                valueColor = c.textPrimary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun InsightsCard(
    settings: BikeSettings,
    stats: FuelStats,
    defaultFuelType: com.motofuel.tracker.model.FuelType = com.motofuel.tracker.model.FuelType.PETROL
) {
    val c = MotoFuelColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.card)
            .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Efficiency Insights",
            color = c.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatTile(
                label = if (defaultFuelType.isElectric) "BEST CHARGE" else "BEST TANK",
                value = stats.bestTankMileageKmPerL?.let { "${Formatters.mileage(it)} ${defaultFuelType.efficiencyUnit}" } ?: "— ${defaultFuelType.efficiencyUnit}",
                valueColor = c.good,
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = if (defaultFuelType.isElectric) "WORST CHARGE" else "WORST TANK",
                value = stats.worstTankMileageKmPerL?.let { "${Formatters.mileage(it)} ${defaultFuelType.efficiencyUnit}" } ?: "— ${defaultFuelType.efficiencyUnit}",
                valueColor = c.alert,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatTile(
                label = "AVG RIDE / DAY",
                value = stats.avgKmPerDay?.let { "${Formatters.mileage(it)} km" } ?: "—",
                valueColor = c.secondary,
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = "TRACKED KM",
                value = Formatters.km(stats.lifetimeDistanceKm),
                valueColor = c.textPrimary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val c = MotoFuelColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.cardElevated)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = c.textMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CompactFillRow(
    entry: FuelEntry,
    mileage: Double?,
    distanceKm: Double?,
    currency: String,
    onClick: () -> Unit
) {
    val c = MotoFuelColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.card)
            .border(1.dp, c.cardBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = Formatters.dateShort(entry.timestampMs),
                    color = c.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = Formatters.km(entry.odometerKm),
                    color = c.textSecondary,
                    fontSize = 12.sp
                )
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
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = buildString {
                    append(Formatters.quantity(entry.liters, entry.fuelType.quantityUnit))
                    append(" • ")
                    append(Formatters.money(entry.totalCost, currency))
                    if (distanceKm != null && distanceKm > 0) {
                        append(" • +${Formatters.km(distanceKm)}")
                    }
                },
                color = c.textSecondary,
                fontSize = 12.sp
            )
        }
        Text(
            text = if (mileage != null) "${Formatters.mileage(mileage)} ${entry.fuelType.efficiencyUnit}" else "Baseline",
            color = if (mileage != null) c.good else c.textMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun UpdateOdometerDialog(
    currentOdometerKm: Double,
    onSave: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MotoFuelColors.current
    var text by remember { mutableStateOf(Formatters.cleanNumberInput(currentOdometerKm)) }
    val parsed = text.replace(",", ".").toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        title = {
            Text("Update Odometer", color = c.textPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Enter your current odometer to update estimated range & service countdown on the widget.",
                    color = c.textSecondary,
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Current Odometer (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.primary,
                        unfocusedBorderColor = c.cardBorder,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary,
                        focusedLabelColor = c.primary,
                        unfocusedLabelColor = c.textSecondary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsed != null && parsed >= 0.0) onSave(parsed) },
                enabled = parsed != null && parsed >= 0.0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = c.primary,
                    contentColor = c.onPrimary
                )
            ) {
                Text("Update", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.textSecondary)
            }
        }
    )
}
