package com.motofuel.tracker

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.IconButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.sp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.motofuel.tracker.data.BackupPayload
import com.motofuel.tracker.data.DocumentStore
import com.motofuel.tracker.data.FuelRepository
import com.motofuel.tracker.data.InvoiceStore
import com.motofuel.tracker.data.ServicePdfExporter
import com.motofuel.tracker.data.StoreCatalog
import com.motofuel.tracker.data.UpdateCheckResult
import com.motofuel.tracker.data.UpdateChecker
import com.motofuel.tracker.data.ZipBackupManager
import com.motofuel.tracker.model.FuelEntry
import com.motofuel.tracker.model.MaintenanceCategory
import com.motofuel.tracker.model.MaintenanceEntry
import com.motofuel.tracker.model.Vehicle
import com.motofuel.tracker.notifications.AlertNotifier
import com.motofuel.tracker.ui.components.FillUpFormCard
import com.motofuel.tracker.ui.components.MapDirectionsCard
import com.motofuel.tracker.ui.components.OnboardingDialog
import com.motofuel.tracker.ui.screens.AppSettingsDialog
import com.motofuel.tracker.ui.screens.DashboardScreen
import com.motofuel.tracker.ui.screens.DocumentsScreen
import com.motofuel.tracker.ui.screens.HistoryScreen
import com.motofuel.tracker.ui.screens.MaintenanceScreen
import com.motofuel.tracker.ui.screens.SettingsScreen
import com.motofuel.tracker.ui.screens.ShopScreen
import com.motofuel.tracker.ui.screens.EarningsScreen
import com.motofuel.tracker.ui.screens.SmartSuggestionBanner
import com.motofuel.tracker.ui.theme.MotoFuelColors
import com.motofuel.tracker.ui.theme.MotoFuelTheme
import com.motofuel.tracker.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : FragmentActivity() {

    private lateinit var repository: FuelRepository
    private val incomingServiceDraft = MutableStateFlow<MaintenanceEntry?>(null)
    private val docsUnlockedFlow = MutableStateFlow(false)
    private var suppressNextAutoLock = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repository = FuelRepository.getInstance(this)
        AlertNotifier.ensureChannel(this)
        handleShareIntent(intent)

        val appVersion = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.8.0"
        }.getOrDefault("1.8.0")

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val snackbarHostState = remember { SnackbarHostState() }

            val vehicles by repository.vehicles.collectAsState()
            val activeVehicle by repository.activeVehicle.collectAsState()
            val entries by repository.entries.collectAsState()
            val maintenance by repository.maintenance.collectAsState()
            val documents by repository.documents.collectAsState()
            val earnings by repository.earnings.collectAsState()
            val settings by repository.settings.collectAsState()
            val stats by repository.stats.collectAsState()
            val hasSampleData by repository.hasSampleData.collectAsState()
            val sharedDraft by incomingServiceDraft.collectAsState()
            val docsUnlocked by docsUnlockedFlow.collectAsState()

            var pendingRestore by remember { mutableStateOf<BackupPayload?>(null) }
            var updateDialog by remember { mutableStateOf<UpdateCheckResult?>(null) }

            val notifPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    AlertNotifier.sendTestNotification(context, settings.bikeName)
                    Toast.makeText(context, "Notifications enabled!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Allow notifications in system settings for alerts", Toast.LENGTH_LONG).show()
                }
            }

            val backupZipLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/zip")
            ) { uri ->
                if (uri != null) {
                    runCatching {
                        val full = repository.exportBackupData()
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            ZipBackupManager.writeZipBackup(context, out, full.json, full.invoicePaths, full.documentPaths)
                        } ?: error("Unable to open output stream")
                    }.onSuccess {
                        repository.markBackupCompleted()
                        Toast.makeText(context, "Full ZIP backup saved!", Toast.LENGTH_SHORT).show()
                    }.onFailure {
                        Toast.makeText(context, "Backup failed: ${it.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }

            val restoreLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    ZipBackupManager.readBackup(context, uri)
                        .onSuccess { payload -> pendingRestore = payload }
                        .onFailure {
                            Toast.makeText(context, "Invalid backup file: ${it.message}", Toast.LENGTH_LONG).show()
                        }
                }
            }

            MotoFuelTheme(appTheme = settings.theme) {
                val c = MotoFuelColors.current
                var selectedTab by remember { mutableIntStateOf(0) }
                var logsSubTab by remember { mutableIntStateOf(0) } // 0 = Fill-Ups, 1 = Service, 2 = Earnings
                var openEarningsAdd by remember { mutableStateOf(false) }
                var dismissedSuggestionId by remember(activeVehicle.id) { mutableStateOf<String?>(null) }
                var renewalSnoozeTick by remember { mutableIntStateOf(0) }
                var showAddDialog by remember { mutableStateOf(false) }
                var showMapDialog by remember { mutableStateOf(false) }
                var showAppSettings by remember { mutableStateOf(false) }
                var editingEntry by remember { mutableStateOf<FuelEntry?>(null) }
                var showOnboarding by remember { mutableStateOf(!settings.onboardingDone) }

                val smartSuggestion = remember(stats, maintenance, documents, activeVehicle.id, activeVehicle.type, activeVehicle.defaultFuelType, renewalSnoozeTick) {
                    StoreCatalog.contextualSuggestion(
                        stats,
                        maintenance,
                        documents,
                        activeVehicle.type,
                        isElectric = activeVehicle.defaultFuelType.isElectric,
                        vehicleId = activeVehicle.id,
                        isSnoozed = { key -> StoreCatalog.isRenewalSnoozed(context, key) }
                    )
                }

                LaunchedEffect(sharedDraft) {
                    if (sharedDraft != null) {
                        selectedTab = 1
                        logsSubTab = 1
                    }
                }

                fun pinWidget(compact: Boolean) {
                    val requested = WidgetUpdater.requestPinWidget(context, compact)
                    if (!requested) {
                        Toast.makeText(context, "Long-press your home screen → Widgets → MotoFuel", Toast.LENGTH_LONG).show()
                    }
                }

                fun shareCsv() {
                    val csv = repository.exportCsv()
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_SUBJECT, "${settings.bikeName} Fuel Log")
                        putExtra(Intent.EXTRA_TEXT, csv)
                    }
                    startActivity(Intent.createChooser(shareIntent, "Export Fuel Log CSV"))
                }

                fun shareEarningsCsv() {
                    val csv = repository.exportEarningsCsv()
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_SUBJECT, "${settings.bikeName} Earnings Report")
                        putExtra(Intent.EXTRA_TEXT, csv)
                    }
                    startActivity(Intent.createChooser(shareIntent, "Export Earnings CSV"))
                }

                fun shareAppLink() {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Track your bike or car fuel spend (₹), mileage, range & service invoices with MotoFuel!\nDownload: ${UpdateChecker.RELEASES_PAGE_URL}"
                        )
                    }
                    startActivity(Intent.createChooser(shareIntent, "Share MotoFuel"))
                }

                fun checkForUpdates() {
                    Toast.makeText(context, "Checking GitHub releases...", Toast.LENGTH_SHORT).show()
                    scope.launch {
                        UpdateChecker.checkLatest(appVersion)
                            .onSuccess { result ->
                                if (result.hasUpdate) {
                                    updateDialog = result
                                } else {
                                    Toast.makeText(context, "You're on the latest version (v$appVersion)!", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .onFailure {
                                Toast.makeText(context, "Couldn't check updates right now", Toast.LENGTH_SHORT).show()
                            }
                    }
                }

                fun triggerTestAlert() {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !AlertNotifier.hasNotificationPermission(context)) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        AlertNotifier.sendTestNotification(context, settings.bikeName)
                        Toast.makeText(context, "Test alert sent!", Toast.LENGTH_SHORT).show()
                    }
                }

                if (updateDialog != null) {
                    val info = updateDialog!!
                    AlertDialog(
                        onDismissRequest = { updateDialog = null },
                        containerColor = c.card,
                        title = { Text("Update Available: v${info.latestVersion}", color = c.textPrimary, fontWeight = FontWeight.Bold) },
                        text = {
                            Text(
                                "You have v${info.currentVersion}. Open GitHub Releases to download v${info.latestVersion}?" +
                                    if (info.releaseNotes.isNotBlank()) "\n\n${info.releaseNotes}" else "",
                                color = c.textSecondary
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    updateDialog = null
                                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.releaseUrl)))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                            ) {
                                Text("Download", fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { updateDialog = null }) {
                                Text("Later", color = c.textSecondary)
                            }
                        }
                    )
                }

                if (pendingRestore != null) {
                    val payload = pendingRestore!!
                    val invCount = payload.maintenanceEntries.count { it.invoicePath.isNotBlank() }
                    AlertDialog(
                        onDismissRequest = { pendingRestore = null },
                        containerColor = c.card,
                        title = { Text("Restore Backup?", color = c.textPrimary, fontWeight = FontWeight.Bold) },
                        text = {
                            Text(
                                "Restore ${payload.vehicles.size} vehicle(s), ${payload.fuelEntries.size} fill-up(s), ${payload.maintenanceEntries.size} service log(s), ${payload.documents.size} document(s), and $invCount invoice file(s)?",
                                color = c.textSecondary
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    repository.restoreBackup(payload)
                                    pendingRestore = null
                                    Toast.makeText(context, "Backup restored!", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                            ) {
                                Text("Restore", fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingRestore = null }) {
                                Text("Cancel", color = c.textSecondary)
                            }
                        }
                    )
                }

                BackHandler(enabled = selectedTab != 0 && !showAppSettings && !showMapDialog && !showAddDialog) {
                    selectedTab = 0
                }

                Scaffold(
                    containerColor = c.bg,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    modifier = Modifier
                        .fillMaxSize()
                        .background(c.bg)
                        .safeDrawingPadding(),
                    floatingActionButton = {
                        if (selectedTab == 0) {
                            FloatingActionButton(
                                onClick = { showMapDialog = true },
                                containerColor = c.secondary,
                                contentColor = c.onPrimary
                            ) {
                                Icon(Icons.Rounded.Directions, contentDescription = "Map & Directions")
                            }
                        }
                    },
                    bottomBar = {
                        Box(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            NavigationBar(containerColor = c.card) {
                                val navColors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = c.primary,
                                    selectedTextColor = c.primary,
                                    indicatorColor = c.primarySoft,
                                    unselectedIconColor = c.textMuted,
                                    unselectedTextColor = c.textMuted
                                )
                                NavigationBarItem(
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    icon = { Icon(Icons.Rounded.Dashboard, contentDescription = "Home") },
                                    label = { Text("Home", fontWeight = FontWeight.SemiBold) },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = selectedTab == 2,
                                    onClick = {
                                        selectedTab = 2
                                        if (settings.docsLockEnabled && !docsUnlockedFlow.value) {
                                            authenticateForDocs()
                                        }
                                    },
                                    icon = { Icon(Icons.Rounded.Badge, contentDescription = "Documents") },
                                    label = { Text("Docs", fontWeight = FontWeight.SemiBold) },
                                    colors = navColors
                                )
                                // Spacer slot reserved for the bumped dark center + button
                                Box(modifier = Modifier.weight(1f))
                                NavigationBarItem(
                                    selected = selectedTab == 3,
                                    onClick = { selectedTab = 3 },
                                    icon = { Icon(Icons.Rounded.Tune, contentDescription = "Vehicle Settings") },
                                    label = { Text("Vehicle", fontWeight = FontWeight.SemiBold) },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = selectedTab == 4,
                                    onClick = { selectedTab = 4 },
                                    icon = { Icon(Icons.Rounded.ShoppingBag, contentDescription = "Shop") },
                                    label = { Text("Shop", fontWeight = FontWeight.SemiBold) },
                                    colors = navColors
                                )
                            }

                            // Raised dark center "+" button between Docs and Vehicle
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .offset(y = (-16).dp)
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .background(c.bg)
                                    .padding(4.dp)
                                    .shadow(8.dp, CircleShape)
                                    .clip(CircleShape)
                                    .background(Color(0xFF111827))
                                    .border(2.dp, c.primary, CircleShape)
                                    .clickable {
                                        editingEntry = null
                                        showAddDialog = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Log fill-up",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (selectedTab) {
                            0 -> DashboardScreen(
                                settings = settings,
                                stats = stats,
                                entries = entries,
                                vehicles = vehicles,
                                activeVehicleId = activeVehicle.id,
                                onSelectVehicle = { repository.selectVehicle(it) },
                                onQuickFill = {
                                    editingEntry = null
                                    showAddDialog = true
                                },
                                onEditEntry = {
                                    editingEntry = it
                                    showAddDialog = true
                                },
                                onUpdateOdometer = {
                                    repository.updateCurrentOdometer(it)
                                    Toast.makeText(context, "Odometer & widget updated", Toast.LENGTH_SHORT).show()
                                },
                                onLoadSample = {
                                    if (repository.loadSampleData()) {
                                        Toast.makeText(context, "Sample rides & service logs loaded!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "This vehicle has real logs — add a new vehicle to try sample data.", Toast.LENGTH_LONG).show()
                                    }
                                },
                                smartSuggestion = smartSuggestion?.takeIf { dismissedSuggestionId != it.id },
                                onBrowseShop = { selectedTab = 4 },
                                onOpenLogs = { sub ->
                                    logsSubTab = sub
                                    selectedTab = 1
                                },
                                onOpenSettings = { showAppSettings = true },
                                onDismissSuggestion = { smartSuggestion?.let { dismissedSuggestionId = it.id } },
                                registrationNumber = activeVehicle.registrationNumber,
                                defaultFuelType = activeVehicle.defaultFuelType,
                                maintenanceCount = maintenance.size,
                                gigModeEnabled = activeVehicle.isCommercial,
                                earnings = earnings,
                                maintReservePerKm = activeVehicle.maintReservePerKm,
                                onLogEarnings = {
                                    logsSubTab = 2
                                    openEarningsAdd = true
                                    selectedTab = 1
                                },
                                onOpenEarnings = {
                                    logsSubTab = 2
                                    selectedTab = 1
                                }
                            )
                            1 -> Column(modifier = Modifier.fillMaxSize()) {
                                val effectiveLogsTab = if (logsSubTab == 2 && !activeVehicle.isCommercial) 0 else logsSubTab
                                // Clubbed History + Service (+ Earnings when Gig Mode is enabled)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    IconButton(
                                        onClick = { selectedTab = 0 },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Back to Home",
                                            tint = c.textPrimary
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(c.card)
                                            .padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val logTabs = buildList {
                                            add(0 to "Fill-Ups (${entries.size})")
                                            add(1 to "Service (${maintenance.size})")
                                            if (activeVehicle.isCommercial) {
                                                add(2 to "Earnings (${earnings.size})")
                                            }
                                        }
                                        logTabs.forEach { (idx, label) ->
                                            val active = effectiveLogsTab == idx
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .background(if (active) c.primary else c.card)
                                                    .clickable { logsSubTab = idx }
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = label,
                                                    color = if (active) c.onPrimary else c.textSecondary,
                                                    fontSize = if (logTabs.size == 3) 11.sp else 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                                if (effectiveLogsTab == 1 && smartSuggestion != null && dismissedSuggestionId != smartSuggestion.id) {
                                    SmartSuggestionBanner(
                                        suggestion = smartSuggestion,
                                        onBrowseShop = { selectedTab = 4 },
                                        onDismiss = { dismissedSuggestionId = smartSuggestion.id },
                                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
                                    )
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    when (effectiveLogsTab) {
                                        0 -> HistoryScreen(
                                            settings = settings,
                                            stats = stats,
                                            entries = entries,
                                            onEditEntry = {
                                                editingEntry = it
                                                showAddDialog = true
                                            },
                                            onDeleteEntry = { deleted ->
                                                repository.deleteEntry(deleted.id)
                                                scope.launch {
                                                    snackbarHostState.currentSnackbarData?.dismiss()
                                                    val res = snackbarHostState.showSnackbar(
                                                        message = "Fill-up deleted",
                                                        actionLabel = "UNDO",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (res == SnackbarResult.ActionPerformed) {
                                                        repository.restoreDeletedEntry(deleted)
                                                    }
                                                }
                                            },
                                            onExportCsv = { shareCsv() }
                                        )
                                        1 -> MaintenanceScreen(
                                            settings = settings,
                                            stats = stats,
                                            items = maintenance,
                                            incomingDraft = sharedDraft,
                                            vehicleType = activeVehicle.type,
                                            isElectric = activeVehicle.defaultFuelType.isElectric,
                                            onConsumeDraft = { incomingServiceDraft.value = null },
                                            onExportPdf = {
                                                val ok = ServicePdfExporter.exportAndShare(context, activeVehicle, stats, maintenance)
                                                if (!ok) Toast.makeText(context, "Could not generate PDF", Toast.LENGTH_SHORT).show()
                                            },
                                            onSave = { saved ->
                                                val prevPath = maintenance.firstOrNull { it.id == saved.id }?.invoicePath.orEmpty()
                                                repository.saveMaintenance(saved)
                                                if (prevPath.isNotBlank() && prevPath != saved.invoicePath && !repository.isInvoicePathUsed(prevPath)) {
                                                    InvoiceStore.deleteFileIfUnused(prevPath)
                                                }
                                                Toast.makeText(context, "Service record saved!", Toast.LENGTH_SHORT).show()
                                            },
                                            onDelete = { deleted ->
                                                repository.deleteMaintenance(deleted.id)
                                                scope.launch {
                                                    snackbarHostState.currentSnackbarData?.dismiss()
                                                    val res = snackbarHostState.showSnackbar(
                                                        message = "Service record deleted",
                                                        actionLabel = "UNDO",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (res == SnackbarResult.ActionPerformed) {
                                                        repository.restoreDeletedMaintenance(deleted)
                                                    } else {
                                                        if (!repository.isInvoicePathUsed(deleted.invoicePath)) {
                                                            InvoiceStore.deleteFileIfUnused(deleted.invoicePath)
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                        2 -> EarningsScreen(
                                            settings = settings,
                                            stats = stats,
                                            items = earnings,
                                            maintReservePerKm = activeVehicle.maintReservePerKm,
                                            vehicleId = activeVehicle.id,
                                            openAddImmediately = openEarningsAdd,
                                            onConsumeOpenAdd = { openEarningsAdd = false },
                                            onSave = {
                                                repository.saveEarnings(it)
                                                Toast.makeText(context, "Earnings saved!", Toast.LENGTH_SHORT).show()
                                            },
                                            onDelete = { deleted ->
                                                repository.deleteEarnings(deleted.id)
                                                scope.launch {
                                                    snackbarHostState.currentSnackbarData?.dismiss()
                                                    val res = snackbarHostState.showSnackbar(
                                                        message = "Earnings log deleted",
                                                        actionLabel = "UNDO",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (res == SnackbarResult.ActionPerformed) {
                                                        repository.restoreDeletedEarnings(deleted)
                                                    }
                                                }
                                            },
                                            onExportCsv = { shareEarningsCsv() }
                                        )
                                    }
                                }
                            }
                            2 -> DocumentsScreen(
                                settings = settings,
                                documents = documents,
                                isUnlocked = docsUnlocked,
                                isElectric = activeVehicle.defaultFuelType.isElectric,
                                vehicleType = activeVehicle.type,
                                onRequestUnlock = { authenticateForDocs() },
                                onToggleLock = { enable ->
                                    if (enable) {
                                        val bm = BiometricManager.from(this@MainActivity)
                                        val canAuth = bm.canAuthenticate(
                                            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                                                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                                                BiometricManager.Authenticators.DEVICE_CREDENTIAL
                                        )
                                        if (canAuth == BiometricManager.BIOMETRIC_SUCCESS) {
                                            repository.updateSettings(settings.copy(docsLockEnabled = true))
                                            docsUnlockedFlow.value = true
                                            Toast.makeText(context, "Vault lock enabled!", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Set a screen lock (PIN/Fingerprint) on your phone first", Toast.LENGTH_LONG).show()
                                        }
                                    } else {
                                        repository.updateSettings(settings.copy(docsLockEnabled = false))
                                        docsUnlockedFlow.value = true
                                        Toast.makeText(context, "Vault lock disabled", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onToggleGridView = { grid ->
                                    repository.updateSettings(settings.copy(docsGridView = grid))
                                },
                                onExternalLaunch = {
                                    suppressNextAutoLock = true
                                },
                                onSave = { saved ->
                                    val prevPath = documents.firstOrNull { it.id == saved.id }?.filePath.orEmpty()
                                    repository.saveDocument(saved)
                                    if (prevPath.isNotBlank() && prevPath != saved.filePath && !repository.isDocumentPathUsed(prevPath)) {
                                        DocumentStore.deleteFile(prevPath)
                                    }
                                    Toast.makeText(context, "Document saved!", Toast.LENGTH_SHORT).show()
                                },
                                onDelete = { deleted ->
                                    repository.deleteDocument(deleted.id)
                                    scope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val res = snackbarHostState.showSnackbar(
                                            message = "Document deleted",
                                            actionLabel = "UNDO",
                                            duration = SnackbarDuration.Short
                                        )
                                        if (res == SnackbarResult.ActionPerformed) {
                                            repository.restoreDeletedDocument(deleted)
                                        } else if (!repository.isDocumentPathUsed(deleted.filePath)) {
                                            DocumentStore.deleteFile(deleted.filePath)
                                        }
                                    }
                                },
                                onRenewalSnoozed = { renewalSnoozeTick++ }
                            )
                            3 -> SettingsScreen(
                                settings = settings,
                                vehicles = vehicles,
                                onSelectVehicle = { repository.selectVehicle(it) },
                                onAddVehicle = { name, type, fuel ->
                                    val defaultCap = when {
                                        fuel == com.motofuel.tracker.model.FuelType.EV && type == com.motofuel.tracker.model.VehicleType.CAR -> 40.0
                                        fuel == com.motofuel.tracker.model.FuelType.EV && type == com.motofuel.tracker.model.VehicleType.SCOOTER -> 3.5
                                        fuel == com.motofuel.tracker.model.FuelType.EV -> 4.0
                                        fuel == com.motofuel.tracker.model.FuelType.CNG -> 12.0
                                        else -> type.defaultTankL
                                    }
                                    repository.addVehicle(
                                        Vehicle(
                                            name = name,
                                            type = type,
                                            defaultFuelType = fuel,
                                            tankCapacityL = defaultCap,
                                            serviceIntervalKm = type.defaultIntervalKm,
                                            lowFuelWarningKm = if (type == com.motofuel.tracker.model.VehicleType.CAR) 100.0 else 50.0
                                        )
                                    )
                                    Toast.makeText(context, "Added \"$name\" (${type.label} • ${fuel.label})!", Toast.LENGTH_SHORT).show()
                                },
                                onDeleteVehicle = { id ->
                                    if (repository.deleteVehicle(id)) {
                                        Toast.makeText(context, "Vehicle removed", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onSaveSettings = { repository.updateSettings(it) },
                                onSaveVehicleDetails = { updated, reg, days, vType, vFuel ->
                                    repository.updateVehicleAndSettings(updated, reg, days, vType, vFuel)
                                },
                                onMarkServicedNow = {
                                    repository.markServicedNow()
                                    Toast.makeText(context, "Service odometer reset to current!", Toast.LENGTH_SHORT).show()
                                },
                                onToggleCommercial = { enabled, reserve ->
                                    repository.updateCommercialMode(enabled, reserve)
                                    Toast.makeText(
                                        context,
                                        if (enabled) "Gig / Cab Profit Mode enabled!" else "Gig / Cab Profit Mode disabled",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                hasSampleData = hasSampleData,
                                onLoadSample = {
                                    if (repository.loadSampleData()) {
                                        Toast.makeText(context, "Sample rides & service logs loaded!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Real logs are protected — add a new empty vehicle to load sample data.", Toast.LENGTH_LONG).show()
                                    }
                                },
                                onClearSample = {
                                    val count = repository.clearSampleData()
                                    Toast.makeText(
                                        context,
                                        if (count > 0) "Cleared $count sample entries — real data safe!" else "No sample data on this vehicle",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                            4 -> ShopScreen(
                                activeVehicleName = activeVehicle.name,
                                activeVehicleType = activeVehicle.type,
                                isElectric = activeVehicle.defaultFuelType.isElectric,
                                smartSuggestion = smartSuggestion
                            )
                        }
                    }
                }

                if (showAppSettings) {
                    AppSettingsDialog(
                        settings = settings,
                        appVersionName = appVersion,
                        onSelectTheme = { repository.updateSettings(settings.copy(theme = it)) },
                        onChangeWidgetOpacity = { repository.updateSettings(settings.copy(widgetOpacityPercent = it)) },
                        onToggleNotifications = { enabled ->
                            repository.updateSettings(settings.copy(notificationsEnabled = enabled))
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !AlertNotifier.hasNotificationPermission(context)) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onSendTestAlert = { triggerTestAlert() },
                        onBackupZip = {
                            backupZipLauncher.launch("motofuel-backup-${LocalDate.now()}.zip")
                        },
                        onRestoreBackup = {
                            restoreLauncher.launch(arrayOf("application/zip", "application/json", "application/octet-stream", "*/*"))
                        },
                        onCheckUpdates = { checkForUpdates() },
                        onShareApp = { shareAppLink() },
                        onReplayIntro = { showOnboarding = true },
                        onPinDashboardWidget = { pinWidget(compact = false) },
                        onPinCompactWidget = { pinWidget(compact = true) },
                        defaultFuelType = activeVehicle.defaultFuelType,
                        onDismiss = { showAppSettings = false }
                    )
                }

                if (showOnboarding) {
                    OnboardingDialog(
                        showSampleButton = entries.isEmpty(),
                        onFinish = {
                            showOnboarding = false
                            if (!settings.onboardingDone) {
                                repository.updateSettings(settings.copy(onboardingDone = true))
                            }
                        },
                        onTrySample = {
                            showOnboarding = false
                            repository.updateSettings(settings.copy(onboardingDone = true))
                            if (repository.loadSampleData()) {
                                Toast.makeText(context, "Sample rides & service logs loaded!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Real logs kept safe — add a new vehicle to try sample data.", Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                }

                if (showMapDialog) {
                    Dialog(
                        onDismissRequest = { showMapDialog = false },
                        properties = DialogProperties(
                            usePlatformDefaultWidth = false,
                            decorFitsSystemWindows = false
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.6f))
                                .safeDrawingPadding()
                                .imePadding()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            MapDirectionsCard(
                                stats = stats,
                                currencySymbol = settings.currencySymbol,
                                theme = settings.theme,
                                defaultFuelType = activeVehicle.defaultFuelType,
                                onDismiss = { showMapDialog = false },
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            )
                        }
                    }
                }

                if (showAddDialog) {
                    Dialog(
                        onDismissRequest = {
                            showAddDialog = false
                            editingEntry = null
                        },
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
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    showAddDialog = false
                                    editingEntry = null
                                }
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            FillUpFormCard(
                                title = if (editingEntry == null) {
                                    if (activeVehicle.defaultFuelType.isElectric) "Log Charge" else "Log Fill-Up"
                                } else {
                                    if (activeVehicle.defaultFuelType.isElectric) "Edit Charge" else "Edit Fill-Up"
                                },
                                currencySymbol = settings.currencySymbol,
                                existingEntries = entries,
                                initialEntry = editingEntry,
                                suggestedOdometerKm = stats.currentOdometerKm,
                                vehicleId = activeVehicle.id,
                                vehicleType = activeVehicle.type,
                                defaultFuelType = activeVehicle.defaultFuelType,
                                onSave = { entry ->
                                    repository.saveEntry(entry)
                                    showAddDialog = false
                                    editingEntry = null
                                    Toast.makeText(context, "Saved & widget updated!", Toast.LENGTH_SHORT).show()
                                },
                                onDismiss = {
                                    showAddDialog = false
                                    editingEntry = null
                                },
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {}
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    @Suppress("DEPRECATION")
    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val parsed = InvoiceStore.parseSharedText(sharedText)

        val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        val storedPath = streamUri?.let { InvoiceStore.importFromUri(this, it) }.orEmpty()

        if (storedPath.isNotBlank() || sharedText.isNotBlank()) {
            incomingServiceDraft.value = MaintenanceEntry(
                vehicleId = repository.activeVehicle.value.id,
                title = parsed.dealerHint?.let { "$it Service" } ?: "General Service",
                category = MaintenanceCategory.SERVICE,
                cost = parsed.cost ?: 0.0,
                odometerKm = parsed.odometerKm ?: 0.0,
                invoiceNumber = parsed.invoiceNumber.orEmpty(),
                dealerName = parsed.dealerHint.orEmpty(),
                invoicePath = storedPath,
                notes = if (parsed.cost == null && sharedText.isNotBlank()) sharedText.take(120) else ""
            )
            intent.action = Intent.ACTION_MAIN
        }
    }

    private fun authenticateForDocs() {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val bm = BiometricManager.from(this)
        if (bm.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            // Gracefully unlock if device has no PIN/biometric configured
            docsUnlockedFlow.value = true
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    docsUnlockedFlow.value = true
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) {
                        Toast.makeText(this@MainActivity, errString, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Document Vault")
            .setSubtitle("Verify to access RC, DL, Insurance & PUC")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }

    override fun onPause() {
        super.onPause()
        if (suppressNextAutoLock) {
            suppressNextAutoLock = false
            return
        }
        if (repository.settings.value.docsLockEnabled) {
            docsUnlockedFlow.value = false
        }
    }

    override fun onResume() {
        super.onResume()
        repository.refresh(updateWidgets = false)
    }
}
