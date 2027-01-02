package com.motofuel.tracker.data

import com.motofuel.tracker.model.AppTheme
import com.motofuel.tracker.model.BikeSettings
import com.motofuel.tracker.model.DocumentType
import com.motofuel.tracker.model.EarningsEntry
import com.motofuel.tracker.model.FuelEntry
import com.motofuel.tracker.model.FuelType
import com.motofuel.tracker.model.MaintenanceCategory
import com.motofuel.tracker.model.MaintenanceEntry
import com.motofuel.tracker.model.Vehicle
import com.motofuel.tracker.model.VehicleDocument
import com.motofuel.tracker.model.VehicleType
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val settings: BikeSettings,
    val vehicles: List<Vehicle>,
    val fuelEntries: List<FuelEntry>,
    val maintenanceEntries: List<MaintenanceEntry>,
    val documents: List<VehicleDocument> = emptyList(),
    val wishlistIds: Set<String> = emptySet(),
    val savedPlaces: List<SavedPlace> = emptyList(),
    val earningsEntries: List<EarningsEntry> = emptyList()
)

object BackupManager {

    private const val SCHEMA_VERSION = 5

    fun toJson(
        settings: BikeSettings,
        vehicles: List<Vehicle>,
        fuelEntries: List<FuelEntry>,
        maintenanceEntries: List<MaintenanceEntry>,
        documents: List<VehicleDocument> = emptyList(),
        wishlistIds: Set<String> = emptySet(),
        savedPlaces: List<SavedPlace> = emptyList(),
        earningsEntries: List<EarningsEntry> = emptyList()
    ): String {
        val root = JSONObject()
        root.put("app", "MotoFuel")
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAtMs", System.currentTimeMillis())

        val s = JSONObject().apply {
            put("bikeName", settings.bikeName)
            put("currencySymbol", "₹")
            put("tankCapacityL", settings.tankCapacityL)
            put("lowFuelWarningKm", settings.lowFuelWarningKm)
            put("currentOdometerKm", settings.currentOdometerKm)
            put("serviceIntervalKm", settings.serviceIntervalKm)
            put("lastServiceOdometerKm", settings.lastServiceOdometerKm)
            put("theme", settings.theme.id)
            put("widgetOpacityPercent", settings.widgetOpacityPercent)
            put("notificationsEnabled", settings.notificationsEnabled)
            put("activeVehicleId", settings.activeVehicleId)
            put("docsLockEnabled", settings.docsLockEnabled)
            put("docsGridView", settings.docsGridView)
            put("onboardingDone", settings.onboardingDone)
            if (settings.lastBackupMs != null) put("lastBackupMs", settings.lastBackupMs)
        }
        root.put("settings", s)

        val vArr = JSONArray()
        vehicles.forEach { v ->
            vArr.put(
                JSONObject().apply {
                    put("id", v.id)
                    put("name", v.name)
                    put("type", v.type.id)
                    put("defaultFuelType", v.defaultFuelType.id)
                    put("tankCapacityL", v.tankCapacityL)
                    put("lowFuelWarningKm", v.lowFuelWarningKm)
                    put("currentOdometerKm", v.currentOdometerKm)
                    put("serviceIntervalKm", v.serviceIntervalKm)
                    put("lastServiceOdometerKm", v.lastServiceOdometerKm)
                    put("registrationNumber", v.registrationNumber)
                    put("serviceIntervalDays", v.serviceIntervalDays)
                    if (v.lastServiceDateMs != null) put("lastServiceDateMs", v.lastServiceDateMs)
                    put("isCommercial", v.isCommercial)
                    put("maintReservePerKm", v.maintReservePerKm)
                }
            )
        }
        root.put("vehicles", vArr)

        val fuels = JSONArray()
        fuelEntries.forEach { e ->
            fuels.put(
                JSONObject().apply {
                    put("vehicleId", e.vehicleId)
                    put("odometerKm", e.odometerKm)
                    put("liters", e.liters)
                    put("totalCost", e.totalCost)
                    put("isFullTank", e.isFullTank)
                    put("fuelType", e.fuelType.id)
                    put("timestampMs", e.timestampMs)
                    put("note", e.note)
                }
            )
        }
        root.put("fuelEntries", fuels)

        val maint = JSONArray()
        maintenanceEntries.forEach { m ->
            maint.put(
                JSONObject().apply {
                    put("vehicleId", m.vehicleId)
                    put("title", m.title)
                    put("category", m.category.id)
                    put("cost", m.cost)
                    put("odometerKm", m.odometerKm)
                    put("timestampMs", m.timestampMs)
                    if (m.nextDueKm != null) put("nextDueKm", m.nextDueKm)
                    if (m.nextDueDateMs != null) put("nextDueDateMs", m.nextDueDateMs)
                    put("notes", m.notes)
                    put("invoiceNumber", m.invoiceNumber)
                    put("dealerName", m.dealerName)
                    put("invoiceFileName", InvoiceStore.fileDisplayName(m.invoicePath))
                }
            )
        }
        root.put("maintenanceEntries", maint)

        val docs = JSONArray()
        documents.forEach { d ->
            docs.put(
                JSONObject().apply {
                    put("vehicleId", d.vehicleId)
                    put("isShared", d.isShared)
                    put("type", d.type.id)
                    put("title", d.title)
                    put("docNumber", d.docNumber)
                    if (d.expiryDateMs != null) put("expiryDateMs", d.expiryDateMs)
                    put("fileName", InvoiceStore.fileDisplayName(d.filePath))
                    put("notes", d.notes)
                    put("updatedAtMs", d.updatedAtMs)
                }
            )
        }
        root.put("documents", docs)

        val wishArr = JSONArray()
        wishlistIds.forEach { wishArr.put(it) }
        root.put("wishlistIds", wishArr)

        val placesArr = JSONArray()
        savedPlaces.forEach { p ->
            placesArr.put(
                JSONObject().apply {
                    put("label", p.label)
                    put("query", p.query)
                    if (p.lat != null) put("lat", p.lat)
                    if (p.lng != null) put("lng", p.lng)
                }
            )
        }
        root.put("savedPlaces", placesArr)

        val earnArr = JSONArray()
        earningsEntries.forEach { e ->
            earnArr.put(
                JSONObject().apply {
                    put("vehicleId", e.vehicleId)
                    put("amountInr", e.amountInr)
                    put("distanceKm", e.distanceKm)
                    put("platform", e.platform)
                    put("timestampMs", e.timestampMs)
                    put("note", e.note)
                }
            )
        }
        root.put("earningsEntries", earnArr)

        return root.toString(2)
    }

    fun fromJson(rawJson: String): Result<BackupPayload> = runCatching {
        val root = JSONObject(rawJson)
        val app = root.optString("app", "")
        require(app.isBlank() || app == "MotoFuel") { "Not a MotoFuel backup file" }

        val sObj = root.optJSONObject("settings")
        val settings = if (sObj != null) {
            BikeSettings(
                bikeName = sObj.optString("bikeName", "My Vehicle").ifBlank { "My Vehicle" },
                currencySymbol = "₹",
                tankCapacityL = sObj.optDouble("tankCapacityL", 14.0).coerceAtLeast(1.0),
                lowFuelWarningKm = sObj.optDouble("lowFuelWarningKm", 60.0).coerceAtLeast(10.0),
                currentOdometerKm = sObj.optDouble("currentOdometerKm", 0.0).coerceAtLeast(0.0),
                serviceIntervalKm = sObj.optDouble("serviceIntervalKm", 6000.0).coerceAtLeast(100.0),
                lastServiceOdometerKm = sObj.optDouble("lastServiceOdometerKm", 0.0).coerceAtLeast(0.0),
                theme = AppTheme.fromId(sObj.optString("theme", AppTheme.TITANIUM.id)),
                widgetOpacityPercent = sObj.optInt("widgetOpacityPercent", 100).coerceIn(25, 100),
                notificationsEnabled = sObj.optBoolean("notificationsEnabled", true),
                activeVehicleId = sObj.optLong("activeVehicleId", 1L).coerceAtLeast(1L),
                docsLockEnabled = sObj.optBoolean("docsLockEnabled", false),
                docsGridView = sObj.optBoolean("docsGridView", false),
                onboardingDone = sObj.optBoolean("onboardingDone", true),
                lastBackupMs = if (sObj.has("lastBackupMs") && !sObj.isNull("lastBackupMs")) sObj.optLong("lastBackupMs") else null
            )
        } else {
            BikeSettings()
        }

        val vehicles = mutableListOf<Vehicle>()
        val usedVehicleIds = mutableSetOf<Long>()
        val rawIdMap = mutableMapOf<Long, Long>()
        var nextAutoId = 1L
        val vArr = root.optJSONArray("vehicles")
        if (vArr != null && vArr.length() > 0) {
            for (i in 0 until vArr.length()) {
                val o = vArr.getJSONObject(i)
                val rawId = o.optLong("id", (i + 1).toLong()).coerceAtLeast(1L)
                var uniqueId = rawId
                while (!usedVehicleIds.add(uniqueId)) {
                    uniqueId = maxOf(nextAutoId, uniqueId + 1L)
                }
                nextAutoId = maxOf(nextAutoId, uniqueId + 1L)
                rawIdMap.putIfAbsent(rawId, uniqueId)
                vehicles.add(
                    Vehicle(
                        id = uniqueId,
                        name = o.optString("name", "My Vehicle").ifBlank { "My Vehicle" },
                        type = VehicleType.fromId(o.optString("type", "bike")),
                        defaultFuelType = FuelType.fromId(o.optString("defaultFuelType", "petrol")),
                        tankCapacityL = o.optDouble("tankCapacityL", 14.0).coerceAtLeast(1.0),
                        lowFuelWarningKm = o.optDouble("lowFuelWarningKm", 60.0).coerceAtLeast(10.0),
                        currentOdometerKm = o.optDouble("currentOdometerKm", 0.0).coerceAtLeast(0.0),
                        serviceIntervalKm = o.optDouble("serviceIntervalKm", 6000.0).coerceAtLeast(100.0),
                        lastServiceOdometerKm = o.optDouble("lastServiceOdometerKm", 0.0).coerceAtLeast(0.0),
                        registrationNumber = o.optString("registrationNumber", ""),
                        serviceIntervalDays = o.optInt("serviceIntervalDays", 180).coerceIn(0, 3650),
                        lastServiceDateMs = if (o.has("lastServiceDateMs") && !o.isNull("lastServiceDateMs")) o.optLong("lastServiceDateMs") else null,
                        isCommercial = o.optBoolean("isCommercial", false),
                        maintReservePerKm = o.optDouble("maintReservePerKm", 0.40).let { if (it.isNaN()) 0.40 else it.coerceIn(0.0, 20.0) }
                    )
                )
            }
        } else {
            usedVehicleIds.add(1L)
            rawIdMap[1L] = 1L
            vehicles.add(
                Vehicle(
                    id = 1L,
                    name = settings.bikeName,
                    tankCapacityL = settings.tankCapacityL,
                    lowFuelWarningKm = settings.lowFuelWarningKm,
                    currentOdometerKm = settings.currentOdometerKm,
                    serviceIntervalKm = settings.serviceIntervalKm,
                    lastServiceOdometerKm = settings.lastServiceOdometerKm
                )
            )
        }
        val fallbackVehicleId = vehicles.first().id
        fun resolveVehicleId(rawId: Long): Long {
            val mapped = rawIdMap[rawId] ?: rawId
            return if (mapped in usedVehicleIds) mapped else fallbackVehicleId
        }

        val fuelList = mutableListOf<FuelEntry>()
        val fArr = root.optJSONArray("fuelEntries") ?: JSONArray()
        for (i in 0 until fArr.length()) {
            val o = fArr.getJSONObject(i)
            val odo = o.optDouble("odometerKm", Double.NaN)
            val lit = o.optDouble("liters", Double.NaN)
            val cost = o.optDouble("totalCost", 0.0)
            if (odo.isNaN() || lit.isNaN() || lit <= 0.0) continue
            fuelList.add(
                FuelEntry(
                    vehicleId = resolveVehicleId(o.optLong("vehicleId", fallbackVehicleId)),
                    odometerKm = odo.coerceAtLeast(0.0),
                    liters = lit,
                    totalCost = if (cost.isNaN()) 0.0 else cost.coerceAtLeast(0.0),
                    isFullTank = o.optBoolean("isFullTank", true),
                    fuelType = FuelType.fromId(o.optString("fuelType", "petrol")),
                    timestampMs = o.optLong("timestampMs", System.currentTimeMillis()),
                    note = o.optString("note", "")
                )
            )
        }

        val maintList = mutableListOf<MaintenanceEntry>()
        val mArr = root.optJSONArray("maintenanceEntries") ?: JSONArray()
        for (i in 0 until mArr.length()) {
            val o = mArr.getJSONObject(i)
            maintList.add(
                MaintenanceEntry(
                    vehicleId = resolveVehicleId(o.optLong("vehicleId", fallbackVehicleId)),
                    title = o.optString("title", "Service").ifBlank { "Service" },
                    category = MaintenanceCategory.fromId(o.optString("category")),
                    cost = o.optDouble("cost", 0.0).let { if (it.isNaN()) 0.0 else it.coerceAtLeast(0.0) },
                    odometerKm = o.optDouble("odometerKm", 0.0).let { if (it.isNaN()) 0.0 else it.coerceAtLeast(0.0) },
                    timestampMs = o.optLong("timestampMs", System.currentTimeMillis()),
                    nextDueKm = if (o.has("nextDueKm") && !o.isNull("nextDueKm")) o.optDouble("nextDueKm").takeIf { !it.isNaN() } else null,
                    nextDueDateMs = if (o.has("nextDueDateMs") && !o.isNull("nextDueDateMs")) o.optLong("nextDueDateMs") else null,
                    notes = o.optString("notes", ""),
                    invoiceNumber = o.optString("invoiceNumber", ""),
                    dealerName = o.optString("dealerName", ""),
                    invoicePath = o.optString("invoiceFileName", "")
                )
            )
        }

        val docList = mutableListOf<VehicleDocument>()
        val dArr = root.optJSONArray("documents") ?: JSONArray()
        for (i in 0 until dArr.length()) {
            val o = dArr.getJSONObject(i)
            docList.add(
                VehicleDocument(
                    vehicleId = resolveVehicleId(o.optLong("vehicleId", fallbackVehicleId)),
                    isShared = o.optBoolean("isShared", false),
                    type = DocumentType.fromId(o.optString("type")),
                    title = o.optString("title", "Document").ifBlank { "Document" },
                    docNumber = o.optString("docNumber", ""),
                    expiryDateMs = if (o.has("expiryDateMs") && !o.isNull("expiryDateMs")) o.optLong("expiryDateMs") else null,
                    filePath = o.optString("fileName", ""),
                    notes = o.optString("notes", ""),
                    updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis())
                )
            )
        }

        val wishSet = mutableSetOf<String>()
        val wArr = root.optJSONArray("wishlistIds")
        if (wArr != null) {
            for (i in 0 until wArr.length()) {
                val id = wArr.optString(i, "").trim()
                if (id.isNotBlank()) wishSet.add(id)
            }
        }

        val placesList = mutableListOf<SavedPlace>()
        val pArr = root.optJSONArray("savedPlaces")
        if (pArr != null) {
            for (i in 0 until pArr.length()) {
                val o = pArr.getJSONObject(i)
                val label = o.optString("label", "").trim()
                val query = o.optString("query", "").trim()
                if (label.isBlank() && query.isBlank()) continue
                placesList.add(
                    SavedPlace(
                        label = label.ifBlank { query },
                        query = query.ifBlank { label },
                        lat = if (o.has("lat") && !o.isNull("lat")) o.optDouble("lat").takeIf { !it.isNaN() } else null,
                        lng = if (o.has("lng") && !o.isNull("lng")) o.optDouble("lng").takeIf { !it.isNaN() } else null
                    )
                )
            }
        }

        val earnList = mutableListOf<EarningsEntry>()
        val eArr = root.optJSONArray("earningsEntries")
        if (eArr != null) {
            for (i in 0 until eArr.length()) {
                val o = eArr.getJSONObject(i)
                val amt = o.optDouble("amountInr", Double.NaN)
                if (amt.isNaN() || amt < 0.0) continue
                earnList.add(
                    EarningsEntry(
                        vehicleId = resolveVehicleId(o.optLong("vehicleId", fallbackVehicleId)),
                        amountInr = amt,
                        distanceKm = o.optDouble("distanceKm", 0.0).let { if (it.isNaN()) 0.0 else it.coerceAtLeast(0.0) },
                        platform = o.optString("platform", ""),
                        timestampMs = o.optLong("timestampMs", System.currentTimeMillis()),
                        note = o.optString("note", "")
                    )
                )
            }
        }

        BackupPayload(
            settings = settings.copy(activeVehicleId = resolveVehicleId(settings.activeVehicleId)),
            vehicles = vehicles,
            fuelEntries = fuelList,
            maintenanceEntries = maintList,
            documents = docList,
            wishlistIds = wishSet,
            savedPlaces = placesList,
            earningsEntries = earnList
        )
    }
}
