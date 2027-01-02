package com.motofuel.tracker.ui.screens

import android.app.DatePickerDialog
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.ViewAgenda
import com.motofuel.tracker.ui.components.QuickShowDocsDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.motofuel.tracker.data.DocumentStore
import com.motofuel.tracker.data.MapHelper
import com.motofuel.tracker.data.StoreCatalog
import com.motofuel.tracker.model.BikeSettings
import com.motofuel.tracker.model.DocumentType
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.VehicleDocument
import com.motofuel.tracker.model.VehicleType
import com.motofuel.tracker.ui.theme.MotoFuelColors
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Composable
fun DocumentsScreen(
    settings: BikeSettings,
    documents: List<VehicleDocument>,
    isUnlocked: Boolean,
    isElectric: Boolean = false,
    vehicleType: VehicleType = VehicleType.BIKE,
    onRequestUnlock: () -> Unit,
    onToggleLock: (Boolean) -> Unit,
    onToggleGridView: (Boolean) -> Unit,
    onExternalLaunch: () -> Unit = {},
    onSave: (VehicleDocument) -> Unit,
    onDelete: (VehicleDocument) -> Unit,
    onRenewalSnoozed: () -> Unit = {}
) {
    val c = MotoFuelColors.current
    val context = LocalContext.current

    if (settings.docsLockEnabled && !isUnlocked) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(c.card)
                    .border(1.dp, c.cardBorder, RoundedCornerShape(24.dp))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.primarySoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = c.primary, modifier = Modifier.size(34.dp))
                }
                Text("Document Vault Locked", color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Unlock with your fingerprint, face, or device PIN to view your RC, DL, Insurance, PUC & invoices.",
                    color = c.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onRequestUnlock,
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Unlock Vault", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<VehicleDocument?>(null) }
    var presetType by remember { mutableStateOf<DocumentType?>(null) }
    var showQuickShow by remember { mutableStateOf(false) }
    var quickShowInitialId by remember { mutableStateOf<Long?>(null) }

    if (showQuickShow && documents.isNotEmpty()) {
        QuickShowDocsDialog(
            documents = documents,
            vehicleName = settings.bikeName,
            initialDocId = quickShowInitialId,
            onExternalLaunch = onExternalLaunch,
            onDismiss = { showQuickShow = false; quickShowInitialId = null }
        )
    }

    if (showForm) {
        Dialog(
            onDismissRequest = { showForm = false; editing = null; presetType = null },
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
                DocumentFormCard(
                    vehicleId = settings.activeVehicleId,
                    initialDoc = editing,
                    presetType = presetType,
                    onExternalLaunch = onExternalLaunch,
                    onSave = {
                        onSave(it)
                        showForm = false
                        editing = null
                        presetType = null
                    },
                    onDelete = { docToDelete ->
                        onDelete(docToDelete)
                        showForm = false
                        editing = null
                        presetType = null
                    },
                    onDismiss = {
                        showForm = false
                        editing = null
                        presetType = null
                    }
                )
            }
        }
    }

    val expiringCount = documents.count { d ->
        d.expiryDateMs?.let { Formatters.daysUntil(it) <= 30L } == true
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
                Column(modifier = Modifier.weight(1f)) {
                    Text("Document Vault", color = c.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (expiringCount > 0) "$expiringCount doc(s) expiring soon or expired"
                        else "${settings.bikeName} + shared DL",
                        color = if (expiringCount > 0) c.alert else c.textSecondary,
                        fontSize = 12.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = { onToggleGridView(!settings.docsGridView) },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.cardElevated)
                    ) {
                        Icon(
                            imageVector = if (settings.docsGridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                            contentDescription = if (settings.docsGridView) "Switch to list view" else "Switch to box view",
                            tint = c.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { onToggleLock(!settings.docsLockEnabled) },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (settings.docsLockEnabled) c.primarySoft else c.cardElevated)
                    ) {
                        Icon(
                            imageVector = if (settings.docsLockEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = "Toggle vault lock",
                            tint = if (settings.docsLockEnabled) c.primary else c.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Button(
                        onClick = { editing = null; presetType = null; showForm = true },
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

        // Essential Checklist strip (RC · DL · Insurance · PUC — PUC skipped for EVs)
        item {
            val essentials = if (isElectric) {
                listOf(DocumentType.RC, DocumentType.DL, DocumentType.INSURANCE)
            } else {
                listOf(DocumentType.RC, DocumentType.DL, DocumentType.INSURANCE, DocumentType.PUC)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                essentials.forEach { dt ->
                    val match = documents.firstOrNull { it.type == dt }
                    val days = match?.expiryDateMs?.let { Formatters.daysUntil(it) }
                    val (bg, fg, mark) = when {
                        match == null -> Triple(c.card, c.textMuted, "+")
                        days != null && days < 0L -> Triple(c.alertSoft, c.alert, "!")
                        days != null && days <= 30L -> Triple(c.primarySoft, c.primary, "•")
                        else -> Triple(c.goodSoft, c.good, "✓")
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .border(1.dp, if (match == null) c.cardBorder else fg.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                            .clickable {
                                if (match == null) {
                                    editing = null
                                    presetType = dt
                                    showForm = true
                                } else {
                                    quickShowInitialId = match.id
                                    showQuickShow = true
                                }
                            }
                            .padding(vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$mark ${if (dt == DocumentType.INSURANCE) "Ins" else dt.label}",
                            color = fg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Insurance & PUC Renewal Card (with 7-day snooze & partner quote links)
        item {
            var snoozeTick by remember { mutableIntStateOf(0) }
            val insDoc = documents.firstOrNull { it.type == DocumentType.INSURANCE }
            val pucDoc = if (isElectric) null else documents.firstOrNull { it.type == DocumentType.PUC }
            val insDays = insDoc?.expiryDateMs?.let { Formatters.daysUntil(it) }
            val pucDays = pucDoc?.expiryDateMs?.let { Formatters.daysUntil(it) }

            data class RenewalPrompt(
                val key: String,
                val title: String,
                val badge: String,
                val body: String,
                val accentIsAlert: Boolean,
                val accentIsWarn: Boolean,
                val primaryLabel: String,
                val secondaryLabel: String,
                val onPrimary: () -> Unit,
                val onSecondary: () -> Unit
            )

            val prompt: RenewalPrompt? = remember(insDoc, pucDoc, insDays, pucDays, snoozeTick, vehicleType, settings.activeVehicleId) {
                val insExpiredKey = "ins_exp_${settings.activeVehicleId}"
                val insSoonKey = "ins_soon_${settings.activeVehicleId}"
                val insMissKey = "ins_miss_${settings.activeVehicleId}"
                val pucKey = "puc_${settings.activeVehicleId}"
                when {
                    insDoc != null && insDays != null && insDays < 0L -> RenewalPrompt(
                        key = insExpiredKey,
                        title = "Insurance Expired!",
                        badge = "EXPIRED ${-insDays}D AGO",
                        body = "Riding without valid cover risks fines & zero claim protection. Compare instant renewal.",
                        accentIsAlert = true,
                        accentIsWarn = false,
                        primaryLabel = "Renew Now",
                        secondaryLabel = "Update Doc",
                        onPrimary = {
                            onExternalLaunch()
                            StoreCatalog.openUrl(context, StoreCatalog.insuranceUrlFor(vehicleType))
                        },
                        onSecondary = {
                            editing = insDoc
                            presetType = null
                            showForm = true
                        }
                    )
                    insDoc != null && insDays != null && insDays <= 30L && !StoreCatalog.isRenewalSnoozed(context, insSoonKey) -> RenewalPrompt(
                        key = insSoonKey,
                        title = "Insurance Renewal Due",
                        badge = if (insDays == 0L) "EXPIRES TODAY" else "EXPIRES IN ${insDays}D",
                        body = "Renew before expiry to avoid a ₹2,000 challan & keep your No-Claim Bonus.",
                        accentIsAlert = false,
                        accentIsWarn = true,
                        primaryLabel = "Compare Quotes",
                        secondaryLabel = "Remind 7d",
                        onPrimary = {
                            onExternalLaunch()
                            StoreCatalog.openUrl(context, StoreCatalog.insuranceUrlFor(vehicleType))
                        },
                        onSecondary = {
                            StoreCatalog.snoozeRenewalDays(context, insSoonKey, 7)
                            snoozeTick++
                            onRenewalSnoozed()
                            Toast.makeText(context, "Snoozed for 7 days", Toast.LENGTH_SHORT).show()
                        }
                    )
                    insDoc == null && !StoreCatalog.isRenewalSnoozed(context, insMissKey) -> RenewalPrompt(
                        key = insMissKey,
                        title = "Add or Compare Insurance",
                        badge = "MISSING",
                        body = "Store your policy PDF for Quick Show, or compare zero-dep & 3rd-party quotes.",
                        accentIsAlert = false,
                        accentIsWarn = false,
                        primaryLabel = "Compare Plans",
                        secondaryLabel = "+ Add PDF",
                        onPrimary = {
                            onExternalLaunch()
                            StoreCatalog.openUrl(context, StoreCatalog.insuranceUrlFor(vehicleType))
                        },
                        onSecondary = {
                            editing = null
                            presetType = DocumentType.INSURANCE
                            showForm = true
                        }
                    )
                    pucDoc != null && pucDays != null && pucDays <= 30L && !StoreCatalog.isRenewalSnoozed(context, pucKey) -> RenewalPrompt(
                        key = pucKey,
                        title = if (pucDays < 0L) "PUC Certificate Expired!" else "PUC Certificate Due Soon",
                        badge = if (pucDays < 0L) "PUC • ${-pucDays}D LATE" else "PUC • ${pucDays}D LEFT",
                        body = "Get your emission check done nearby to avoid a traffic challan.",
                        accentIsAlert = pucDays < 0L,
                        accentIsWarn = pucDays >= 0L,
                        primaryLabel = "Nearby PUC",
                        secondaryLabel = "Remind 7d",
                        onPrimary = {
                            onExternalLaunch()
                            MapHelper.openNearbySearch(context, "puc center near me", null)
                        },
                        onSecondary = {
                            StoreCatalog.snoozeRenewalDays(context, pucKey, 7)
                            snoozeTick++
                            onRenewalSnoozed()
                            Toast.makeText(context, "Snoozed for 7 days", Toast.LENGTH_SHORT).show()
                        }
                    )
                    else -> null
                }
            }

            if (prompt != null) {
                val accent = when {
                    prompt.accentIsAlert -> c.alert
                    prompt.accentIsWarn -> c.primary
                    else -> c.secondary
                }
                val badgeBg = when {
                    prompt.accentIsAlert -> c.alertSoft
                    prompt.accentIsWarn -> c.primarySoft
                    else -> c.secondarySoft
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.card)
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = prompt.title,
                            color = c.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(badgeBg)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = prompt.badge,
                                color = accent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = prompt.body,
                        color = c.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = prompt.onPrimary,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = if (prompt.accentIsAlert) Color.White else c.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(prompt.primaryLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = prompt.onSecondary,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(prompt.secondaryLabel, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Quick-Show Traffic-Check banner (when docs exist)
        if (documents.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.secondarySoft)
                        .border(1.dp, c.secondary.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .clickable { showQuickShow = true }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, tint = c.secondary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Traffic-Check Quick Show", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Max-brightness swipeable RC → DL → Insurance → PUC", color = c.textSecondary, fontSize = 11.sp)
                    }
                    Text("OPEN", color = c.secondary, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        // Quick-add doc type chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DocumentType.entries.forEach { dt ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.cardElevated)
                            .border(1.dp, c.cardBorder, RoundedCornerShape(999.dp))
                            .clickable {
                                editing = null
                                presetType = dt
                                showForm = true
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text("+ ${dt.label}", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (documents.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.card)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Badge, contentDescription = null, tint = c.primary, modifier = Modifier.size(36.dp))
                    Text("Keep key docs one tap away", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Store your RC, DL, Insurance, PUC, Warranty & Purchase Invoices as PDFs or photos — with OCR expiry scan & backup included.",
                        color = c.textSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (settings.docsGridView) {
            items(documents.chunked(2), key = { row -> row.joinToString("_") { it.id.toString() } }) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { doc ->
                        val daysLeft = doc.expiryDateMs?.let { Formatters.daysUntil(it) }
                        val expYear = doc.expiryDateMs?.let {
                            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().year
                        }
                        val (statusText, statusColor) = when {
                            daysLeft == null -> "Stored" to c.textMuted
                            daysLeft < 0L -> "Expired" to c.alert
                            daysLeft == 0L -> "Today" to c.alert
                            daysLeft <= 30L -> "${daysLeft}d" to c.primary
                            daysLeft > 365L && expYear != null -> expYear.toString() to c.good
                            else -> "Valid" to c.good
                        }
                        val subtitle = when {
                            doc.docNumber.isNotBlank() -> doc.docNumber
                            doc.isShared -> "All Vehicles"
                            doc.notes.isNotBlank() -> doc.notes
                            doc.filePath.isNotBlank() -> doc.type.label
                            else -> "No file attached"
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(c.card)
                                .border(1.dp, c.cardBorder, RoundedCornerShape(16.dp))
                                .clickable {
                                    if (doc.filePath.isNotBlank()) {
                                        onExternalLaunch()
                                        if (!DocumentStore.openDocument(context, doc.filePath)) {
                                            Toast.makeText(context, "Document file not found", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        editing = doc
                                        presetType = null
                                        showForm = true
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = doc.title,
                                    color = c.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                                )
                                Text(
                                    text = statusText,
                                    color = statusColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = subtitle,
                                color = c.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Edit",
                                    color = c.secondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        editing = doc
                                        presetType = null
                                        showForm = true
                                    }
                                )
                                if (doc.filePath.isNotBlank()) {
                                    Text(
                                        text = " · ",
                                        color = c.textMuted,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Share",
                                        color = c.secondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            onExternalLaunch()
                                            if (!DocumentStore.shareDocument(context, doc.title, doc.filePath)) {
                                                Toast.makeText(context, "Unable to share file", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        } else {
            items(documents, key = { it.id }) { doc ->
            val daysLeft = doc.expiryDateMs?.let { Formatters.daysUntil(it) }
            val (badgeText, badgeBg, badgeColor) = when {
                daysLeft == null -> Triple("STORED", c.cardElevated, c.textMuted)
                daysLeft < 0L -> Triple("EXPIRED", c.alertSoft, c.alert)
                daysLeft == 0L -> Triple("TODAY", c.alertSoft, c.alert)
                daysLeft <= 30L -> Triple("${daysLeft}d LEFT", c.primarySoft, c.primary)
                else -> Triple("VALID", c.goodSoft, c.good)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.card)
                    .border(1.dp, c.cardBorder, RoundedCornerShape(18.dp))
                    .clickable {
                        if (doc.filePath.isNotBlank()) {
                            onExternalLaunch()
                            if (!DocumentStore.openDocument(context, doc.filePath)) {
                                Toast.makeText(context, "Document file not found", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            editing = doc
                            presetType = null
                            showForm = true
                        }
                    }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.secondarySoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Description, contentDescription = null, tint = c.secondary, modifier = Modifier.size(19.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(doc.title, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(badgeBg)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(badgeText, color = badgeColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            text = buildString {
                                append(doc.type.label)
                                if (doc.isShared) append(" • All Vehicles")
                                if (doc.docNumber.isNotBlank()) append(" • ${doc.docNumber}")
                            },
                            color = c.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = { onDelete(doc) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = c.textMuted, modifier = Modifier.size(20.dp))
                    }
                }

                if (doc.expiryDateMs != null || doc.notes.isNotBlank()) {
                    Text(
                        text = listOfNotNull(
                            doc.expiryDateMs?.let {
                                val expStr = Formatters.dateFull(it)
                                if (daysLeft != null && daysLeft < 0) "Expired $expStr" else "Valid till $expStr"
                            },
                            doc.notes.takeIf { it.isNotBlank() }
                        ).joinToString(" • "),
                        color = if (daysLeft != null && daysLeft <= 30L) badgeColor else c.textMuted,
                        fontSize = 11.sp,
                        fontWeight = if (daysLeft != null && daysLeft <= 30L) FontWeight.SemiBold else FontWeight.Normal
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.primarySoft)
                            .clickable {
                                editing = doc
                                presetType = null
                                showForm = true
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = c.primary, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Edit", color = c.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    if (doc.filePath.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.cardElevated)
                                .clickable {
                                    onExternalLaunch()
                                    if (!DocumentStore.shareDocument(context, doc.title, doc.filePath)) {
                                        Toast.makeText(context, "Unable to share file", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = c.secondary, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Share", color = c.secondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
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

@Composable
private fun DocumentFormCard(
    vehicleId: Long,
    initialDoc: VehicleDocument?,
    presetType: DocumentType?,
    onExternalLaunch: () -> Unit = {},
    onSave: (VehicleDocument) -> Unit,
    onDelete: (VehicleDocument) -> Unit = {},
    onDismiss: () -> Unit
) {
    val c = MotoFuelColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val startType = initialDoc?.type ?: presetType ?: DocumentType.RC

    var type by remember(initialDoc, presetType) { mutableStateOf(startType) }
    var title by remember(initialDoc, presetType) { mutableStateOf(initialDoc?.title ?: startType.label) }
    var docNumber by remember(initialDoc) { mutableStateOf(initialDoc?.docNumber ?: "") }
    var isShared by remember(initialDoc, presetType) { mutableStateOf(initialDoc?.isShared ?: startType.defaultShared) }
    var expiryMs by remember(initialDoc) { mutableStateOf(initialDoc?.expiryDateMs) }
    var filePath by remember(initialDoc) { mutableStateOf(initialDoc?.filePath ?: "") }
    var notes by remember(initialDoc) { mutableStateOf(initialDoc?.notes ?: "") }
    var isScanning by remember { mutableStateOf(false) }
    var scanMsg by remember { mutableStateOf<String?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun scanFile(path: String) {
        if (path.isBlank()) return
        scope.launch {
            isScanning = true
            scanMsg = "Scanning document..."
            val parsed = DocumentStore.scanDocument(path, type)
            val found = mutableListOf<String>()
            if (!parsed.docNumber.isNullOrBlank()) {
                docNumber = parsed.docNumber
                found.add("number")
            }
            if (parsed.expiryDateMs != null) {
                expiryMs = parsed.expiryDateMs
                found.add("expiry date")
            }
            isScanning = false
            scanMsg = if (found.isNotEmpty()) {
                "Auto-filled: ${found.joinToString(", ")} (please verify)"
            } else {
                "Attached! Couldn't auto-detect expiry — set manually if needed."
            }
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = DocumentStore.importFromUri(context, uri)
            if (saved != null) {
                filePath = saved
                scanFile(saved)
            } else {
                Toast.makeText(context, "Could not attach file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val file = pendingCameraFile
        if (ok && file != null && file.exists()) {
            filePath = file.absolutePath
            scanFile(file.absolutePath)
        } else {
            file?.delete()
        }
        pendingCameraFile = null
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

    fun pickExpiry() {
        val zone = ZoneId.systemDefault()
        val base = expiryMs?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            ?: LocalDate.now().plusYears(1)
        DatePickerDialog(
            context,
            { _, year, monthZero, day ->
                expiryMs = LocalDate.of(year, monthZero + 1, day)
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
                Icon(Icons.Rounded.Badge, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = if (initialDoc == null) "Add Document" else "Edit Document",
                color = c.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = c.textSecondary)
            }
        }

        // Document type chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DocumentType.entries.forEach { dt ->
                val selected = type == dt
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) c.primarySoft else c.cardElevated)
                        .border(1.dp, if (selected) c.primary else c.cardBorder, RoundedCornerShape(999.dp))
                        .clickable {
                            type = dt
                            if (initialDoc == null) {
                                title = dt.label
                                isShared = dt.defaultShared
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = dt.label,
                        color = if (selected) c.primary else c.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        // Camera + Gallery/PDF buttons
        if (filePath.isNotBlank()) {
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
                        CircularProgressIndicator(color = c.primary, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Rounded.Description, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = DocumentStore.fileDisplayName(filePath),
                        color = c.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                onExternalLaunch()
                                DocumentStore.openDocument(context, filePath)
                            }
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.card)
                            .clickable(enabled = !isScanning) { scanFile(filePath) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = c.secondary, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Scan", color = c.secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { filePath = ""; scanMsg = null }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = c.primary, modifier = Modifier.size(16.dp))
                    }
                }
                if (scanMsg != null) {
                    Text(
                        text = scanMsg!!,
                        color = if (scanMsg!!.startsWith("Auto-filled")) c.good else c.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            val (file, uri) = DocumentStore.createCameraOutput(context)
                            pendingCameraFile = file
                            onExternalLaunch()
                            cameraLauncher.launch(uri)
                        }.onFailure {
                            Toast.makeText(context, "Camera unavailable", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = c.primary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Camera", color = c.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        onExternalLaunch()
                        fileLauncher.launch(arrayOf("application/pdf", "image/*"))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = c.secondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PDF / Photo", color = c.secondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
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

        OutlinedTextField(
            value = docNumber,
            onValueChange = { docNumber = it },
            label = { Text("Doc / Policy / Reg Number (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        // Expiry Date Picker
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(c.cardElevated)
                .border(1.dp, c.cardBorder, RoundedCornerShape(12.dp))
                .clickable { pickExpiry() }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = c.secondary, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Expiry Date (optional)", color = c.textSecondary, fontSize = 12.sp)
            }
            Text(
                text = expiryMs?.let { Formatters.dateFull(it) } ?: "Tap to set",
                color = c.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (expiryMs != null) {
            TextButton(onClick = { expiryMs = null }, contentPadding = PaddingValues(0.dp)) {
                Text("Clear expiry date", color = c.textMuted, fontSize = 11.sp)
            }
        }

        // Shared across all vehicles toggle (ideal for DL!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.cardElevated)
                .clickable { isShared = !isShared }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Share across all vehicles", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("Keep on for Driving License (DL)", color = c.textSecondary, fontSize = 11.sp)
            }
            Switch(
                checked = isShared,
                onCheckedChange = { isShared = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = c.onPrimary,
                    checkedTrackColor = c.primary,
                    uncheckedThumbColor = c.textSecondary,
                    uncheckedTrackColor = c.cardBorder
                )
            )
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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (initialDoc != null) {
                IconButton(onClick = { onDelete(initialDoc) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = c.alert)
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.weight(0.4f)) {
                Text("Cancel", color = c.textSecondary, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = {
                    if (title.trim().isBlank()) {
                        errorMsg = "Enter a document title."
                    } else {
                        onSave(
                            VehicleDocument(
                                id = initialDoc?.id ?: 0L,
                                vehicleId = initialDoc?.vehicleId ?: vehicleId,
                                isShared = isShared,
                                type = type,
                                title = title.trim(),
                                docNumber = docNumber.trim(),
                                expiryDateMs = expiryMs,
                                filePath = filePath.trim(),
                                notes = notes.trim(),
                                updatedAtMs = System.currentTimeMillis()
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.6f).height(48.dp)
            ) {
                Text(if (initialDoc == null) "Save Doc" else "Update", fontWeight = FontWeight.Bold)
            }
        }
    }
}
