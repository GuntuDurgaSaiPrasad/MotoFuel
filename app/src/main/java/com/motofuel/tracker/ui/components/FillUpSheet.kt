package com.motofuel.tracker.ui.components

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import java.io.File
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motofuel.tracker.data.CloudVisionScanner
import com.motofuel.tracker.data.FeatureFlags
import com.motofuel.tracker.data.FuelCalculator
import com.motofuel.tracker.data.NetworkUtil
import com.motofuel.tracker.data.PumpOcr
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.FuelEntry
import com.motofuel.tracker.model.FuelType
import com.motofuel.tracker.model.VehicleType
import com.motofuel.tracker.ui.theme.MotoFuelColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

@Composable
fun FillUpFormCard(
    title: String,
    currencySymbol: String,
    existingEntries: List<FuelEntry>,
    initialEntry: FuelEntry? = null,
    suggestedOdometerKm: Double = 0.0,
    vehicleId: Long = 1L,
    vehicleType: VehicleType = VehicleType.BIKE,
    defaultFuelType: FuelType = FuelType.PETROL,
    onSave: (FuelEntry) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MotoFuelColors.current
    val context = LocalContext.current

    val lastFill = remember(existingEntries, initialEntry) {
        existingEntries.filter { it.id != initialEntry?.id }.maxByOrNull { it.odometerKm }
    }
    val initialFuelType = remember(initialEntry, lastFill, defaultFuelType, vehicleType) {
        when {
            initialEntry != null -> initialEntry.fuelType
            defaultFuelType.isElectric -> FuelType.EV
            lastFill != null && lastFill.fuelType.quantityUnit == defaultFuelType.quantityUnit -> lastFill.fuelType
            else -> defaultFuelType
        }
    }
    val lastPricePerL = remember(lastFill, initialEntry, initialFuelType) {
        initialEntry?.pricePerLiter?.takeIf { it > 0.0 }
            ?: lastFill?.takeIf { it.fuelType.quantityUnit == initialFuelType.quantityUnit }?.pricePerLiter?.takeIf { it > 0.0 }
    }

    var tripMode by remember { mutableStateOf(false) }
    var readingText by remember(initialEntry) {
        mutableStateOf(initialEntry?.let { Formatters.cleanNumberInput(it.odometerKm) } ?: "")
    }
    var fuelType by remember(initialEntry, initialFuelType) {
        mutableStateOf(initialFuelType)
    }
    var priceText by remember(initialEntry, lastPricePerL) {
        mutableStateOf(lastPricePerL?.let { String.format(Locale.US, "%.2f", it) } ?: "")
    }
    var litersText by remember(initialEntry) {
        mutableStateOf(initialEntry?.let { Formatters.cleanNumberInput(it.liters) } ?: "")
    }
    var costText by remember(initialEntry) {
        mutableStateOf(initialEntry?.let { Formatters.cleanNumberInput(it.totalCost) } ?: "")
    }
    var autoCalc by remember { mutableStateOf(lastPricePerL != null) }
    var lastEdited by remember { mutableStateOf("liters") }

    var selectedTimestampMs by remember(initialEntry) {
        mutableLongStateOf(initialEntry?.timestampMs ?: System.currentTimeMillis())
    }
    var noteText by remember(initialEntry) { mutableStateOf(initialEntry?.note ?: "") }
    var isFullTank by remember(initialEntry) { mutableStateOf(initialEntry?.isFullTank ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    var scanMode by remember { mutableStateOf("pump") } // "pump" or "odo"
    var isScanning by remember { mutableStateOf(false) }
    var scanStatus by remember { mutableStateOf<String?>(null) }
    var rawScanText by remember { mutableStateOf("") }
    var showRawScan by remember { mutableStateOf(false) }
    var pendingScanFile by remember { mutableStateOf<File?>(null) }
    var lastScannedOdo by remember { mutableStateOf<Double?>(null) }
    var lastScannedTrip by remember { mutableStateOf<Double?>(null) }
    var isOnline by remember { mutableStateOf(if (FeatureFlags.ENABLE_DISPLAY_SCANNER) NetworkUtil.isOnline(context) else false) }
    var hasAiKey by remember { mutableStateOf(if (FeatureFlags.ENABLE_DISPLAY_SCANNER) CloudVisionScanner.hasApiKey(context) else false) }
    var showAiKeyDialog by remember { mutableStateOf(false) }

    fun applyPumpResult(raw: String, parsed: com.motofuel.tracker.data.ParsedPumpDisplay) {
        rawScanText = raw
        val found = mutableListOf<String>()
        if (parsed.pricePerLiter != null) {
            priceText = String.format(Locale.US, "%.2f", parsed.pricePerLiter)
            found.add("rate")
        }
        if (parsed.liters != null) {
            litersText = String.format(Locale.US, "%.2f", parsed.liters)
            found.add("liters")
        }
        if (parsed.totalCost != null) {
            costText = String.format(Locale.US, "%.2f", parsed.totalCost)
            found.add("amount")
        }
        scanStatus = when {
            parsed.mathVerified -> "Verified (${found.joinToString(", ")}) — edit if needed"
            found.isNotEmpty() -> "Partial read (${found.joinToString(", ")}) — please check"
            else -> "Couldn't read pump display — please enter manually"
        }
    }

    fun applyOdoResult(raw: String, parsed: com.motofuel.tracker.data.ParsedOdoDisplay) {
        rawScanText = raw
        lastScannedOdo = parsed.odoKm
        lastScannedTrip = parsed.tripKm
        if (parsed.readingKm != null) {
            val availBaseOdo = (lastFill?.odometerKm ?: suggestedOdometerKm).coerceAtLeast(0.0)
            if (parsed.detectedTrip && initialEntry == null && availBaseOdo > 0.0) {
                tripMode = true
            } else if (!parsed.detectedTrip && tripMode) {
                tripMode = false
            }
            readingText = Formatters.cleanNumberInput(parsed.readingKm)
            scanStatus = "${if (parsed.detectedTrip) "Trip" else "Odo"} scanned: ${Formatters.cleanNumberInput(parsed.readingKm)} km — verify before saving"
        } else {
            scanStatus = "Couldn't read meter — shoot closer & straight-on"
        }
    }

    val scanCameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val file = pendingScanFile
        pendingScanFile = null
        if (ok && file != null && file.exists()) {
            scope.launch {
                isScanning = true
                if (CloudVisionScanner.hasApiKey(context) && NetworkUtil.isOnline(context)) {
                    scanStatus = if (scanMode == "pump") "AI reading pump display..." else "AI reading meter display..."
                    if (scanMode == "pump") {
                        CloudVisionScanner.scanPumpFile(context, file)
                            .onSuccess { p -> applyPumpResult(p.rawText, p) }
                            .onFailure {
                                val (raw, fallback) = PumpOcr.recognizePumpFromFile(file)
                                applyPumpResult(raw, fallback)
                            }
                    } else {
                        CloudVisionScanner.scanOdoFile(context, file, preferTrip = tripMode)
                            .onSuccess { o -> applyOdoResult(o.rawText, o) }
                            .onFailure {
                                val (raw, fallback) = PumpOcr.recognizeOdoFromFile(file, preferTrip = tripMode)
                                applyOdoResult(raw, fallback)
                            }
                    }
                    runCatching { file.delete() }
                } else {
                    scanStatus = if (scanMode == "pump") "Scanning pump display..." else "Scanning meter display..."
                    if (scanMode == "pump") {
                        val (raw, parsed) = PumpOcr.recognizePumpFromFile(file)
                        runCatching { file.delete() }
                        applyPumpResult(raw, parsed)
                    } else {
                        val (raw, parsed) = PumpOcr.recognizeOdoFromFile(file, preferTrip = tripMode)
                        runCatching { file.delete() }
                        applyOdoResult(raw, parsed)
                    }
                }
                isScanning = false
            }
        } else {
            runCatching { file?.delete() }
        }
    }

    val scanGalleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isScanning = true
                if (CloudVisionScanner.hasApiKey(context) && NetworkUtil.isOnline(context)) {
                    scanStatus = if (scanMode == "pump") "AI reading pump photo..." else "AI reading meter photo..."
                    if (scanMode == "pump") {
                        CloudVisionScanner.scanPumpUri(context, uri)
                            .onSuccess { p -> applyPumpResult(p.rawText, p) }
                            .onFailure {
                                val (raw, fallback) = PumpOcr.recognizePumpFromUri(context, uri)
                                applyPumpResult(raw, fallback)
                            }
                    } else {
                        CloudVisionScanner.scanOdoUri(context, uri, preferTrip = tripMode)
                            .onSuccess { o -> applyOdoResult(o.rawText, o) }
                            .onFailure {
                                val (raw, fallback) = PumpOcr.recognizeOdoFromUri(context, uri, preferTrip = tripMode)
                                applyOdoResult(raw, fallback)
                            }
                    }
                } else {
                    scanStatus = if (scanMode == "pump") "Scanning pump photo..." else "Scanning meter photo..."
                    if (scanMode == "pump") {
                        val (raw, parsed) = PumpOcr.recognizePumpFromUri(context, uri)
                        applyPumpResult(raw, parsed)
                    } else {
                        val (raw, parsed) = PumpOcr.recognizeOdoFromUri(context, uri, preferTrip = tripMode)
                        applyOdoResult(raw, parsed)
                    }
                }
                isScanning = false
            }
        }
    }

    if (showAiKeyDialog) {
        var keyText by remember { mutableStateOf(CloudVisionScanner.getApiKey(context)) }
        AlertDialog(
            onDismissRequest = { showAiKeyDialog = false },
            containerColor = c.card,
            title = { Text("Enable AI Display Scan", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste your free Google AI Studio Gemini API key to read 7-segment pump & bike displays with high accuracy while online. Stored only on your phone.",
                        color = c.textSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = keyText,
                        onValueChange = { keyText = it },
                        label = { Text("Gemini API Key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Get a free key at aistudio.google.com/apikey →",
                        color = c.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(CloudVisionScanner.API_KEY_HELP_URL))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        CloudVisionScanner.saveApiKey(context, keyText)
                        hasAiKey = CloudVisionScanner.hasApiKey(context)
                        showAiKeyDialog = false
                        Toast.makeText(
                            context,
                            if (hasAiKey) "AI Display Scan enabled!" else "AI key cleared",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAiKeyDialog = false }) {
                    Text("Cancel", color = c.textSecondary)
                }
            }
        )
    }

    fun startCameraScan(mode: String) {
        scanMode = mode
        runCatching {
            val (file, uri) = PumpOcr.createTempScanOutput(context, mode)
            pendingScanFile = file
            scanCameraLauncher.launch(uri)
        }.onFailure {
            Toast.makeText(context, "Camera unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    fun startGalleryScan(mode: String) {
        scanMode = mode
        scanGalleryLauncher.launch(arrayOf("image/*"))
    }

    if (showRawScan) {
        AlertDialog(
            onDismissRequest = { showRawScan = false },
            containerColor = c.card,
            title = { Text("Scanned Display Text", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = rawScanText.ifBlank { "No text detected. Try a closer, glare-free photo." },
                        color = c.textSecondary,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showRawScan = false }) {
                    Text("Close", color = c.primary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    fun parseNum(raw: String): Double? = raw.replace(",", ".").toDoubleOrNull()

    val baseOdo = (lastFill?.odometerKm ?: suggestedOdometerKm).coerceAtLeast(0.0)
    val rawReading = parseNum(readingText)
    val odoVal = when {
        rawReading == null -> null
        tripMode -> if (rawReading > 0.0) baseOdo + rawReading else null
        else -> rawReading
    }

    val litVal = parseNum(litersText)
    val costVal = parseNum(costText)

    val displayPricePerL = parseNum(priceText)?.takeIf { it > 0.0 }
        ?: if (litVal != null && litVal > 0.0 && costVal != null && costVal >= 0.0) costVal / litVal else null

    val estMileage = if (odoVal != null && litVal != null) {
        FuelCalculator.previewMileage(
            existingEntries = existingEntries,
            newOdometerKm = odoVal,
            newLiters = litVal,
            isFullTank = isFullTank,
            editingId = initialEntry?.id
        )
    } else null

    val tripDelta = if (odoVal != null) {
        val prev = existingEntries
            .filter { it.id != initialEntry?.id && it.odometerKm < odoVal }
            .maxByOrNull { it.odometerKm }
        if (prev != null) odoVal - prev.odometerKm else null
    } else null

    fun openDatePicker() {
        val zone = ZoneId.systemDefault()
        val current = Instant.ofEpochMilli(selectedTimestampMs).atZone(zone).toLocalDate()
        DatePickerDialog(
            context,
            { _, year, monthZero, day ->
                val pickedDate = LocalDate.of(year, monthZero + 1, day)
                val nowTime = Instant.ofEpochMilli(selectedTimestampMs).atZone(zone).toLocalTime()
                    .takeIf { it != LocalTime.MIDNIGHT } ?: LocalTime.NOON
                selectedTimestampMs = pickedDate.atTime(nowTime).atZone(zone).toInstant().toEpochMilli()
            },
            current.year,
            current.monthValue - 1,
            current.dayOfMonth
        ).show()
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.primary,
        unfocusedBorderColor = c.cardBorder,
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        focusedLabelColor = c.primary,
        unfocusedLabelColor = c.textSecondary,
        cursorColor = c.primary,
        focusedContainerColor = c.cardElevated,
        unfocusedContainerColor = c.cardElevated
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(c.card)
            .border(1.dp, c.cardBorder, RoundedCornerShape(24.dp))
            .padding(20.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.primarySoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.LocalGasStation, contentDescription = null, tint = c.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                if (suggestedOdometerKm > 0.0 && initialEntry == null) {
                    Text("Last odo: ${Formatters.km(suggestedOdometerKm)}", color = c.textSecondary, fontSize = 12.sp)
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = c.textSecondary)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Date Picker + Auto-calc toggle row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.cardElevated)
                    .border(1.dp, c.cardBorder, RoundedCornerShape(10.dp))
                    .clickable { openDatePicker() }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = c.secondary, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(Formatters.dateFull(selectedTimestampMs), color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (autoCalc) c.primarySoft else c.cardElevated)
                    .border(1.dp, if (autoCalc) c.primary else c.cardBorder, RoundedCornerShape(10.dp))
                    .clickable { autoCalc = !autoCalc }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = if (autoCalc) c.primary else c.textMuted, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (autoCalc) "Auto-calc" else "Manual", color = if (autoCalc) c.primary else c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Online: prompt Scan / Upload Image • Offline: calm manual-entry hint
        if (FeatureFlags.ENABLE_DISPLAY_SCANNER) {
        if (!isOnline) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.cardElevated)
                    .border(1.dp, c.cardBorder, RoundedCornerShape(12.dp))
                    .clickable { isOnline = NetworkUtil.isOnline(context) }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Offline — enter fuel & meter details below",
                    color = c.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Retry",
                    color = c.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.primarySoft)
                        .border(1.dp, c.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable(enabled = !isScanning) {
                            if (!hasAiKey) showAiKeyDialog = true else startCameraScan("pump")
                        }
                        .padding(horizontal = 9.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isScanning && scanMode == "pump") {
                        CircularProgressIndicator(color = c.primary, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                    } else {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = c.primary, modifier = Modifier.size(15.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan Pump", color = c.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Icon(
                        Icons.Rounded.PhotoLibrary,
                        contentDescription = "Upload pump photo",
                        tint = c.primary.copy(alpha = 0.75f),
                        modifier = Modifier
                            .size(15.dp)
                            .clickable(enabled = !isScanning) {
                                if (!hasAiKey) showAiKeyDialog = true else startGalleryScan("pump")
                            }
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.secondarySoft)
                        .border(1.dp, c.secondary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable(enabled = !isScanning) {
                            if (!hasAiKey) showAiKeyDialog = true else startCameraScan("odo")
                        }
                        .padding(horizontal = 9.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isScanning && scanMode == "odo") {
                        CircularProgressIndicator(color = c.secondary, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                    } else {
                        Icon(Icons.Rounded.Speed, contentDescription = null, tint = c.secondary, modifier = Modifier.size(15.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan Odo/Trip", color = c.secondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Icon(
                        Icons.Rounded.PhotoLibrary,
                        contentDescription = "Upload meter photo",
                        tint = c.secondary.copy(alpha = 0.75f),
                        modifier = Modifier
                            .size(15.dp)
                            .clickable(enabled = !isScanning) {
                                if (!hasAiKey) showAiKeyDialog = true else startGalleryScan("odo")
                            }
                    )
                }
            }
            if (!hasAiKey) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAiKeyDialog = true }
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Online — add free Gemini key for accurate AI scan",
                        color = c.textMuted,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "Setup",
                        color = c.primary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (scanStatus != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = scanStatus!!,
                        color = if (scanStatus!!.startsWith("Verified") || scanStatus!!.contains("scanned")) c.good else c.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (rawScanText.isNotBlank()) {
                        Text(
                            text = "See text",
                            color = c.secondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable { showRawScan = true }
                                .padding(start = 6.dp)
                        )
                    }
                }
            }
            if (lastScannedOdo != null && lastScannedTrip != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (!tripMode) c.primarySoft else c.cardElevated)
                            .border(1.dp, if (!tripMode) c.primary else c.cardBorder, RoundedCornerShape(999.dp))
                            .clickable {
                                tripMode = false
                                readingText = Formatters.cleanNumberInput(lastScannedOdo!!)
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text("Use ODO ${Formatters.cleanNumberInput(lastScannedOdo!!)}", color = if (!tripMode) c.primary else c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    if (initialEntry == null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (tripMode) c.secondarySoft else c.cardElevated)
                                .border(1.dp, if (tripMode) c.secondary else c.cardBorder, RoundedCornerShape(999.dp))
                                .clickable {
                                    tripMode = true
                                    readingText = Formatters.cleanNumberInput(lastScannedTrip!!)
                                }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text("Use Trip ${Formatters.cleanNumberInput(lastScannedTrip!!)}", color = if (tripMode) c.secondary else c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        }
        Spacer(modifier = Modifier.height(10.dp))

        // Fuel Type Chips (for EV vehicles keep EV locked; otherwise show matching fuels for vehicle type)
        if (!defaultFuelType.isElectric) {
            val fuelChips = remember(vehicleType, defaultFuelType) {
                val allowed = when (vehicleType) {
                    VehicleType.BIKE, VehicleType.SCOOTER -> listOf(FuelType.PETROL, FuelType.PREMIUM, FuelType.E20)
                    VehicleType.CAR -> when (defaultFuelType) {
                        FuelType.DIESEL -> listOf(FuelType.DIESEL)
                        FuelType.CNG -> listOf(FuelType.CNG, FuelType.PETROL)
                        FuelType.HYBRID -> listOf(FuelType.HYBRID, FuelType.PETROL, FuelType.PREMIUM, FuelType.E20)
                        else -> listOf(FuelType.PETROL, FuelType.PREMIUM, FuelType.E20, FuelType.DIESEL, FuelType.HYBRID, FuelType.CNG)
                    }
                }
                if (fuelType in allowed || fuelType.isElectric) allowed else allowed + fuelType
            }
            if (fuelChips.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    fuelChips.forEach { ft ->
                        val selected = fuelType == ft
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) c.secondarySoft else c.cardElevated)
                                .border(1.dp, if (selected) c.secondary else c.cardBorder, RoundedCornerShape(999.dp))
                                .clickable {
                                    if (ft.quantityUnit != fuelType.quantityUnit) {
                                        priceText = ""
                                    }
                                    fuelType = ft
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = ft.label,
                                color = if (selected) c.secondary else c.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Odometer / Trip Meter Toggle
        if (initialEntry == null && baseOdo > 0.0) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.cardElevated)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(false to "Odometer", true to "Trip km").forEach { (isTrip, label) ->
                    val active = tripMode == isTrip
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) c.primary else c.cardElevated)
                            .clickable {
                                tripMode = isTrip
                                readingText = ""
                                errorMsg = null
                            }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (active) c.onPrimary else c.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        // Odometer or Trip distance input
        OutlinedTextField(
            value = readingText,
            onValueChange = { readingText = it; errorMsg = null },
            label = { Text(if (tripMode) "Trip Distance (km)" else "Odometer (km)") },
            placeholder = {
                Text(
                    if (tripMode) "e.g. 245"
                    else if (suggestedOdometerKm > 0) "e.g. ${(suggestedOdometerKm + 250).toInt()}"
                    else "e.g. 12450",
                    color = c.textMuted
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            supportingText = if (tripMode && odoVal != null) {
                { Text("New odometer: ${Formatters.km(odoVal)}", color = c.secondary, fontSize = 11.sp) }
            } else if (!tripMode && tripDelta != null && tripDelta > 0) {
                { Text("Trip: +${Formatters.km(tripDelta)} since previous fill", color = c.secondary, fontSize = 11.sp) }
            } else null,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (autoCalc) {
            OutlinedTextField(
                value = priceText,
                onValueChange = { raw ->
                    priceText = raw
                    errorMsg = null
                    val p = parseNum(raw)
                    if (p != null && p > 0.0) {
                        if (lastEdited == "liters") {
                            val l = parseNum(litersText)
                            if (l != null && l > 0.0) costText = String.format(Locale.US, "%.2f", l * p)
                        } else {
                            val k = parseNum(costText)
                            if (k != null && k > 0.0) litersText = String.format(Locale.US, "%.2f", k / p)
                        }
                    }
                },
                label = { Text(fuelType.priceLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                supportingText = {
                    val qtyWord = if (fuelType.isElectric) "Energy (kWh)" else "Fuel (${fuelType.quantityUnit})"
                    Text("Type either $qtyWord or Total Cost — the other calculates automatically", color = c.textMuted, fontSize = 10.sp)
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = litersText,
                onValueChange = { raw ->
                    litersText = raw
                    lastEdited = "liters"
                    errorMsg = null
                    if (autoCalc) {
                        val l = parseNum(raw)
                        val p = parseNum(priceText)
                        if (l != null && l >= 0.0 && p != null && p > 0.0) {
                            costText = if (raw.isBlank()) "" else String.format(Locale.US, "%.2f", l * p)
                        }
                    }
                },
                label = { Text(if (fuelType.isElectric) "Energy (kWh)" else "Fuel (${fuelType.quantityUnit})") },
                placeholder = { Text(if (fuelType.isElectric) "e.g. 3.2" else "e.g. 8.5", color = c.textMuted) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = costText,
                onValueChange = { raw ->
                    costText = raw
                    lastEdited = "cost"
                    errorMsg = null
                    if (autoCalc) {
                        val k = parseNum(raw)
                        val p = parseNum(priceText)
                        if (k != null && k >= 0.0 && p != null && p > 0.0) {
                            litersText = if (raw.isBlank()) "" else String.format(Locale.US, "%.2f", k / p)
                        }
                    }
                },
                label = { Text("Total ($currencySymbol)") },
                placeholder = { Text("e.g. 850", color = c.textMuted) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
        }

        if (displayPricePerL != null || estMileage != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.cardElevated)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (estMileage != null) {
                    Text("Est. ${Formatters.mileage(estMileage)} ${fuelType.efficiencyUnit}", color = c.good, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                } else {
                    Text(if (fuelType.isElectric) "Charge details" else "Fill details", color = c.textMuted, fontSize = 12.sp)
                }
                if (displayPricePerL != null) {
                    Text("${Formatters.money(displayPricePerL, currencySymbol)}/${fuelType.quantityUnit}", color = c.secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.cardElevated)
                .clickable { isFullTank = !isFullTank }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(if (fuelType.isElectric) "Charged to 100%" else "Full tank fill-up", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (fuelType.isElectric) {
                        if (isFullTank) "Best for accurate km/kWh range" else "Partial charge (combined on next 100%)"
                    } else {
                        if (isFullTank) "Best for accurate tank-to-tank mileage" else "Partial top-up (combined on next full fill)"
                    },
                    color = c.textSecondary,
                    fontSize = 11.sp
                )
            }
            Switch(
                checked = isFullTank,
                onCheckedChange = { isFullTank = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = c.onPrimary,
                    checkedTrackColor = c.primary,
                    uncheckedThumbColor = c.textSecondary,
                    uncheckedTrackColor = c.cardBorder
                )
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it },
            label = { Text("Station / Note (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        if (errorMsg != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(errorMsg!!, color = c.alert, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onDismiss, modifier = Modifier.weight(0.4f)) {
                Text("Cancel", color = c.textSecondary, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = {
                    when {
                        odoVal == null || odoVal <= 0.0 -> errorMsg = if (tripMode) "Enter trip distance > 0." else "Enter a valid odometer reading."
                        litVal == null || litVal <= 0.0 -> errorMsg = when (fuelType) {
                            FuelType.EV -> "Enter energy (kWh) greater than 0."
                            FuelType.CNG -> "Enter CNG (kg) greater than 0."
                            else -> "Enter fuel liters greater than 0."
                        }
                        costVal == null || costVal < 0.0 -> errorMsg = "Enter a valid total cost."
                        else -> onSave(
                            FuelEntry(
                                id = initialEntry?.id ?: 0L,
                                vehicleId = initialEntry?.vehicleId ?: vehicleId,
                                odometerKm = odoVal,
                                liters = litVal,
                                totalCost = costVal,
                                isFullTank = isFullTank,
                                fuelType = fuelType,
                                timestampMs = selectedTimestampMs,
                                note = noteText.trim()
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.6f)
                    .height(48.dp)
            ) {
                Text(
                    if (initialEntry == null) (if (fuelType.isElectric) "Save Charge" else "Save Fill-Up") else "Update",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}
