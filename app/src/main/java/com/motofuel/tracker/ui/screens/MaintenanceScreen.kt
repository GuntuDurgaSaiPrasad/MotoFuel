package com.motofuel.tracker.ui.screens

import android.app.DatePickerDialog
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
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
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
import com.motofuel.tracker.data.InvoiceOcr
import com.motofuel.tracker.data.InvoiceStore
import com.motofuel.tracker.model.BikeSettings
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.FuelStats
import com.motofuel.tracker.model.MaintenanceCategory
import com.motofuel.tracker.model.MaintenanceEntry
import com.motofuel.tracker.ui.theme.MotoFuelColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Composable
fun MaintenanceScreen(
    settings: BikeSettings,
    stats: FuelStats,
    items: List<MaintenanceEntry>,
    incomingDraft: MaintenanceEntry? = null,
    vehicleType: com.motofuel.tracker.model.VehicleType = com.motofuel.tracker.model.VehicleType.BIKE,
    isElectric: Boolean = false,
    onConsumeDraft: () -> Unit = {},
    onExportPdf: () -> Unit = {},
    onSave: (MaintenanceEntry) -> Unit,
    onDelete: (MaintenanceEntry) -> Unit
) {
    val c = MotoFuelColors.current
    val context = LocalContext.current
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MaintenanceEntry?>(null) }
    var presetCategory by remember { mutableStateOf<MaintenanceCategory?>(null) }
    var pendingDelete by remember { mutableStateOf<MaintenanceEntry?>(null) }
    var categoryFilter by remember { mutableStateOf<MaintenanceCategory?>(null) }
    val filteredItems = remember(items, categoryFilter) {
        if (categoryFilter == null) items else items.filter { it.category == categoryFilter }
    }

    LaunchedEffect(incomingDraft) {
        if (incomingDraft != null) {
            editing = incomingDraft
            presetCategory = incomingDraft.category
            showForm = true
            onConsumeDraft()
        }
    }

    if (pendingDelete != null) {
        val target = pendingDelete!!
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = c.card,
            title = { Text("Delete Record?", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Remove \"${target.title}\" from maintenance log?", color = c.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = { onDelete(target); pendingDelete = null },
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

    if (showForm) {
        Dialog(
            onDismissRequest = { showForm = false; editing = null; presetCategory = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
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
                MaintenanceFormCard(
                    vehicleId = settings.activeVehicleId,
                    currency = settings.currencySymbol,
                    currentOdoKm = stats.currentOdometerKm,
                    initialEntry = editing,
                    initialCategory = presetCategory,
                    onSave = {
                        onSave(it)
                        showForm = false
                        editing = null
                        presetCategory = null
                    },
                    onDismiss = {
                        showForm = false
                        editing = null
                        presetCategory = null
                    }
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Service & Invoices", color = c.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (stats.overdueMaintenanceCount > 0) "${settings.bikeName} • ${stats.overdueMaintenanceCount} overdue"
                        else if (stats.dueMaintenanceCount > 0) "${settings.bikeName} • ${stats.dueMaintenanceCount} due soon"
                        else "${settings.bikeName} • oil, bills & invoices",
                        color = if (stats.overdueMaintenanceCount > 0) c.alert else c.textSecondary,
                        fontSize = 12.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (items.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onExportPdf,
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = c.secondary, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("PDF", color = c.secondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                    Button(
                        onClick = { editing = null; presetCategory = null; showForm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        // Combined Summary Card
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.card)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Text("MAINTENANCE SPEND", color = c.textMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = Formatters.money(stats.lifetimeMaintenanceSpend, settings.currencySymbol),
                        color = c.primary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.card)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Text("TOTAL COST / KM", color = c.textMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = Formatters.costPerKm(stats.totalCostPerKm, settings.currencySymbol),
                        color = c.secondary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Quick tip for service invoice import
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.secondarySoft)
                    .border(1.dp, c.cardBorder, RoundedCornerShape(14.dp))
                    .clickable {
                        editing = null
                        presetCategory = MaintenanceCategory.SERVICE
                        showForm = true
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Description, contentDescription = null, tint = c.secondary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Import Service Invoice", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Share any invoice PDF or screenshot to MotoFuel to auto-read cost, odometer & date — or tap here to attach it.",
                        color = c.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Quick-add preset chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    MaintenanceCategory.SERVICE,
                    MaintenanceCategory.OIL,
                    MaintenanceCategory.CHAIN,
                    MaintenanceCategory.BRAKES,
                    MaintenanceCategory.FILTER,
                    MaintenanceCategory.TIRES,
                    MaintenanceCategory.INSURANCE,
                    MaintenanceCategory.PUC
                ).filterNot { cat ->
                    (isElectric && (cat == MaintenanceCategory.OIL || cat == MaintenanceCategory.CHAIN || cat == MaintenanceCategory.FILTER || cat == MaintenanceCategory.PUC)) ||
                        (vehicleType != com.motofuel.tracker.model.VehicleType.BIKE && cat == MaintenanceCategory.CHAIN)
                }.forEach { cat ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.cardElevated)
                            .border(1.dp, c.cardBorder, RoundedCornerShape(999.dp))
                            .clickable {
                                editing = null
                                presetCategory = cat
                                showForm = true
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text("+ ${cat.label}", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (items.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No service records yet", color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Add your last service & attach the invoice PDF or photo.", color = c.textSecondary, fontSize = 13.sp)
                }
            }
        }

        if (items.size >= 2) {
            item {
                val cats = items.map { it.category }.distinct()
                if (cats.size >= 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val allSel = categoryFilter == null
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (allSel) c.primary else c.card)
                                .border(1.dp, if (allSel) c.primary else c.cardBorder, RoundedCornerShape(999.dp))
                                .clickable { categoryFilter = null }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("All", color = if (allSel) c.onPrimary else c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        cats.forEach { cat ->
                            val sel = categoryFilter == cat
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (sel) c.primary else c.card)
                                    .border(1.dp, if (sel) c.primary else c.cardBorder, RoundedCornerShape(999.dp))
                                    .clickable { categoryFilter = cat }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(cat.label, color = if (sel) c.onPrimary else c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        items(filteredItems, key = { it.id }) { entry ->
            val kmLeft = entry.nextDueKm?.let { it - stats.currentOdometerKm }
            val daysLeft = entry.nextDueDateMs?.let { Formatters.daysUntil(it) }
            val isOverdue = (kmLeft != null && kmLeft <= 0.0) || (daysLeft != null && daysLeft < 0L)
            val isSoon = !isOverdue && (
                (kmLeft != null && kmLeft in 0.01..250.0) ||
                    (daysLeft != null && daysLeft in 0L..14L)
                )

            val (badgeText, badgeBg, badgeColor) = when {
                isOverdue -> Triple("OVERDUE", c.alertSoft, c.alert)
                isSoon -> Triple("DUE SOON", c.primarySoft, c.primary)
                entry.nextDueKm != null || entry.nextDueDateMs != null -> Triple("OK", c.goodSoft, c.good)
                else -> Triple("LOGGED", c.cardElevated, c.textMuted)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.card)
                    .border(1.dp, c.cardBorder, RoundedCornerShape(16.dp))
                    .clickable { editing = entry; presetCategory = null; showForm = true }
                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(entry.title, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(badgeBg)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(badgeText, color = badgeColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = buildString {
                                append(entry.category.label)
                                append(" • ")
                                append(Formatters.dateFull(entry.timestampMs))
                                if (entry.odometerKm > 0) append(" • ${Formatters.km(entry.odometerKm)}")
                                if (entry.cost > 0) append(" • ${Formatters.money(entry.cost, settings.currencySymbol)}")
                            },
                            color = c.textSecondary,
                            fontSize = 12.sp
                        )
                        if (entry.dealerName.isNotBlank() || entry.invoiceNumber.isNotBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = listOfNotNull(
                                    entry.dealerName.takeIf { it.isNotBlank() },
                                    entry.invoiceNumber.takeIf { it.isNotBlank() }?.let { "Inv #$it" }
                                ).joinToString(" • "),
                                color = c.secondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        val reminderParts = buildList {
                            if (kmLeft != null) {
                                add(
                                    if (kmLeft <= 0) "Overdue ${Formatters.km(-kmLeft)}"
                                    else "${Formatters.km(kmLeft)} left"
                                )
                            }
                            if (daysLeft != null) {
                                add(
                                    when {
                                        daysLeft < 0 -> "${-daysLeft}d overdue"
                                        daysLeft == 0L -> "Due today"
                                        else -> "Due in ${daysLeft}d (${Formatters.dateShort(entry.nextDueDateMs!!)})"
                                    }
                                )
                            }
                        }
                        if (reminderParts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Next: " + reminderParts.joinToString(" • "),
                                color = if (isOverdue) c.alert else if (isSoon) c.primary else c.good,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (entry.invoicePath.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(c.primarySoft)
                                    .clickable {
                                        val ok = InvoiceStore.openInvoice(context, entry.invoicePath)
                                        if (!ok) Toast.makeText(context, "Invoice file not found", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, tint = c.primary, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("View Invoice", color = c.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (entry.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(entry.notes, color = c.textMuted, fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = { pendingDelete = entry }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = c.textMuted, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        item {
            com.motofuel.tracker.ui.components.MotoMechGFooter()
        }
    }
}

@Composable
private fun MaintenanceFormCard(
    vehicleId: Long,
    currency: String,
    currentOdoKm: Double,
    initialEntry: MaintenanceEntry?,
    initialCategory: MaintenanceCategory?,
    onSave: (MaintenanceEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MotoFuelColors.current
    val context = LocalContext.current
    val isEditingExisting = initialEntry != null && initialEntry.id != 0L
    val startCat = initialEntry?.category ?: initialCategory ?: MaintenanceCategory.SERVICE

    var category by remember(initialEntry, initialCategory) { mutableStateOf(startCat) }
    var title by remember(initialEntry, initialCategory) {
        mutableStateOf(initialEntry?.title?.ifBlank { startCat.label } ?: startCat.label)
    }
    var costText by remember(initialEntry) {
        mutableStateOf(initialEntry?.cost?.takeIf { it > 0 }?.let { Formatters.cleanNumberInput(it) } ?: "")
    }
    var odoText by remember(initialEntry, currentOdoKm) {
        val o = initialEntry?.odometerKm?.takeIf { it > 0 } ?: currentOdoKm
        mutableStateOf(Formatters.cleanNumberInput(o))
    }
    var serviceDateMs by remember(initialEntry) {
        mutableLongStateOf(initialEntry?.timestampMs ?: System.currentTimeMillis())
    }
    var dealerName by remember(initialEntry) { mutableStateOf(initialEntry?.dealerName ?: "") }
    var invoiceNumber by remember(initialEntry) { mutableStateOf(initialEntry?.invoiceNumber ?: "") }
    var invoicePath by remember(initialEntry) { mutableStateOf(initialEntry?.invoicePath ?: "") }

    var nextDueKmText by remember(initialEntry, initialCategory) {
        val suggested = initialEntry?.nextDueKm
            ?: startCat.defaultIntervalKm?.let { if (currentOdoKm > 0) currentOdoKm + it else null }
        mutableStateOf(suggested?.let { Formatters.cleanNumberInput(it) } ?: "")
    }
    var nextDueDateMs by remember(initialEntry, initialCategory) {
        val suggested = initialEntry?.nextDueDateMs
            ?: startCat.defaultIntervalDays?.let {
                LocalDate.now().plusDays(it).atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        mutableStateOf(suggested)
    }
    var notes by remember(initialEntry) { mutableStateOf(initialEntry?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var scanStatus by remember { mutableStateOf<String?>(null) }
    var rawScannedText by remember { mutableStateOf("") }
    var showRawDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    if (showRawDialog) {
        AlertDialog(
            onDismissRequest = { showRawDialog = false },
            containerColor = c.card,
            title = { Text("Text Read from Invoice", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = rawScannedText.ifBlank { "No text could be read from this file. Try a clearer screenshot or PDF." },
                        color = c.textSecondary,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showRawDialog = false }) {
                    Text("Close", color = c.primary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    fun runOcr(path: String, onlyEmptyFields: Boolean) {
        if (path.isBlank()) return
        scope.launch {
            isScanning = true
            scanStatus = "Reading invoice..."
            val parsed = InvoiceOcr.scanInvoiceFile(path)
            rawScannedText = parsed.rawText
            val found = mutableListOf<String>()
            if (parsed.cost != null && (!onlyEmptyFields || costText.isBlank())) {
                costText = Formatters.cleanNumberInput(parsed.cost)
                found.add("cost")
            }
            if (!parsed.invoiceNumber.isNullOrBlank() && (!onlyEmptyFields || invoiceNumber.isBlank())) {
                invoiceNumber = parsed.invoiceNumber
                found.add("invoice #")
            }
            if (parsed.odometerKm != null && (!onlyEmptyFields || odoText.isBlank() || odoText == Formatters.cleanNumberInput(currentOdoKm))) {
                odoText = Formatters.cleanNumberInput(parsed.odometerKm)
                nextDueKmText = Formatters.cleanNumberInput(parsed.odometerKm + (category.defaultIntervalKm ?: 6000.0))
                found.add("odometer")
            }
            if (!parsed.dealerHint.isNullOrBlank() && (!onlyEmptyFields || dealerName.isBlank())) {
                dealerName = parsed.dealerHint
                found.add("dealer")
            }
            if (parsed.dateMs != null && (!onlyEmptyFields || !isEditingExisting)) {
                serviceDateMs = parsed.dateMs
                category.defaultIntervalDays?.let { days ->
                    val svcDate = Instant.ofEpochMilli(parsed.dateMs).atZone(ZoneId.systemDefault()).toLocalDate()
                    nextDueDateMs = svcDate.plusDays(days).atTime(LocalTime.of(9, 0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                }
                found.add("date")
            }
            isScanning = false
            scanStatus = if (found.isNotEmpty()) {
                "Auto-filled: ${found.joinToString(", ")} (please verify)"
            } else {
                "Couldn't detect fields clearly — please fill manually"
            }
        }
    }

    // Auto-scan immediately if a draft arrived via Share -> MotoFuel with an attached invoice
    LaunchedEffect(initialEntry?.invoicePath) {
        if (!isEditingExisting && !initialEntry?.invoicePath.isNullOrBlank()) {
            runOcr(initialEntry!!.invoicePath, onlyEmptyFields = true)
        }
    }

    val attachLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val stored = InvoiceStore.importFromUri(context, uri)
            if (stored != null) {
                invoicePath = stored
                runOcr(stored, onlyEmptyFields = false)
            } else {
                Toast.makeText(context, "Could not attach file", Toast.LENGTH_SHORT).show()
            }
        }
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

    fun pickServiceDate() {
        val zone = ZoneId.systemDefault()
        val base = Instant.ofEpochMilli(serviceDateMs).atZone(zone).toLocalDate()
        DatePickerDialog(
            context,
            { _, year, monthZero, day ->
                serviceDateMs = LocalDate.of(year, monthZero + 1, day)
                    .atTime(LocalTime.of(10, 0))
                    .atZone(zone)
                    .toInstant()
                    .toEpochMilli()
            },
            base.year,
            base.monthValue - 1,
            base.dayOfMonth
        ).show()
    }

    fun pickDueDate() {
        val zone = ZoneId.systemDefault()
        val base = nextDueDateMs?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            ?: LocalDate.now().plusMonths(3)
        DatePickerDialog(
            context,
            { _, year, monthZero, day ->
                nextDueDateMs = LocalDate.of(year, monthZero + 1, day)
                    .atTime(LocalTime.of(9, 0))
                    .atZone(zone)
                    .toInstant()
                    .toEpochMilli()
            },
            base.year,
            base.monthValue - 1,
            base.dayOfMonth
        ).show()
    }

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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.primarySoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Build, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = if (!isEditingExisting) "Log Service / Invoice" else "Edit Service",
                color = c.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = c.textSecondary)
            }
        }

        // Category selector chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MaintenanceCategory.entries.forEach { cat ->
                val selected = category == cat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) c.primarySoft else c.cardElevated)
                        .border(1.dp, if (selected) c.primary else c.cardBorder, RoundedCornerShape(999.dp))
                        .clickable {
                            category = cat
                            if (!isEditingExisting) {
                                title = cat.label
                                val baseOdo = odoText.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0.0 } ?: currentOdoKm
                                nextDueKmText = cat.defaultIntervalKm?.let {
                                    if (baseOdo > 0.0) Formatters.cleanNumberInput(baseOdo + it) else ""
                                } ?: ""
                                nextDueDateMs = cat.defaultIntervalDays?.let { days ->
                                    Instant.ofEpochMilli(serviceDateMs).atZone(ZoneId.systemDefault()).toLocalDate()
                                        .plusDays(days).atTime(LocalTime.of(9, 0))
                                        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                }
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = cat.label,
                        color = if (selected) c.primary else c.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it; errorMsg = null },
            label = { Text("Title") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        // Service Date chip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(c.cardElevated)
                .border(1.dp, c.cardBorder, RoundedCornerShape(12.dp))
                .clickable { pickServiceDate() }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = c.secondary, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Service Date", color = c.textSecondary, fontSize = 12.sp)
            }
            Text(Formatters.dateFull(serviceDateMs), color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = costText,
                onValueChange = { costText = it },
                label = { Text("Cost ($currency)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = odoText,
                onValueChange = { odoText = it },
                label = { Text("Odo (km)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
        }

        // Dealer & Invoice Number + quick chip
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = dealerName,
                onValueChange = { dealerName = it },
                label = { Text("Dealer / Workshop") },
                placeholder = { Text("Authorized Service", color = c.textMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = invoiceNumber,
                onValueChange = { invoiceNumber = it },
                label = { Text("Invoice #") },
                placeholder = { Text("Optional", color = c.textMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
        }

        if (dealerName.isBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.secondarySoft)
                    .clickable { dealerName = "Authorized Service" }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text("+ Authorized Service", color = c.secondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Attach Invoice PDF / Photo + Auto-Scan OCR
        if (invoicePath.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.primarySoft)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            color = c.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(Icons.Rounded.Description, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = InvoiceStore.fileDisplayName(invoicePath),
                        color = c.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { InvoiceStore.openInvoice(context, invoicePath) }
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.card)
                            .clickable(enabled = !isScanning) { runOcr(invoicePath, onlyEmptyFields = false) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = c.secondary, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Auto-fill", color = c.secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { invoicePath = ""; scanStatus = null }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = c.primary, modifier = Modifier.size(16.dp))
                    }
                }
                if (scanStatus != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = scanStatus!!,
                            color = if (scanStatus!!.startsWith("Auto-filled")) c.good else c.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (rawScannedText.isNotBlank()) {
                            Text(
                                text = "See text",
                                color = c.secondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { showRawDialog = true }
                                    .padding(start = 8.dp)
                            )
                        }
                    }
                }
            }
        } else {
            OutlinedButton(
                onClick = { attachLauncher.launch(arrayOf("application/pdf", "image/*")) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = c.secondary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Attach & Auto-Read Invoice (PDF / Photo)", color = c.secondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = nextDueKmText,
                onValueChange = { nextDueKmText = it },
                label = { Text("Next Due (km)") },
                placeholder = { Text("Optional", color = c.textMuted) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.cardElevated)
                    .border(1.dp, c.cardBorder, RoundedCornerShape(14.dp))
                    .clickable { pickDueDate() }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = c.secondary, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Next Due Date", color = c.textSecondary, fontSize = 10.sp)
                }
                Text(
                    text = nextDueDateMs?.let { Formatters.dateFull(it) } ?: "Tap to set",
                    color = c.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (nextDueDateMs != null) {
            TextButton(onClick = { nextDueDateMs = null }, contentPadding = PaddingValues(0.dp)) {
                Text("Clear due date", color = c.textMuted, fontSize = 11.sp)
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        if (errorMsg != null) {
            Text(errorMsg!!, color = c.alert, fontSize = 12.sp)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TextButton(onClick = onDismiss, modifier = Modifier.weight(0.4f)) {
                Text("Cancel", color = c.textSecondary, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = {
                    if (title.trim().isBlank()) {
                        errorMsg = "Enter a maintenance title."
                    } else {
                        onSave(
                            MaintenanceEntry(
                                id = initialEntry?.id ?: 0L,
                                vehicleId = initialEntry?.vehicleId ?: vehicleId,
                                title = title.trim(),
                                category = category,
                                cost = costText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                odometerKm = odoText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                timestampMs = serviceDateMs,
                                nextDueKm = nextDueKmText.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0.0 },
                                nextDueDateMs = nextDueDateMs,
                                notes = notes.trim(),
                                invoiceNumber = invoiceNumber.trim(),
                                dealerName = dealerName.trim(),
                                invoicePath = invoicePath.trim()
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
                Text(if (!isEditingExisting) "Save" else "Update", fontWeight = FontWeight.Bold)
            }
        }
    }
}
