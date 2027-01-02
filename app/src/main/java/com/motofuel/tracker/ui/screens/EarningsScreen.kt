package com.motofuel.tracker.ui.screens

import android.app.DatePickerDialog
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.motofuel.tracker.model.BikeSettings
import com.motofuel.tracker.model.EarningsEntry
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.FuelStats
import com.motofuel.tracker.ui.components.MotoMechGFooter
import com.motofuel.tracker.ui.theme.MotoFuelColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

private val GIG_PLATFORMS = listOf("Swiggy", "Zomato", "Rapido", "Uber", "Ola", "Porter", "Other")

/**
 * Reusable live Net Profit card shown on Home (when Commercial / Gig Mode is enabled for the active vehicle).
 */
@Composable
fun GigProfitSummaryCard(
    earnings: List<EarningsEntry>,
    stats: FuelStats,
    maintReservePerKm: Double,
    currencySymbol: String,
    onLogDay: () -> Unit,
    onOpenEarnings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MotoFuelColors.current
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val thisMonth = YearMonth.from(today)

    val costPerKm = stats.costPerKm ?: 0.0
    val todayRows = earnings.filter { Instant.ofEpochMilli(it.timestampMs).atZone(zone).toLocalDate() == today }
    val monthRows = earnings.filter { YearMonth.from(Instant.ofEpochMilli(it.timestampMs).atZone(zone).toLocalDate()) == thisMonth }
    val useToday = todayRows.isNotEmpty()
    val scopeRows = if (useToday) todayRows else monthRows

    val gross = scopeRows.sumOf { it.amountInr }
    val totalKm = scopeRows.sumOf { it.distanceKm }
    val fuelCost = totalKm * costPerKm
    val reserve = totalKm * maintReservePerKm
    val net = gross - fuelCost - reserve
    val netPerKm = if (totalKm > 0.0) net / totalKm else null
    val netColor = if (net >= 0.0) c.good else c.alert

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.card)
            .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenEarnings)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (useToday) "TODAY'S NET PROFIT" else "THIS MONTH'S NET PROFIT",
                    color = c.textMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = if (scopeRows.isEmpty()) "₹0" else Formatters.moneyCompact(net, currencySymbol),
                    color = if (scopeRows.isEmpty()) c.textPrimary else netColor,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black
                )
            }
            if (netPerKm != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (net >= 0.0) c.goodSoft else c.alertSoft)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "${Formatters.costPerKm(netPerKm, currencySymbol)}",
                        color = netColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.primary)
                        .clickable(onClick = onLogDay)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("+ Log Day", color = c.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiniProfitTile("Earned", Formatters.moneyCompact(gross, currencySymbol), c.textPrimary, Modifier.weight(1f))
            MiniProfitTile("Fuel/Chg", "−${Formatters.moneyCompact(fuelCost, currencySymbol)}", c.alert, Modifier.weight(1f))
            MiniProfitTile("Reserve", "−${Formatters.moneyCompact(reserve, currencySymbol)}", c.primary, Modifier.weight(1f))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when {
                    stats.costPerKm == null && scopeRows.isNotEmpty() -> "Log 2 fill-ups for fuel cost"
                    totalKm > 0.0 -> "${totalKm.roundToInt()} km tracked • Reserve ₹${"%.2f".format(maintReservePerKm)}/km"
                    else -> "Log daily earnings & km for true take-home pay"
                },
                color = if (stats.costPerKm == null && scopeRows.isNotEmpty()) c.primary else c.textMuted,
                fontSize = 11.sp,
                fontWeight = if (stats.costPerKm == null && scopeRows.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.weight(1f)
            )
            if (netPerKm != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.primary)
                        .clickable(onClick = onLogDay)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text("+ Log Day", color = c.onPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MiniProfitTile(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val c = MotoFuelColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.cardElevated)
            .padding(vertical = 8.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = c.textMuted, fontSize = 10.sp)
        Text(value, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * Full Earnings & Net Profit sub-tab inside Logs (visible when Commercial / Gig Mode is enabled).
 */
@Composable
fun EarningsScreen(
    settings: BikeSettings,
    stats: FuelStats,
    items: List<EarningsEntry>,
    maintReservePerKm: Double,
    vehicleId: Long,
    openAddImmediately: Boolean = false,
    onConsumeOpenAdd: () -> Unit = {},
    onSave: (EarningsEntry) -> Unit,
    onDelete: (EarningsEntry) -> Unit,
    onExportCsv: () -> Unit = {}
) {
    val c = MotoFuelColors.current
    var showForm by remember { mutableStateOf(openAddImmediately) }
    var editing by remember { mutableStateOf<EarningsEntry?>(null) }
    var pendingDelete by remember { mutableStateOf<EarningsEntry?>(null) }

    if (openAddImmediately && !showForm) {
        showForm = true
        editing = null
        onConsumeOpenAdd()
    } else if (openAddImmediately) {
        onConsumeOpenAdd()
    }

    if (pendingDelete != null) {
        val target = pendingDelete!!
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = c.card,
            title = { Text("Delete earnings log?", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove ${Formatters.dateFull(target.timestampMs)} (${Formatters.money(target.amountInr, settings.currencySymbol)})?",
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { onDelete(target); pendingDelete = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = c.alert)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel", color = c.textSecondary) }
            }
        )
    }

    if (showForm) {
        EarningsFormDialog(
            vehicleId = vehicleId,
            currencySymbol = settings.currencySymbol,
            fuelCostPerKm = stats.costPerKm ?: 0.0,
            maintReservePerKm = maintReservePerKm,
            initial = editing,
            onSave = {
                onSave(it)
                showForm = false
                editing = null
            },
            onDismiss = {
                showForm = false
                editing = null
            }
        )
    }

    val costPerKm = stats.costPerKm ?: 0.0
    val lifetimeGross = items.sumOf { it.amountInr }
    val lifetimeKm = items.sumOf { it.distanceKm }
    val lifetimeNet = lifetimeGross - lifetimeKm * (costPerKm + maintReservePerKm)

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
                Column(modifier = Modifier.weight(1f)) {
                    Text("Earnings & Profit", color = c.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${items.size} logged days • Net ${Formatters.moneyCompact(lifetimeNet, settings.currencySymbol)}",
                        color = if (lifetimeNet >= 0.0) c.good else c.alert,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (stats.costPerKm == null && items.isNotEmpty()) {
                        Text(
                            "Log 2 fill-ups so fuel cost is subtracted accurately",
                            color = c.primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (items.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onExportCsv,
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = c.secondary, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("CSV", color = c.secondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                    Button(
                        onClick = { editing = null; showForm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Log Day", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        if (items.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.card)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(18.dp))
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("No earnings logged yet", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Tap + Log Day to record Swiggy, Zomato, Rapido, Uber or Ola earnings and track real profit after fuel & reserve.",
                        color = c.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        items(items, key = { it.id }) { e ->
            val fuel = e.distanceKm * costPerKm
            val res = e.distanceKm * maintReservePerKm
            val net = e.amountInr - fuel - res
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.card)
                    .border(1.dp, c.cardBorder, RoundedCornerShape(16.dp))
                    .clickable { editing = e; showForm = true }
                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(Formatters.dateFull(e.timestampMs), color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            if (e.platform.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(c.secondarySoft)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(e.platform, color = c.secondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            "Earned ${Formatters.moneyCompact(e.amountInr, settings.currencySymbol)} • ${e.distanceKm.roundToInt()} km • Cost −${Formatters.moneyCompact(fuel + res, settings.currencySymbol)}",
                            color = c.textSecondary,
                            fontSize = 11.sp
                        )
                        Text(
                            "Net Profit: ${Formatters.moneyCompact(net, settings.currencySymbol)}" +
                                (if (e.distanceKm > 0.0) " (${Formatters.costPerKm(net / e.distanceKm, settings.currencySymbol)})" else ""),
                            color = if (net >= 0.0) c.good else c.alert,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (e.note.isNotBlank()) {
                            Text(e.note, color = c.textMuted, fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = { pendingDelete = e }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = c.textMuted, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        item {
            MotoMechGFooter()
        }
    }
}

@Composable
fun EarningsFormDialog(
    vehicleId: Long,
    currencySymbol: String,
    fuelCostPerKm: Double,
    maintReservePerKm: Double,
    initial: EarningsEntry?,
    onSave: (EarningsEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MotoFuelColors.current
    val context = LocalContext.current

    var amountText by remember(initial) { mutableStateOf(initial?.let { Formatters.cleanNumberInput(it.amountInr) } ?: "") }
    var kmText by remember(initial) { mutableStateOf(initial?.let { Formatters.cleanNumberInput(it.distanceKm) } ?: "") }
    var platform by remember(initial) { mutableStateOf(initial?.platform?.ifBlank { "Swiggy" } ?: "Swiggy") }
    var noteText by remember(initial) { mutableStateOf(initial?.note ?: "") }
    var dateMs by remember(initial) { mutableLongStateOf(initial?.timestampMs ?: System.currentTimeMillis()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val amount = amountText.replace(",", ".").toDoubleOrNull()
    val km = kmText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val previewCost = km * (fuelCostPerKm + maintReservePerKm)
    val previewNet = amount?.let { it - previewCost }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.primary,
        unfocusedBorderColor = c.cardBorder,
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        focusedLabelColor = c.primary,
        unfocusedLabelColor = c.textSecondary,
        focusedContainerColor = c.cardElevated,
        unfocusedContainerColor = c.cardElevated
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(24.dp))
                    .background(c.card)
                    .border(1.dp, c.cardBorder, RoundedCornerShape(24.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (initial == null) "Log Daily Earnings" else "Edit Earnings", color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close", tint = c.textSecondary) }
                }

                // Platform chips
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GIG_PLATFORMS.forEach { p ->
                        val sel = platform == p
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (sel) c.secondarySoft else c.cardElevated)
                                .border(1.dp, if (sel) c.secondary else c.cardBorder, RoundedCornerShape(999.dp))
                                .clickable { platform = p }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(p, color = if (sel) c.secondary else c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; errorMsg = null },
                        label = { Text("Earned ($currencySymbol)") },
                        placeholder = { Text("1450", color = c.textMuted) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = kmText,
                        onValueChange = { kmText = it; errorMsg = null },
                        label = { Text("Distance (km)") },
                        placeholder = { Text("110", color = c.textMuted) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Date picker
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.cardElevated)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(12.dp))
                        .clickable {
                            val zone = ZoneId.systemDefault()
                            val d = Instant.ofEpochMilli(dateMs).atZone(zone).toLocalDate()
                            DatePickerDialog(context, { _, y, m, day ->
                                dateMs = LocalDate.of(y, m + 1, day).atTime(LocalTime.of(20, 0)).atZone(zone).toInstant().toEpochMilli()
                            }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = c.secondary, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Date", color = c.textSecondary, fontSize = 12.sp)
                    }
                    Text(Formatters.dateFull(dateMs), color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                if (previewNet != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (previewNet >= 0.0) c.goodSoft else c.alertSoft)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (fuelCostPerKm <= 0.0) "Reserve only (log 2 fill-ups for fuel): −${Formatters.moneyCompact(previewCost, currencySymbol)}"
                            else "Est. Fuel + Reserve: −${Formatters.moneyCompact(previewCost, currencySymbol)}",
                            color = c.textSecondary,
                            fontSize = 11.sp
                        )
                        Text("Net ${Formatters.moneyCompact(previewNet, currencySymbol)}", color = if (previewNet >= 0.0) c.good else c.alert, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Note / Shifts (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(errorMsg!!, color = c.alert, fontSize = 12.sp)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(0.4f)) {
                        Text("Cancel", color = c.textSecondary, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = {
                            when {
                                amount == null || amount < 0.0 -> errorMsg = "Enter a valid earnings amount."
                                km < 0.0 -> errorMsg = "Distance cannot be negative."
                                else -> onSave(
                                    EarningsEntry(
                                        id = initial?.id ?: 0L,
                                        vehicleId = initial?.vehicleId ?: vehicleId,
                                        amountInr = amount,
                                        distanceKm = km,
                                        platform = platform,
                                        timestampMs = dateMs,
                                        note = noteText.trim()
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.6f).height(46.dp)
                    ) {
                        Text(if (initial == null) "Save Earnings" else "Update", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
