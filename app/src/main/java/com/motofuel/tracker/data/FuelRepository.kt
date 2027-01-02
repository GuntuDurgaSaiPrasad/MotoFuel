package com.motofuel.tracker.data

import android.content.Context
import com.motofuel.tracker.model.BikeSettings
import com.motofuel.tracker.model.EarningsEntry
import com.motofuel.tracker.model.FuelEntry
import com.motofuel.tracker.model.FuelStats
import com.motofuel.tracker.model.FuelType
import com.motofuel.tracker.model.MaintenanceCategory
import com.motofuel.tracker.model.MaintenanceEntry
import com.motofuel.tracker.model.Vehicle
import com.motofuel.tracker.model.VehicleDocument
import com.motofuel.tracker.model.VehicleType
import com.motofuel.tracker.notifications.AlertNotifier
import com.motofuel.tracker.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max

data class FullBackupData(
    val json: String,
    val invoicePaths: List<String>,
    val documentPaths: List<String>
)

class FuelRepository private constructor(private val appContext: Context) {

    private val db = FuelDatabase(appContext)
    private val settingsStore = SettingsStore(appContext)
    private val samplePrefs = appContext.getSharedPreferences("motofuel_sample_tracker", Context.MODE_PRIVATE)

    private val _vehicles = MutableStateFlow<List<Vehicle>>(emptyList())
    val vehicles: StateFlow<List<Vehicle>> = _vehicles.asStateFlow()

    private val _activeVehicle = MutableStateFlow(Vehicle(id = 1L))
    val activeVehicle: StateFlow<Vehicle> = _activeVehicle.asStateFlow()

    private val _entries = MutableStateFlow<List<FuelEntry>>(emptyList())
    val entries: StateFlow<List<FuelEntry>> = _entries.asStateFlow()

    private val _maintenance = MutableStateFlow<List<MaintenanceEntry>>(emptyList())
    val maintenance: StateFlow<List<MaintenanceEntry>> = _maintenance.asStateFlow()

    private val _documents = MutableStateFlow<List<VehicleDocument>>(emptyList())
    val documents: StateFlow<List<VehicleDocument>> = _documents.asStateFlow()

    private val _earnings = MutableStateFlow<List<EarningsEntry>>(emptyList())
    val earnings: StateFlow<List<EarningsEntry>> = _earnings.asStateFlow()

    private val _settings = MutableStateFlow(BikeSettings())
    val settings: StateFlow<BikeSettings> = _settings.asStateFlow()

    private val _stats = MutableStateFlow(FuelCalculator.compute(emptyList(), BikeSettings()))
    val stats: StateFlow<FuelStats> = _stats.asStateFlow()

    private val _hasSampleData = MutableStateFlow(false)
    val hasSampleData: StateFlow<Boolean> = _hasSampleData.asStateFlow()

    init {
        ensureDefaultVehicle()
        refresh()
        AlertNotifier.scheduleDailyCheck(appContext)
    }

    private fun ensureDefaultVehicle() {
        val list = db.getAllVehicles()
        if (list.isEmpty()) {
            val s = settingsStore.load()
            val v1 = Vehicle(
                id = 1L,
                name = s.bikeName,
                type = VehicleType.BIKE,
                defaultFuelType = FuelType.PETROL,
                tankCapacityL = s.tankCapacityL,
                lowFuelWarningKm = s.lowFuelWarningKm,
                currentOdometerKm = s.currentOdometerKm,
                serviceIntervalKm = s.serviceIntervalKm,
                lastServiceOdometerKm = s.lastServiceOdometerKm
            )
            db.insertVehicle(v1)
        }
    }

    private fun mergeSettingsWithVehicle(base: BikeSettings, v: Vehicle): BikeSettings = base.copy(
        bikeName = v.name,
        currencySymbol = "₹",
        tankCapacityL = v.tankCapacityL,
        lowFuelWarningKm = v.lowFuelWarningKm,
        currentOdometerKm = v.currentOdometerKm,
        serviceIntervalKm = v.serviceIntervalKm,
        lastServiceOdometerKm = v.lastServiceOdometerKm,
        activeVehicleId = v.id,
        serviceIntervalDays = v.serviceIntervalDays,
        lastServiceDateMs = v.lastServiceDateMs
    )

    @Synchronized
    fun refresh(updateWidgets: Boolean = false, checkAlerts: Boolean = false) {
        ensureDefaultVehicle()
        val allVehicles = db.getAllVehicles()
        val baseSettings = settingsStore.load()
        val active = allVehicles.firstOrNull { it.id == baseSettings.activeVehicleId } ?: allVehicles.first()
        val effectiveSettings = mergeSettingsWithVehicle(baseSettings, active)
        if (baseSettings.activeVehicleId != active.id || baseSettings.bikeName != active.name) {
            settingsStore.save(effectiveSettings)
        }

        val loadedEntries = db.getAllEntries(active.id)
        val loadedMaint = db.getAllMaintenance(active.id)
        val loadedDocs = db.getDocuments(active.id)
        val loadedEarnings = db.getAllEarnings(active.id)
        val computed = FuelCalculator.compute(
            entries = loadedEntries,
            settings = effectiveSettings,
            maintenance = loadedMaint
        )

        _vehicles.value = allVehicles
        _activeVehicle.value = active
        _settings.value = effectiveSettings
        _entries.value = loadedEntries
        _maintenance.value = loadedMaint
        _documents.value = loadedDocs
        _earnings.value = loadedEarnings
        _stats.value = computed
        _hasSampleData.value = hasSampleIdsFor(active.id, loadedEntries, loadedMaint)

        if (updateWidgets) WidgetUpdater.updateAll(appContext)
        if (checkAlerts) AlertNotifier.checkAndNotify(appContext, effectiveSettings, computed, loadedMaint, loadedDocs)
    }

    @Synchronized
    fun selectVehicle(vehicleId: Long) {
        val current = settingsStore.load()
        settingsStore.save(current.copy(activeVehicleId = vehicleId))
        refresh(updateWidgets = true, checkAlerts = false)
    }

    @Synchronized
    fun addVehicle(vehicle: Vehicle): Long {
        val newId = db.insertVehicle(vehicle.copy(id = 0L))
        val current = settingsStore.load()
        settingsStore.save(current.copy(activeVehicleId = newId))
        refresh(updateWidgets = true)
        return newId
    }

    @Synchronized
    fun updateVehicle(vehicle: Vehicle) {
        db.updateVehicle(vehicle)
        if (vehicle.id == _activeVehicle.value.id) {
            val updated = mergeSettingsWithVehicle(settingsStore.load(), vehicle)
            settingsStore.save(updated)
        }
        refresh(updateWidgets = true, checkAlerts = true)
    }

    @Synchronized
    fun deleteVehicle(vehicleId: Long): Boolean {
        val all = db.getAllVehicles()
        if (all.size <= 1) return false
        val maintPaths = db.getAllMaintenance(vehicleId).map { it.invoicePath }.filter { it.isNotBlank() }
        val docPaths = db.getDocuments(vehicleId)
            .filter { !it.isShared && it.vehicleId == vehicleId }
            .map { it.filePath }
            .filter { it.isNotBlank() }
        db.deleteVehicle(vehicleId)
        maintPaths.forEach { if (!db.isInvoicePathUsed(it)) InvoiceStore.deleteFileIfUnused(it) }
        docPaths.forEach { if (!db.isDocumentPathUsed(it)) DocumentStore.deleteFile(it) }
        AlertNotifier.clearVehicleAlertState(appContext, vehicleId)
        clearSampleTracking(vehicleId)
        val remaining = db.getAllVehicles().first()
        settingsStore.save(mergeSettingsWithVehicle(settingsStore.load(), remaining))
        refresh(updateWidgets = true)
        return true
    }

    @Synchronized
    fun saveEntry(entry: FuelEntry) {
        val active = _activeVehicle.value
        val tagged = entry.copy(vehicleId = if (entry.vehicleId > 0L) entry.vehicleId else active.id)
        val prevOdo = if (tagged.id != 0L) {
            db.getAllEntries(tagged.vehicleId).firstOrNull { it.id == tagged.id }?.odometerKm
        } else null
        if (tagged.id == 0L) {
            db.insertEntry(tagged)
        } else {
            db.updateEntry(tagged)
        }
        val targetVehicle = db.getAllVehicles().firstOrNull { it.id == tagged.vehicleId } ?: active
        if (tagged.odometerKm > targetVehicle.currentOdometerKm) {
            db.updateVehicle(targetVehicle.copy(currentOdometerKm = tagged.odometerKm))
        } else if (prevOdo != null && prevOdo >= targetVehicle.currentOdometerKm && tagged.odometerKm < prevOdo) {
            // Reconcile odometer if the user corrected a typo downward on the highest reading
            val maxEntryOdo = db.getAllEntries(targetVehicle.id).maxOfOrNull { it.odometerKm } ?: 0.0
            val maxMaintOdo = db.getAllMaintenance(targetVehicle.id).maxOfOrNull { it.odometerKm } ?: 0.0
            db.updateVehicle(targetVehicle.copy(currentOdometerKm = max(maxEntryOdo, maxMaintOdo)))
        }
        refresh(updateWidgets = true, checkAlerts = true)
    }

    @Synchronized
    fun restoreDeletedEntry(entry: FuelEntry) {
        db.insertEntry(entry.copy(id = 0L))
        val targetVehicle = db.getAllVehicles().firstOrNull { it.id == entry.vehicleId }
        if (targetVehicle != null && entry.odometerKm > targetVehicle.currentOdometerKm) {
            db.updateVehicle(targetVehicle.copy(currentOdometerKm = entry.odometerKm))
        }
        refresh(updateWidgets = true)
    }

    @Synchronized
    fun deleteEntry(id: Long) {
        val existing = db.getAllEntries(null).firstOrNull { it.id == id }
        db.deleteEntry(id)
        if (existing != null) {
            val targetVehicle = db.getAllVehicles().firstOrNull { it.id == existing.vehicleId }
            if (targetVehicle != null && existing.odometerKm >= targetVehicle.currentOdometerKm) {
                val maxEntryOdo = db.getAllEntries(targetVehicle.id).maxOfOrNull { it.odometerKm } ?: 0.0
                val maxMaintOdo = db.getAllMaintenance(targetVehicle.id).maxOfOrNull { it.odometerKm } ?: 0.0
                db.updateVehicle(targetVehicle.copy(currentOdometerKm = max(maxEntryOdo, maxMaintOdo)))
            }
        }
        refresh(updateWidgets = true)
    }

    @Synchronized
    fun saveMaintenance(entry: MaintenanceEntry) {
        val active = _activeVehicle.value
        val tagged = entry.copy(vehicleId = if (entry.vehicleId > 0L) entry.vehicleId else active.id)
        val prev = if (tagged.id != 0L) {
            db.getAllMaintenance(tagged.vehicleId).firstOrNull { it.id == tagged.id }
        } else null
        if (tagged.id == 0L) {
            db.insertMaintenance(tagged)
        } else {
            db.updateMaintenance(tagged)
        }
        val targetVehicle = db.getAllVehicles().firstOrNull { it.id == tagged.vehicleId } ?: active
        var updatedV = targetVehicle
        if (tagged.odometerKm > updatedV.currentOdometerKm) {
            updatedV = updatedV.copy(currentOdometerKm = tagged.odometerKm)
        } else if (prev != null && prev.odometerKm >= updatedV.currentOdometerKm && tagged.odometerKm < prev.odometerKm) {
            val maxEntryOdo = db.getAllEntries(targetVehicle.id).maxOfOrNull { it.odometerKm } ?: 0.0
            val maxMaintOdo = db.getAllMaintenance(targetVehicle.id).maxOfOrNull { it.odometerKm } ?: 0.0
            updatedV = updatedV.copy(currentOdometerKm = max(maxEntryOdo, maxMaintOdo))
        }
        if (tagged.category == MaintenanceCategory.SERVICE && tagged.odometerKm > updatedV.lastServiceOdometerKm) {
            updatedV = updatedV.copy(lastServiceOdometerKm = tagged.odometerKm)
        } else if (prev != null && prev.category == MaintenanceCategory.SERVICE &&
            prev.odometerKm >= updatedV.lastServiceOdometerKm &&
            (tagged.category != MaintenanceCategory.SERVICE || tagged.odometerKm < prev.odometerKm)
        ) {
            val maxSvcOdo = db.getAllMaintenance(targetVehicle.id)
                .filter { it.category == MaintenanceCategory.SERVICE }
                .maxOfOrNull { it.odometerKm } ?: 0.0
            updatedV = updatedV.copy(lastServiceOdometerKm = maxSvcOdo)
        }
        if (updatedV != targetVehicle) {
            db.updateVehicle(updatedV)
        }
        refresh(updateWidgets = true, checkAlerts = true)
    }

    @Synchronized
    fun restoreDeletedMaintenance(entry: MaintenanceEntry) {
        db.insertMaintenance(entry.copy(id = 0L))
        val targetVehicle = db.getAllVehicles().firstOrNull { it.id == entry.vehicleId }
        if (targetVehicle != null) {
            var updatedV = targetVehicle
            if (entry.odometerKm > updatedV.currentOdometerKm) {
                updatedV = updatedV.copy(currentOdometerKm = entry.odometerKm)
            }
            if (entry.category == MaintenanceCategory.SERVICE && entry.odometerKm > updatedV.lastServiceOdometerKm) {
                updatedV = updatedV.copy(lastServiceOdometerKm = entry.odometerKm)
            }
            if (entry.category == MaintenanceCategory.SERVICE &&
                (updatedV.lastServiceDateMs == null || entry.timestampMs > updatedV.lastServiceDateMs)
            ) {
                updatedV = updatedV.copy(lastServiceDateMs = entry.timestampMs)
            }
            if (updatedV != targetVehicle) db.updateVehicle(updatedV)
        }
        refresh(updateWidgets = true, checkAlerts = true)
    }

    @Synchronized
    fun deleteMaintenance(id: Long) {
        val existing = db.getAllMaintenance(null).firstOrNull { it.id == id }
        db.deleteMaintenance(id)
        if (existing != null) {
            val targetVehicle = db.getAllVehicles().firstOrNull { it.id == existing.vehicleId }
            if (targetVehicle != null) {
                var updatedV = targetVehicle
                if (existing.odometerKm >= updatedV.currentOdometerKm) {
                    val maxEntryOdo = db.getAllEntries(targetVehicle.id).maxOfOrNull { it.odometerKm } ?: 0.0
                    val maxMaintOdo = db.getAllMaintenance(targetVehicle.id).maxOfOrNull { it.odometerKm } ?: 0.0
                    updatedV = updatedV.copy(currentOdometerKm = max(maxEntryOdo, maxMaintOdo))
                }
                if (existing.category == MaintenanceCategory.SERVICE) {
                    val svcList = db.getAllMaintenance(targetVehicle.id)
                        .filter { it.category == MaintenanceCategory.SERVICE }
                    if (existing.odometerKm >= updatedV.lastServiceOdometerKm) {
                        updatedV = updatedV.copy(lastServiceOdometerKm = svcList.maxOfOrNull { it.odometerKm } ?: 0.0)
                    }
                    if (updatedV.lastServiceDateMs != null && existing.timestampMs >= updatedV.lastServiceDateMs) {
                        updatedV = updatedV.copy(lastServiceDateMs = svcList.maxOfOrNull { it.timestampMs })
                    }
                }
                if (updatedV != targetVehicle) db.updateVehicle(updatedV)
            }
        }
        refresh(updateWidgets = true, checkAlerts = true)
    }

    fun isInvoicePathUsed(path: String): Boolean = db.isInvoicePathUsed(path)

    fun isDocumentPathUsed(path: String): Boolean = db.isDocumentPathUsed(path)

    @Synchronized
    fun saveDocument(doc: VehicleDocument) {
        val active = _activeVehicle.value
        val tagged = doc.copy(
            vehicleId = if (doc.vehicleId > 0L) doc.vehicleId else active.id,
            updatedAtMs = System.currentTimeMillis()
        )
        if (tagged.id == 0L) {
            db.insertDocument(tagged)
        } else {
            db.updateDocument(tagged)
        }
        refresh(updateWidgets = false, checkAlerts = true)
    }

    @Synchronized
    fun deleteDocument(id: Long) {
        db.deleteDocument(id)
        refresh(updateWidgets = false)
    }

    @Synchronized
    fun restoreDeletedDocument(doc: VehicleDocument) {
        db.insertDocument(doc.copy(id = 0L))
        refresh(updateWidgets = false)
    }

    @Synchronized
    fun saveEarnings(entry: EarningsEntry) {
        val active = _activeVehicle.value
        val tagged = entry.copy(vehicleId = if (entry.vehicleId > 0L) entry.vehicleId else active.id)
        if (tagged.id == 0L) {
            db.insertEarnings(tagged)
        } else {
            db.updateEarnings(tagged)
        }
        refresh(updateWidgets = false)
    }

    @Synchronized
    fun deleteEarnings(id: Long) {
        db.deleteEarnings(id)
        refresh(updateWidgets = false)
    }

    @Synchronized
    fun restoreDeletedEarnings(entry: EarningsEntry) {
        db.insertEarnings(entry.copy(id = 0L))
        refresh(updateWidgets = false)
    }

    @Synchronized
    fun updateCommercialMode(isCommercial: Boolean, maintReservePerKm: Double? = null) {
        val active = _activeVehicle.value
        db.updateVehicle(
            active.copy(
                isCommercial = isCommercial,
                maintReservePerKm = maintReservePerKm?.coerceIn(0.0, 20.0) ?: active.maintReservePerKm
            )
        )
        refresh(updateWidgets = false)
    }

    @Synchronized
    fun updateSettings(newSettings: BikeSettings) {
        val active = _activeVehicle.value
        val updatedVehicle = active.copy(
            name = newSettings.bikeName.trim().ifBlank { active.name },
            tankCapacityL = newSettings.tankCapacityL,
            lowFuelWarningKm = newSettings.lowFuelWarningKm,
            currentOdometerKm = newSettings.currentOdometerKm,
            serviceIntervalKm = newSettings.serviceIntervalKm,
            lastServiceOdometerKm = newSettings.lastServiceOdometerKm
        )
        db.updateVehicle(updatedVehicle)
        settingsStore.save(mergeSettingsWithVehicle(newSettings, updatedVehicle))
        refresh(updateWidgets = true, checkAlerts = true)
    }

    @Synchronized
    fun updateVehicleAndSettings(
        newSettings: BikeSettings,
        regNo: String,
        serviceDays: Int,
        vehicleType: VehicleType? = null,
        defaultFuelType: FuelType? = null
    ) {
        val active = _activeVehicle.value
        val updatedVehicle = active.copy(
            name = newSettings.bikeName.trim().ifBlank { active.name },
            type = vehicleType ?: active.type,
            defaultFuelType = defaultFuelType ?: active.defaultFuelType,
            tankCapacityL = newSettings.tankCapacityL,
            lowFuelWarningKm = newSettings.lowFuelWarningKm,
            currentOdometerKm = newSettings.currentOdometerKm,
            serviceIntervalKm = newSettings.serviceIntervalKm,
            lastServiceOdometerKm = newSettings.lastServiceOdometerKm,
            registrationNumber = regNo.trim().uppercase(),
            serviceIntervalDays = serviceDays.coerceIn(0, 3650)
        )
        db.updateVehicle(updatedVehicle)
        settingsStore.save(mergeSettingsWithVehicle(newSettings, updatedVehicle))
        refresh(updateWidgets = true, checkAlerts = true)
    }

    @Synchronized
    fun updateCurrentOdometer(newOdoKm: Double) {
        val active = _activeVehicle.value
        db.updateVehicle(active.copy(currentOdometerKm = max(0.0, newOdoKm)))
        refresh(updateWidgets = true, checkAlerts = true)
    }

    @Synchronized
    fun markServicedNow() {
        val active = _activeVehicle.value
        val latestOdo = max(active.currentOdometerKm, _entries.value.maxOfOrNull { it.odometerKm } ?: 0.0)
        db.updateVehicle(
            active.copy(
                lastServiceOdometerKm = latestOdo,
                currentOdometerKm = latestOdo,
                lastServiceDateMs = System.currentTimeMillis()
            )
        )
        refresh(updateWidgets = true)
    }

    @Synchronized
    fun markBackupCompleted() {
        val updated = settingsStore.load().copy(lastBackupMs = System.currentTimeMillis())
        settingsStore.save(updated)
        refresh(updateWidgets = false)
    }

    @Synchronized
    fun exportBackupData(): FullBackupData {
        val allVehicles = db.getAllVehicles()
        val allFuel = db.getAllEntries(null)
        val allMaint = db.getAllMaintenance(null)
        val allDocs = db.getDocuments(null)
        val allEarnings = db.getAllEarnings(null)
        val wishlist = StoreCatalog.loadWishlistIds(appContext)
        val savedPlaces = MapHelper.loadSavedPlaces(appContext)
        val json = BackupManager.toJson(_settings.value, allVehicles, allFuel, allMaint, allDocs, wishlist, savedPlaces, allEarnings)
        return FullBackupData(
            json = json,
            invoicePaths = allMaint.map { it.invoicePath }.filter { it.isNotBlank() },
            documentPaths = allDocs.map { it.filePath }.filter { it.isNotBlank() }
        )
    }

    @Synchronized
    fun restoreBackup(payload: BackupPayload) {
        db.replaceAll(payload.vehicles, payload.fuelEntries, payload.maintenanceEntries, payload.documents, payload.earningsEntries)
        samplePrefs.edit().clear().apply()
        settingsStore.save(payload.settings)
        if (payload.wishlistIds.isNotEmpty()) StoreCatalog.saveWishlistIds(appContext, payload.wishlistIds)
        if (payload.savedPlaces.isNotEmpty()) MapHelper.savePlaces(appContext, payload.savedPlaces)
        refresh(updateWidgets = true, checkAlerts = false)
    }

    private fun readSampleIds(key: String): Set<Long> =
        samplePrefs.getStringSet(key, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    private fun hasSampleIdsFor(
        vehicleId: Long,
        currentFuel: List<FuelEntry>,
        currentMaint: List<MaintenanceEntry>
    ): Boolean {
        val fIds = readSampleIds("fuel_ids_$vehicleId")
        val mIds = readSampleIds("maint_ids_$vehicleId")
        return currentFuel.any { it.id in fIds } || currentMaint.any { it.id in mIds }
    }

    private fun clearSampleTracking(vehicleId: Long) {
        samplePrefs.edit()
            .remove("fuel_ids_$vehicleId")
            .remove("maint_ids_$vehicleId")
            .remove("prev_odo_$vehicleId")
            .remove("prev_svc_odo_$vehicleId")
            .remove("prev_svc_date_$vehicleId")
            .apply()
    }

    private fun removeTrackedSampleEntries(vehicleId: Long): Int {
        val fIds = readSampleIds("fuel_ids_$vehicleId")
        val mIds = readSampleIds("maint_ids_$vehicleId")
        if (fIds.isEmpty() && mIds.isEmpty()) return 0

        var removed = 0
        val existingFuelIds = db.getAllEntries(vehicleId).map { it.id }.toSet()
        fIds.forEach { id ->
            if (id in existingFuelIds) {
                db.deleteEntry(id)
                removed++
            }
        }
        val existingMaint = db.getAllMaintenance(vehicleId).associateBy { it.id }
        val invPaths = mutableListOf<String>()
        mIds.forEach { id ->
            val m = existingMaint[id]
            if (m != null) {
                if (m.invoicePath.isNotBlank()) invPaths.add(m.invoicePath)
                db.deleteMaintenance(id)
                removed++
            }
        }
        invPaths.forEach { if (!db.isInvoicePathUsed(it)) InvoiceStore.deleteFileIfUnused(it) }

        val target = db.getAllVehicles().firstOrNull { it.id == vehicleId }
        if (target != null) {
            val prevOdo = java.lang.Double.longBitsToDouble(
                samplePrefs.getLong("prev_odo_$vehicleId", java.lang.Double.doubleToRawLongBits(0.0))
            )
            val prevSvcOdo = java.lang.Double.longBitsToDouble(
                samplePrefs.getLong("prev_svc_odo_$vehicleId", java.lang.Double.doubleToRawLongBits(0.0))
            )
            val prevSvcDate = samplePrefs.getLong("prev_svc_date_$vehicleId", -1L).takeIf { it >= 0L }

            val remainingFuel = db.getAllEntries(vehicleId)
            val remainingMaint = db.getAllMaintenance(vehicleId)
            val maxEntryOdo = remainingFuel.maxOfOrNull { it.odometerKm } ?: 0.0
            val maxMaintOdo = remainingMaint.maxOfOrNull { it.odometerKm } ?: 0.0
            val remainingSvc = remainingMaint.filter { it.category == MaintenanceCategory.SERVICE }

            db.updateVehicle(
                target.copy(
                    currentOdometerKm = maxOf(prevOdo, maxEntryOdo, maxMaintOdo),
                    lastServiceOdometerKm = maxOf(prevSvcOdo, remainingSvc.maxOfOrNull { it.odometerKm } ?: 0.0),
                    lastServiceDateMs = remainingSvc.maxOfOrNull { it.timestampMs } ?: prevSvcDate
                )
            )
        }
        clearSampleTracking(vehicleId)
        return removed
    }

    /**
     * Loads sample entries ONLY on an empty vehicle (or replaces existing sample entries).
     * Never overwrites real user logs! Returns true if sample data was loaded.
     */
    @Synchronized
    fun loadSampleData(): Boolean {
        val active = _activeVehicle.value
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        fun daysAgo(days: Long): Long = today.minusDays(days).atTime(9, 30).atZone(zone).toInstant().toEpochMilli()
        fun daysFromNow(days: Long): Long = today.plusDays(days).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()

        // If sample data is already loaded on this vehicle, clear ONLY the old sample rows first.
        removeTrackedSampleEntries(active.id)

        // Never overwrite real user logs!
        if (db.getAllEntries(active.id).isNotEmpty() || db.getAllMaintenance(active.id).isNotEmpty()) {
            refresh(updateWidgets = false, checkAlerts = false)
            return false
        }

        val freshActive = db.getAllVehicles().firstOrNull { it.id == active.id } ?: active
        val ft = freshActive.defaultFuelType
        val sampleFuel = when (ft) {
            FuelType.EV -> listOf(
                FuelEntry(vehicleId = active.id, odometerKm = 10050.0, liters = 3.2, totalCost = 25.60, isFullTank = true, fuelType = FuelType.EV, timestampMs = daysAgo(45), note = "Home charger"),
                FuelEntry(vehicleId = active.id, odometerKm = 10165.0, liters = 2.9, totalCost = 23.20, isFullTank = true, fuelType = FuelType.EV, timestampMs = daysAgo(35), note = "Home charger"),
                FuelEntry(vehicleId = active.id, odometerKm = 10288.0, liters = 3.1, totalCost = 24.80, isFullTank = true, fuelType = FuelType.EV, timestampMs = daysAgo(25), note = "Fast charger"),
                FuelEntry(vehicleId = active.id, odometerKm = 10410.0, liters = 3.0, totalCost = 24.00, isFullTank = true, fuelType = FuelType.EV, timestampMs = daysAgo(15), note = "Home charger"),
                FuelEntry(vehicleId = active.id, odometerKm = 10540.0, liters = 3.1, totalCost = 24.80, isFullTank = true, fuelType = FuelType.EV, timestampMs = daysAgo(6), note = "Home charger")
            )
            FuelType.CNG -> listOf(
                FuelEntry(vehicleId = active.id, odometerKm = 10100.0, liters = 8.4, totalCost = 739.20, isFullTank = true, fuelType = FuelType.CNG, timestampMs = daysAgo(60), note = "CNG station"),
                FuelEntry(vehicleId = active.id, odometerKm = 10315.0, liters = 8.1, totalCost = 712.80, isFullTank = true, fuelType = FuelType.CNG, timestampMs = daysAgo(44), note = "City commute"),
                FuelEntry(vehicleId = active.id, odometerKm = 10540.0, liters = 8.3, totalCost = 730.40, isFullTank = true, fuelType = FuelType.CNG, timestampMs = daysAgo(28), note = "Highway pump"),
                FuelEntry(vehicleId = active.id, odometerKm = 10760.0, liters = 8.0, totalCost = 704.00, isFullTank = true, fuelType = FuelType.CNG, timestampMs = daysAgo(12), note = "CNG station")
            )
            FuelType.DIESEL -> listOf(
                FuelEntry(vehicleId = active.id, odometerKm = 10200.0, liters = 28.0, totalCost = 2632.00, isFullTank = true, fuelType = FuelType.DIESEL, timestampMs = daysAgo(65), note = "Highway pump"),
                FuelEntry(vehicleId = active.id, odometerKm = 10720.0, liters = 27.2, totalCost = 2556.80, isFullTank = true, fuelType = FuelType.DIESEL, timestampMs = daysAgo(44), note = "City commute"),
                FuelEntry(vehicleId = active.id, odometerKm = 11260.0, liters = 26.8, totalCost = 2519.20, isFullTank = true, fuelType = FuelType.DIESEL, timestampMs = daysAgo(24), note = "Highway pump"),
                FuelEntry(vehicleId = active.id, odometerKm = 11810.0, liters = 27.5, totalCost = 2585.00, isFullTank = true, fuelType = FuelType.DIESEL, timestampMs = daysAgo(8), note = "Highway pump")
            )
            else -> listOf(
                FuelEntry(vehicleId = active.id, odometerKm = 10120.0, liters = 10.6, totalCost = 1081.20, isFullTank = true, fuelType = ft, timestampMs = daysAgo(82), note = "Highway pump"),
                FuelEntry(vehicleId = active.id, odometerKm = 10510.0, liters = 9.8, totalCost = 1009.40, isFullTank = true, fuelType = ft, timestampMs = daysAgo(66), note = "City commute"),
                FuelEntry(vehicleId = active.id, odometerKm = 10945.0, liters = 10.1, totalCost = 1100.90, isFullTank = true, fuelType = if (ft == FuelType.PETROL) FuelType.PREMIUM else ft, timestampMs = daysAgo(50), note = "Highway run"),
                FuelEntry(vehicleId = active.id, odometerKm = 11360.0, liters = 10.4, totalCost = 1066.00, isFullTank = true, fuelType = ft, timestampMs = daysAgo(35), note = "Traffic week"),
                FuelEntry(vehicleId = active.id, odometerKm = 11790.0, liters = 9.6, totalCost = 1056.00, isFullTank = true, fuelType = if (ft == FuelType.PETROL) FuelType.PREMIUM else ft, timestampMs = daysAgo(20), note = "Weekend ride"),
                FuelEntry(vehicleId = active.id, odometerKm = 12185.0, liters = 9.5, totalCost = 988.00, isFullTank = true, fuelType = ft, timestampMs = daysAgo(7), note = "Highway pump")
            )
        }
        val insertedFuelIds = sampleFuel.map { db.insertEntry(it).toString() }.toSet()

        val lastSampleOdo = sampleFuel.last().odometerKm
        val sampleMaint = if (ft.isElectric) {
            listOf(
                MaintenanceEntry(
                    vehicleId = active.id,
                    title = "Brake & Belt Check",
                    category = MaintenanceCategory.BRAKES,
                    cost = 650.0,
                    odometerKm = 10200.0,
                    timestampMs = daysAgo(32),
                    nextDueKm = 14200.0,
                    nextDueDateMs = daysFromNow(148),
                    dealerName = "Authorized EV Service",
                    notes = "Brake pads & software check"
                )
            )
        } else {
            listOf(
                MaintenanceEntry(
                    vehicleId = active.id,
                    title = "Engine Oil Change",
                    category = MaintenanceCategory.OIL,
                    cost = 1250.0,
                    odometerKm = 10000.0,
                    timestampMs = daysAgo(88),
                    nextDueKm = 16000.0,
                    nextDueDateMs = daysFromNow(92),
                    dealerName = "Authorized Service",
                    notes = "Full synthetic oil"
                ),
                MaintenanceEntry(
                    vehicleId = active.id,
                    title = "General Service",
                    category = MaintenanceCategory.SERVICE,
                    cost = 1890.0,
                    odometerKm = (lastSampleOdo - 150.0).coerceAtLeast(10000.0),
                    timestampMs = daysAgo(16),
                    nextDueKm = lastSampleOdo + 5850.0,
                    nextDueDateMs = daysFromNow(164),
                    dealerName = "Authorized Service",
                    invoiceNumber = "INV-2026-4419"
                )
            )
        }
        val insertedMaintIds = sampleMaint.map { db.insertMaintenance(it).toString() }.toSet()

        samplePrefs.edit()
            .putStringSet("fuel_ids_${active.id}", insertedFuelIds)
            .putStringSet("maint_ids_${active.id}", insertedMaintIds)
            .putLong("prev_odo_${active.id}", java.lang.Double.doubleToRawLongBits(freshActive.currentOdometerKm))
            .putLong("prev_svc_odo_${active.id}", java.lang.Double.doubleToRawLongBits(freshActive.lastServiceOdometerKm))
            .putLong("prev_svc_date_${active.id}", freshActive.lastServiceDateMs ?: -1L)
            .apply()

        db.updateVehicle(
            freshActive.copy(
                currentOdometerKm = lastSampleOdo + 60.0,
                lastServiceOdometerKm = sampleMaint.last().odometerKm,
                lastServiceDateMs = sampleMaint.last().timestampMs
            )
        )
        refresh(updateWidgets = true, checkAlerts = false)
        return true
    }

    /**
     * Clears ONLY sample entries tracked for the active vehicle.
     * Real user logs and vehicle profiles are NEVER deleted.
     */
    @Synchronized
    fun clearSampleData(): Int {
        val active = _activeVehicle.value
        val removed = removeTrackedSampleEntries(active.id)
        refresh(updateWidgets = true)
        return removed
    }

    fun exportCsv(): String {
        val sb = StringBuilder()
        sb.appendLine("Vehicle,Date,Odometer (km),Quantity,Unit,Total Cost (INR),Price/Unit,Fuel Type,Full Tank,Note")
        val vName = _activeVehicle.value.name.replace("\"", "\"\"")
        val sorted = _entries.value.sortedBy { it.odometerKm }
        for (e in sorted) {
            val date = Instant.ofEpochMilli(e.timestampMs).atZone(ZoneId.systemDefault()).toLocalDate()
            val safeNote = e.note.replace("\"", "\"\"")
            sb.appendLine(
                "\"$vName\",$date,${e.odometerKm},${e.liters},${e.fuelType.quantityUnit},${e.totalCost},${"%.3f".format(e.pricePerLiter)},${e.fuelType.label},${e.isFullTank},\"$safeNote\""
            )
        }
        return sb.toString()
    }

    fun exportEarningsCsv(): String {
        val sb = StringBuilder()
        sb.appendLine("Vehicle,Date,Platform,Gross Earnings (INR),Distance (km),Est. Fuel/Charge Cost (INR),Maint. Reserve (INR),Est. Net Profit (INR),Note")
        val v = _activeVehicle.value
        val vName = v.name.replace("\"", "\"\"")
        val fuelCpk = _stats.value.costPerKm ?: 0.0
        val resCpk = v.maintReservePerKm
        for (e in _earnings.value.sortedBy { it.timestampMs }) {
            val date = Instant.ofEpochMilli(e.timestampMs).atZone(ZoneId.systemDefault()).toLocalDate()
            val fuelCost = e.distanceKm * fuelCpk
            val reserve = e.distanceKm * resCpk
            val net = e.amountInr - fuelCost - reserve
            val safePlat = e.platform.replace("\"", "\"\"")
            val safeNote = e.note.replace("\"", "\"\"")
            sb.appendLine(
                "\"$vName\",$date,\"$safePlat\",${"%.2f".format(e.amountInr)},${"%.1f".format(e.distanceKm)},${"%.2f".format(fuelCost)},${"%.2f".format(reserve)},${"%.2f".format(net)},\"$safeNote\""
            )
        }
        return sb.toString()
    }

    companion object {
        @Volatile
        private var instance: FuelRepository? = null

        fun getInstance(context: Context): FuelRepository {
            return instance ?: synchronized(this) {
                instance ?: FuelRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
