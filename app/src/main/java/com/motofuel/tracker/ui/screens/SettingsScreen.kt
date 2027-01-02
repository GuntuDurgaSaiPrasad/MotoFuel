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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ElectricScooter
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motofuel.tracker.model.BikeSettings
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.FuelType
import com.motofuel.tracker.model.Vehicle
import com.motofuel.tracker.model.VehicleType
import com.motofuel.tracker.ui.theme.MotoFuelColors

/**
 * Vehicle tab — focused cleanly on My Garage (with expandable Vehicle Profile + Service Reminder
 * per vehicle) and vehicle data tools. Global app settings live in AppSettingsDialog (top-left on Home).
 */
@Composable
fun SettingsScreen(
    settings: BikeSettings,
    vehicles: List<Vehicle>,
    onSelectVehicle: (Long) -> Unit,
    onAddVehicle: (String, VehicleType, FuelType) -> Unit,
    onDeleteVehicle: (Long) -> Unit,
    onSaveSettings: (BikeSettings) -> Unit,
    onSaveVehicleDetails: (BikeSettings, String, Int, VehicleType, FuelType) -> Unit = { s, _, _, _, _ -> onSaveSettings(s) },
    onMarkServicedNow: () -> Unit,
    onToggleCommercial: (Boolean, Double) -> Unit = { _, _ -> },
    hasSampleData: Boolean = false,
    onLoadSample: () -> Unit,
    onClearSample: () -> Unit
) {
    val c = MotoFuelColors.current
    val activeVehicle = remember(vehicles, settings.activeVehicleId) {
        vehicles.firstOrNull { it.id == settings.activeVehicleId } ?: vehicles.firstOrNull()
    }
    var showAddVehicle by remember { mutableStateOf(false) }
    var expandedVehicleId by remember { mutableStateOf<Long?>(null) }
    var bikeName by remember(settings.activeVehicleId, settings.bikeName) { mutableStateOf(settings.bikeName) }
    var regNo by remember(settings.activeVehicleId, activeVehicle?.registrationNumber) {
        mutableStateOf(activeVehicle?.registrationNumber.orEmpty())
    }
    var editType by remember(settings.activeVehicleId, activeVehicle?.type) {
        mutableStateOf(activeVehicle?.type ?: VehicleType.BIKE)
    }
    var editFuel by remember(settings.activeVehicleId, activeVehicle?.defaultFuelType) {
        mutableStateOf(activeVehicle?.defaultFuelType ?: FuelType.PETROL)
    }
    var tankCap by remember(settings.activeVehicleId, settings.tankCapacityL) { mutableStateOf(Formatters.cleanNumberInput(settings.tankCapacityL)) }
    var lowFuel by remember(settings.activeVehicleId, settings.lowFuelWarningKm) { mutableStateOf(Formatters.cleanNumberInput(settings.lowFuelWarningKm)) }
    var currentOdo by remember(settings.activeVehicleId, settings.currentOdometerKm) { mutableStateOf(Formatters.cleanNumberInput(settings.currentOdometerKm)) }
    var serviceInterval by remember(settings.activeVehicleId, settings.serviceIntervalKm) { mutableStateOf(Formatters.cleanNumberInput(settings.serviceIntervalKm)) }
    var serviceDays by remember(settings.activeVehicleId, activeVehicle?.serviceIntervalDays) {
        mutableStateOf((activeVehicle?.serviceIntervalDays ?: 180).toString())
    }
    var lastServiceOdo by remember(settings.activeVehicleId, settings.lastServiceOdometerKm) { mutableStateOf(Formatters.cleanNumberInput(settings.lastServiceOdometerKm)) }
    var savedBanner by remember(settings.activeVehicleId) { mutableStateOf(false) }
    var saveError by remember(settings.activeVehicleId) { mutableStateOf<String?>(null) }
    var reserveText by remember(settings.activeVehicleId, activeVehicle?.maintReservePerKm) {
        mutableStateOf(Formatters.cleanNumberInput(activeVehicle?.maintReservePerKm ?: 0.4))
    }
    var confirmClear by remember { mutableStateOf(false) }
    var showCustomInterval by remember { mutableStateOf(false) }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = c.card,
            title = { Text("Clear sample data?", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("This removes only the sample entries loaded on ${settings.bikeName}. Your real logs, documents, and vehicle profile stay completely safe.", color = c.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = { onClearSample(); confirmClear = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = c.alert)
                ) {
                    Text("Clear Sample", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Cancel", color = c.textSecondary)
                }
            }
        )
    }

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

    if (showCustomInterval) {
        var customText by remember { mutableStateOf(serviceInterval) }
        val customVal = customText.replace(",", ".").toDoubleOrNull()
        AlertDialog(
            onDismissRequest = { showCustomInterval = false },
            containerColor = c.card,
            title = { Text("Custom Service Interval", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = customText,
                    onValueChange = { customText = it },
                    label = { Text("Interval (km)") },
                    placeholder = { Text("e.g. 4500", color = c.textMuted) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (customVal != null && customVal >= 100.0) {
                            serviceInterval = Formatters.cleanNumberInput(customVal)
                            savedBanner = false
                            showCustomInterval = false
                        }
                    },
                    enabled = customVal != null && customVal >= 100.0,
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                ) {
                    Text("Apply", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomInterval = false }) {
                    Text("Cancel", color = c.textSecondary)
                }
            }
        )
    }

    if (showAddVehicle) {
        var newName by remember { mutableStateOf("") }
        var newType by remember { mutableStateOf(VehicleType.BIKE) }
        var newFuel by remember { mutableStateOf(FuelType.PETROL) }
        AlertDialog(
            onDismissRequest = { showAddVehicle = false },
            containerColor = c.card,
            title = { Text("Add Vehicle", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Vehicle Type", color = c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VehicleType.entries.forEach { vt ->
                            val active = newType == vt
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) c.primarySoft else c.cardElevated)
                                    .border(1.dp, if (active) c.primary else c.cardBorder, RoundedCornerShape(12.dp))
                                    .clickable {
                                        newType = vt
                                        if (newFuel !in vt.allowedPowertrains) {
                                            newFuel = vt.allowedPowertrains.first()
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(vt.label, color = if (active) c.primary else c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text("Fuel / Powertrain", color = c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        newType.allowedPowertrains.forEach { ft ->
                            val active = newFuel == ft
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (active) c.secondarySoft else c.cardElevated)
                                    .border(1.dp, if (active) c.secondary else c.cardBorder, RoundedCornerShape(999.dp))
                                    .clickable { newFuel = ft }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(ft.label, color = if (active) c.secondary else c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Vehicle Name") },
                        placeholder = {
                            Text(
                                when {
                                    newType == VehicleType.CAR && newFuel == FuelType.EV -> "e.g. City EV Car"
                                    newType == VehicleType.CAR && newFuel == FuelType.HYBRID -> "e.g. Family Hybrid"
                                    newType == VehicleType.CAR -> "e.g. Family Car"
                                    newType == VehicleType.SCOOTER && newFuel == FuelType.EV -> "e.g. Electric Scooter"
                                    newType == VehicleType.SCOOTER -> "e.g. City Scooter"
                                    newFuel == FuelType.EV -> "e.g. Electric Bike"
                                    else -> "e.g. Commuter Bike"
                                }
                            )
                        },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val fallback = if (newFuel == FuelType.EV) "My EV ${newType.label}" else "My ${newType.label}"
                        onAddVehicle(newName.trim().ifBlank { fallback }, newType, newFuel)
                        showAddVehicle = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                ) {
                    Text("Add", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddVehicle = false }) {
                    Text("Cancel", color = c.textSecondary)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("My Garage", color = c.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Manage your bikes, cars & service schedules", color = c.textSecondary, fontSize = 12.sp)
            }
        }

        // Garage / Multi-Vehicle Switcher Card (tap a vehicle to expand Profile + Service Reminder)
        item {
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Vehicles (${vehicles.size})", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("Tap a vehicle to edit profile & service reminders", color = c.textMuted, fontSize = 11.sp)
                    }
                    TextButton(onClick = { showAddVehicle = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = c.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add", color = c.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                vehicles.forEach { v ->
                    val active = v.id == settings.activeVehicleId
                    val isExpanded = active && expandedVehicleId == v.id
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) c.primarySoft else c.cardElevated)
                            .border(1.dp, if (active) c.primary else c.cardBorder, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (!active) {
                                        onSelectVehicle(v.id)
                                        expandedVehicleId = v.id
                                    } else {
                                        expandedVehicleId = if (expandedVehicleId == v.id) null else v.id
                                    }
                                    savedBanner = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when (v.type) {
                                    VehicleType.CAR -> Icons.Rounded.DirectionsCar
                                    VehicleType.SCOOTER -> Icons.Rounded.ElectricScooter
                                    VehicleType.BIKE -> Icons.AutoMirrored.Rounded.DirectionsBike
                                },
                                contentDescription = null,
                                tint = if (active) c.primary else c.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(v.name, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    buildString {
                                        append("${v.type.label} • ${v.defaultFuelType.label}")
                                        if (v.registrationNumber.isNotBlank()) append(" • ${v.registrationNumber}")
                                        append(" • ${Formatters.cleanNumberInput(v.tankCapacityL)} ${v.defaultFuelType.quantityUnit}")
                                        append(" • ${Formatters.km(v.serviceIntervalKm)} / ${v.serviceIntervalDays}d")
                                    },
                                    color = c.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            if (vehicles.size > 1) {
                                IconButton(
                                    onClick = {
                                        if (expandedVehicleId == v.id) expandedVehicleId = null
                                        onDeleteVehicle(v.id)
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = c.textMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                            Icon(
                                imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (isExpanded) "Collapse" else "Edit details",
                                tint = if (active) c.primary else c.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (isExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(c.card)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HorizontalDivider(color = c.cardBorder)
                                Text("Vehicle Profile", color = c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VehicleType.entries.forEach { vt ->
                                        val sel = editType == vt
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (sel) c.primarySoft else c.cardElevated)
                                                .border(1.dp, if (sel) c.primary else c.cardBorder, RoundedCornerShape(10.dp))
                                                .clickable {
                                                    val oldUnit = editFuel.quantityUnit
                                                    editType = vt
                                                    if (editFuel !in vt.allowedPowertrains) {
                                                        editFuel = vt.allowedPowertrains.first()
                                                    }
                                                    if (editFuel.quantityUnit != oldUnit) {
                                                        tankCap = Formatters.cleanNumberInput(
                                                            when {
                                                                editFuel == FuelType.EV && editType == VehicleType.CAR -> 40.0
                                                                editFuel == FuelType.EV && editType == VehicleType.SCOOTER -> 3.5
                                                                editFuel == FuelType.EV -> 4.0
                                                                editFuel == FuelType.CNG -> 12.0
                                                                else -> editType.defaultTankL
                                                            }
                                                        )
                                                    }
                                                    savedBanner = false
                                                    saveError = null
                                                }
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(vt.label, color = if (sel) c.primary else c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    editType.allowedPowertrains.forEach { ft ->
                                        val sel = editFuel == ft
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (sel) c.secondarySoft else c.cardElevated)
                                                .border(1.dp, if (sel) c.secondary else c.cardBorder, RoundedCornerShape(999.dp))
                                                .clickable {
                                                    val oldUnit = editFuel.quantityUnit
                                                    editFuel = ft
                                                    if (ft.quantityUnit != oldUnit) {
                                                        tankCap = Formatters.cleanNumberInput(
                                                            when {
                                                                ft == FuelType.EV && editType == VehicleType.CAR -> 40.0
                                                                ft == FuelType.EV && editType == VehicleType.SCOOTER -> 3.5
                                                                ft == FuelType.EV -> 4.0
                                                                ft == FuelType.CNG -> 12.0
                                                                else -> editType.defaultTankL
                                                            }
                                                        )
                                                    }
                                                    savedBanner = false
                                                    saveError = null
                                                }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text(ft.label, color = if (sel) c.secondary else c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = bikeName,
                                    onValueChange = { bikeName = it; savedBanner = false },
                                    label = { Text("Vehicle Name") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = regNo,
                                    onValueChange = { regNo = it.uppercase(); savedBanner = false },
                                    label = { Text("Reg / Plate # (optional)") },
                                    placeholder = { Text("e.g. TS09 AB 1234", color = c.textMuted) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = tankCap,
                                        onValueChange = { tankCap = it; savedBanner = false },
                                        label = { Text(editFuel.capacityLabel) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = fieldColors,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = lowFuel,
                                        onValueChange = { lowFuel = it; savedBanner = false },
                                        label = { Text("Reserve (km)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = fieldColors,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = currentOdo,
                                    onValueChange = { currentOdo = it; savedBanner = false },
                                    label = { Text("Current Odometer (km)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                HorizontalDivider(color = c.cardBorder, modifier = Modifier.padding(top = 2.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Build, contentDescription = null, tint = c.secondary, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Service Reminder", color = c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(
                                        onClick = { onMarkServicedNow(); savedBanner = false },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) {
                                        Text("Mark Serviced Now", color = c.good, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = serviceInterval,
                                        onValueChange = { serviceInterval = it; savedBanner = false },
                                        label = { Text("Interval (km)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = fieldColors,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = serviceDays,
                                        onValueChange = { serviceDays = it; savedBanner = false; saveError = null },
                                        label = { Text("or Days") },
                                        placeholder = { Text("180", color = c.textMuted) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = fieldColors,
                                        modifier = Modifier.weight(0.9f)
                                    )
                                }
                                OutlinedTextField(
                                    value = lastServiceOdo,
                                    onValueChange = { lastServiceOdo = it; savedBanner = false },
                                    label = { Text("Last Service Odometer (km)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val presetList = listOf("3,000 km" to "3000", "6,000 km" to "6000", "10,000 km" to "10000")
                                    val normalizedInterval = serviceInterval.trim().replace(",", "").substringBefore(".")
                                    presetList.forEach { (label, km) ->
                                        val isPreset = normalizedInterval == km
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (isPreset) c.primarySoft else c.secondarySoft)
                                                .border(1.dp, if (isPreset) c.primary else c.cardBorder, RoundedCornerShape(999.dp))
                                                .clickable { serviceInterval = km; savedBanner = false }
                                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                        ) {
                                            Text(label, color = if (isPreset) c.primary else c.secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    val isCustom = normalizedInterval.isNotBlank() && presetList.none { it.second == normalizedInterval }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (isCustom) c.primarySoft else c.cardElevated)
                                            .border(1.dp, if (isCustom) c.primary else c.cardBorder, RoundedCornerShape(999.dp))
                                            .clickable { showCustomInterval = true }
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (isCustom) "Custom ($normalizedInterval km)" else "Custom",
                                            color = if (isCustom) c.primary else c.textPrimary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        val parsedCap = tankCap.replace(",", ".").toDoubleOrNull()
                                        val parsedLow = lowFuel.replace(",", ".").toDoubleOrNull()
                                        val parsedOdo = currentOdo.replace(",", ".").toDoubleOrNull()
                                        val parsedSvcKm = serviceInterval.replace(",", ".").toDoubleOrNull()
                                        val parsedLastSvc = lastServiceOdo.replace(",", ".").toDoubleOrNull()
                                        val parsedDays = serviceDays.trim().takeIf { it.isNotBlank() }?.toIntOrNull()
                                        when {
                                            parsedCap == null || parsedCap < 1.0 -> {
                                                saveError = "Enter a valid ${editFuel.capacityLabel.lowercase()} (≥ 1)."
                                                savedBanner = false
                                            }
                                            parsedLow == null || parsedLow < 10.0 -> {
                                                saveError = "Low warning distance must be ≥ 10 km."
                                                savedBanner = false
                                            }
                                            parsedOdo == null || parsedOdo < 0.0 -> {
                                                saveError = "Enter a valid odometer reading."
                                                savedBanner = false
                                            }
                                            parsedSvcKm == null || parsedSvcKm < 100.0 -> {
                                                saveError = "Service interval must be ≥ 100 km."
                                                savedBanner = false
                                            }
                                            parsedLastSvc == null || parsedLastSvc < 0.0 -> {
                                                saveError = "Enter a valid last service odometer."
                                                savedBanner = false
                                            }
                                            serviceDays.isNotBlank() && (parsedDays == null || parsedDays !in 0..3650) -> {
                                                saveError = "Service days must be 0–3650."
                                                savedBanner = false
                                            }
                                            else -> {
                                                val updatedSettings = settings.copy(
                                                    bikeName = bikeName.trim().ifBlank { "My Vehicle" },
                                                    currencySymbol = "₹",
                                                    tankCapacityL = parsedCap,
                                                    lowFuelWarningKm = parsedLow,
                                                    currentOdometerKm = parsedOdo,
                                                    serviceIntervalKm = parsedSvcKm,
                                                    lastServiceOdometerKm = parsedLastSvc
                                                )
                                                onSaveVehicleDetails(
                                                    updatedSettings,
                                                    regNo.trim(),
                                                    parsedDays ?: 0,
                                                    editType,
                                                    editFuel
                                                )
                                                saveError = null
                                                savedBanner = true
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(44.dp)
                                ) {
                                    Text("Save Vehicle & Service", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                if (saveError != null) {
                                    Text(
                                        text = saveError!!,
                                        color = c.alert,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (savedBanner) {
                                    Text(
                                        text = "Saved & widgets refreshed!",
                                        color = c.good,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                HorizontalDivider(color = c.cardBorder)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Commercial / Gig Mode", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Text("Unlocks daily earnings & net profit for Swiggy/Zomato/Rapido/Uber", color = c.textSecondary, fontSize = 10.sp)
                                    }
                                    Switch(
                                        checked = v.isCommercial,
                                        onCheckedChange = { enabled ->
                                            val res = reserveText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 20.0) ?: v.maintReservePerKm
                                            onToggleCommercial(enabled, res)
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = c.onPrimary,
                                            checkedTrackColor = c.primary,
                                            uncheckedThumbColor = c.textSecondary,
                                            uncheckedTrackColor = c.cardBorder
                                        )
                                    )
                                }
                                if (v.isCommercial) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = reserveText,
                                            onValueChange = { reserveText = it },
                                            label = { Text("Maint. Reserve (₹/km)") },
                                            placeholder = { Text("0.40", color = c.textMuted) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = fieldColors,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                val res = reserveText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 20.0) ?: 0.4
                                                reserveText = Formatters.cleanNumberInput(res)
                                                onToggleCommercial(true, res)
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Set", color = c.secondary, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Garage Compare strip (shown when 2+ vehicles exist)
        if (vehicles.size >= 2) {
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
                    Text("Garage Overview", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    vehicles.forEach { v ->
                        val nextSvc = (v.lastServiceOdometerKm + v.serviceIntervalKm) - v.currentOdometerKm
                        val daysLeft = if (v.serviceIntervalDays > 0 && v.lastServiceDateMs != null) {
                            Formatters.daysUntil(v.lastServiceDateMs + v.serviceIntervalDays.toLong() * 86_400_000L)
                        } else null
                        val svcOverdue = nextSvc <= 0 || (daysLeft != null && daysLeft < 0L)
                        val svcLabel = when {
                            nextSvc <= 0 -> "Svc overdue"
                            daysLeft != null && daysLeft < 0L -> "Svc ${-daysLeft}d late"
                            daysLeft != null && daysLeft <= 14L -> "Svc in ${daysLeft}d"
                            else -> "Svc in ${Formatters.km(nextSvc)}"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.cardElevated)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(v.name, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "${Formatters.km(v.currentOdometerKm)} odo" +
                                        (v.registrationNumber.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""),
                                    color = c.textSecondary,
                                    fontSize = 10.sp
                                )
                            }
                            Text(
                                text = svcLabel,
                                color = if (svcOverdue) c.alert else c.good,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Sample data tools (never deletes real user logs — use the trash icon in My Garage to remove a vehicle)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onLoadSample,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Load Sample Data", color = c.secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { confirmClear = true },
                        enabled = hasSampleData,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            "Clear Sample Data",
                            color = if (hasSampleData) c.alert else c.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    text = if (hasSampleData) {
                        "Sample entries active on ${settings.bikeName} — clearing them leaves real data untouched."
                    } else {
                        "Only sample data can be cleared here. To remove a vehicle completely, tap its trash icon above."
                    },
                    color = c.textMuted,
                    fontSize = 10.sp
                )
            }
        }

        item {
            com.motofuel.tracker.ui.components.MotoMechGFooter()
        }
    }
}
