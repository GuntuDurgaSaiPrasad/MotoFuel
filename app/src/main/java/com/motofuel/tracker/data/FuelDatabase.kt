package com.motofuel.tracker.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.motofuel.tracker.model.DocumentType
import com.motofuel.tracker.model.EarningsEntry
import com.motofuel.tracker.model.FuelEntry
import com.motofuel.tracker.model.FuelType
import com.motofuel.tracker.model.MaintenanceCategory
import com.motofuel.tracker.model.MaintenanceEntry
import com.motofuel.tracker.model.Vehicle
import com.motofuel.tracker.model.VehicleDocument
import com.motofuel.tracker.model.VehicleType

class FuelDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        createVehiclesTable(db)
        db.execSQL(
            """
            CREATE TABLE $TABLE_ENTRIES (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_VEHICLE_ID INTEGER NOT NULL DEFAULT 1,
                $COL_ODOMETER REAL NOT NULL,
                $COL_LITERS REAL NOT NULL,
                $COL_COST REAL NOT NULL,
                $COL_FULL_TANK INTEGER NOT NULL,
                $COL_FUEL_TYPE TEXT NOT NULL DEFAULT 'petrol',
                $COL_TIMESTAMP INTEGER NOT NULL,
                $COL_NOTE TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_entries_odo ON $TABLE_ENTRIES($COL_ODOMETER)")
        db.execSQL("CREATE INDEX idx_entries_time ON $TABLE_ENTRIES($COL_TIMESTAMP)")
        db.execSQL("CREATE INDEX idx_entries_vehicle ON $TABLE_ENTRIES($COL_VEHICLE_ID)")
        createMaintenanceTable(db)
        createDocumentsTable(db)
        createEarningsTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createMaintenanceTable(db)
        }
        if (oldVersion < 3) {
            safeAddColumn(db, TABLE_MAINTENANCE, "$M_INVOICE_NO TEXT NOT NULL DEFAULT ''")
            safeAddColumn(db, TABLE_MAINTENANCE, "$M_DEALER TEXT NOT NULL DEFAULT ''")
            safeAddColumn(db, TABLE_MAINTENANCE, "$M_INVOICE_PATH TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 4) {
            createVehiclesTable(db)
            safeAddColumn(db, TABLE_ENTRIES, "$COL_VEHICLE_ID INTEGER NOT NULL DEFAULT 1")
            safeAddColumn(db, TABLE_ENTRIES, "$COL_FUEL_TYPE TEXT NOT NULL DEFAULT 'petrol'")
            safeAddColumn(db, TABLE_MAINTENANCE, "$M_VEHICLE_ID INTEGER NOT NULL DEFAULT 1")
            try {
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_entries_vehicle ON $TABLE_ENTRIES($COL_VEHICLE_ID)")
            } catch (_: Exception) {}
        }
        if (oldVersion < 5) {
            createDocumentsTable(db)
        }
        if (oldVersion < 6) {
            safeAddColumn(db, TABLE_VEHICLES, "$V_REG_NO TEXT NOT NULL DEFAULT ''")
            safeAddColumn(db, TABLE_VEHICLES, "$V_SERVICE_DAYS INTEGER NOT NULL DEFAULT 180")
            safeAddColumn(db, TABLE_VEHICLES, "$V_LAST_SERVICE_DATE INTEGER")
        }
        if (oldVersion < 7) {
            safeAddColumn(db, TABLE_VEHICLES, "$V_IS_COMMERCIAL INTEGER NOT NULL DEFAULT 0")
            safeAddColumn(db, TABLE_VEHICLES, "$V_MAINT_RESERVE REAL NOT NULL DEFAULT 0.4")
            createEarningsTable(db)
        }
    }

    private fun createEarningsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_EARNINGS (
                $E_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $E_VEHICLE_ID INTEGER NOT NULL DEFAULT 1,
                $E_AMOUNT REAL NOT NULL,
                $E_DISTANCE REAL NOT NULL DEFAULT 0.0,
                $E_PLATFORM TEXT NOT NULL DEFAULT '',
                $E_TIMESTAMP INTEGER NOT NULL,
                $E_NOTE TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_earnings_vehicle ON $TABLE_EARNINGS($E_VEHICLE_ID)")
    }

    private fun createDocumentsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_DOCUMENTS (
                $D_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $D_VEHICLE_ID INTEGER NOT NULL DEFAULT 1,
                $D_IS_SHARED INTEGER NOT NULL DEFAULT 0,
                $D_TYPE TEXT NOT NULL,
                $D_TITLE TEXT NOT NULL,
                $D_NUMBER TEXT NOT NULL DEFAULT '',
                $D_EXPIRY INTEGER,
                $D_FILE_PATH TEXT NOT NULL DEFAULT '',
                $D_NOTES TEXT NOT NULL DEFAULT '',
                $D_UPDATED_AT INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_docs_vehicle ON $TABLE_DOCUMENTS($D_VEHICLE_ID)")
    }

    private fun safeAddColumn(db: SQLiteDatabase, table: String, columnDef: String) {
        try {
            db.execSQL("ALTER TABLE $table ADD COLUMN $columnDef")
        } catch (_: Exception) {
            // Already exists
        }
    }

    private fun createVehiclesTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_VEHICLES (
                $V_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $V_NAME TEXT NOT NULL,
                $V_TYPE TEXT NOT NULL DEFAULT 'bike',
                $V_DEFAULT_FUEL TEXT NOT NULL DEFAULT 'petrol',
                $V_TANK_CAP REAL NOT NULL DEFAULT 14.0,
                $V_LOW_FUEL_KM REAL NOT NULL DEFAULT 60.0,
                $V_CURRENT_ODO REAL NOT NULL DEFAULT 0.0,
                $V_SERVICE_INTERVAL REAL NOT NULL DEFAULT 6000.0,
                $V_LAST_SERVICE_ODO REAL NOT NULL DEFAULT 0.0,
                $V_REG_NO TEXT NOT NULL DEFAULT '',
                $V_SERVICE_DAYS INTEGER NOT NULL DEFAULT 180,
                $V_LAST_SERVICE_DATE INTEGER,
                $V_IS_COMMERCIAL INTEGER NOT NULL DEFAULT 0,
                $V_MAINT_RESERVE REAL NOT NULL DEFAULT 0.4
            )
            """.trimIndent()
        )
    }

    private fun createMaintenanceTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_MAINTENANCE (
                $M_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $M_VEHICLE_ID INTEGER NOT NULL DEFAULT 1,
                $M_TITLE TEXT NOT NULL,
                $M_CATEGORY TEXT NOT NULL,
                $M_COST REAL NOT NULL,
                $M_ODOMETER REAL NOT NULL,
                $M_TIMESTAMP INTEGER NOT NULL,
                $M_NEXT_DUE_KM REAL,
                $M_NEXT_DUE_DATE INTEGER,
                $M_NOTES TEXT NOT NULL DEFAULT '',
                $M_INVOICE_NO TEXT NOT NULL DEFAULT '',
                $M_DEALER TEXT NOT NULL DEFAULT '',
                $M_INVOICE_PATH TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_maint_time ON $TABLE_MAINTENANCE($M_TIMESTAMP)")
    }

    // --- Vehicles ---
    fun getAllVehicles(): List<Vehicle> {
        val result = mutableListOf<Vehicle>()
        readableDatabase.query(TABLE_VEHICLES, null, null, null, null, null, "$V_ID ASC").use { c ->
            val idIdx = c.getColumnIndexOrThrow(V_ID)
            val nameIdx = c.getColumnIndexOrThrow(V_NAME)
            val typeIdx = c.getColumnIndexOrThrow(V_TYPE)
            val fuelIdx = c.getColumnIndexOrThrow(V_DEFAULT_FUEL)
            val tankIdx = c.getColumnIndexOrThrow(V_TANK_CAP)
            val lowIdx = c.getColumnIndexOrThrow(V_LOW_FUEL_KM)
            val odoIdx = c.getColumnIndexOrThrow(V_CURRENT_ODO)
            val svcIntIdx = c.getColumnIndexOrThrow(V_SERVICE_INTERVAL)
            val lastSvcIdx = c.getColumnIndexOrThrow(V_LAST_SERVICE_ODO)
            val regIdx = c.getColumnIndex(V_REG_NO)
            val svcDaysIdx = c.getColumnIndex(V_SERVICE_DAYS)
            val lastSvcDateIdx = c.getColumnIndex(V_LAST_SERVICE_DATE)
            val commIdx = c.getColumnIndex(V_IS_COMMERCIAL)
            val resIdx = c.getColumnIndex(V_MAINT_RESERVE)

            while (c.moveToNext()) {
                result.add(
                    Vehicle(
                        id = c.getLong(idIdx),
                        name = c.getString(nameIdx) ?: "My Vehicle",
                        type = VehicleType.fromId(c.getString(typeIdx)),
                        defaultFuelType = FuelType.fromId(c.getString(fuelIdx)),
                        tankCapacityL = c.getDouble(tankIdx),
                        lowFuelWarningKm = c.getDouble(lowIdx),
                        currentOdometerKm = c.getDouble(odoIdx),
                        serviceIntervalKm = c.getDouble(svcIntIdx),
                        lastServiceOdometerKm = c.getDouble(lastSvcIdx),
                        registrationNumber = if (regIdx >= 0) c.getString(regIdx).orEmpty() else "",
                        serviceIntervalDays = if (svcDaysIdx >= 0) c.getInt(svcDaysIdx) else 180,
                        lastServiceDateMs = if (lastSvcDateIdx >= 0 && !c.isNull(lastSvcDateIdx)) c.getLong(lastSvcDateIdx) else null,
                        isCommercial = commIdx >= 0 && c.getInt(commIdx) == 1,
                        maintReservePerKm = if (resIdx >= 0) c.getDouble(resIdx).coerceIn(0.0, 20.0) else 0.4
                    )
                )
            }
        }
        return result
    }

    fun insertVehicle(v: Vehicle): Long {
        val cv = vehicleValues(v).apply {
            if (v.id > 0L) put(V_ID, v.id)
        }
        return writableDatabase.insert(TABLE_VEHICLES, null, cv)
    }

    fun updateVehicle(v: Vehicle) {
        writableDatabase.update(TABLE_VEHICLES, vehicleValues(v), "$V_ID = ?", arrayOf(v.id.toString()))
    }

    fun deleteVehicle(id: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_ENTRIES, "$COL_VEHICLE_ID = ?", arrayOf(id.toString()))
            db.delete(TABLE_MAINTENANCE, "$M_VEHICLE_ID = ?", arrayOf(id.toString()))
            db.delete(TABLE_DOCUMENTS, "$D_VEHICLE_ID = ? AND $D_IS_SHARED = 0", arrayOf(id.toString()))
            db.delete(TABLE_EARNINGS, "$E_VEHICLE_ID = ?", arrayOf(id.toString()))
            db.delete(TABLE_VEHICLES, "$V_ID = ?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun vehicleValues(v: Vehicle) = ContentValues().apply {
        put(V_NAME, v.name.trim().ifBlank { "My Vehicle" })
        put(V_TYPE, v.type.id)
        put(V_DEFAULT_FUEL, v.defaultFuelType.id)
        put(V_TANK_CAP, v.tankCapacityL.coerceAtLeast(1.0))
        put(V_LOW_FUEL_KM, v.lowFuelWarningKm.coerceAtLeast(10.0))
        put(V_CURRENT_ODO, v.currentOdometerKm.coerceAtLeast(0.0))
        put(V_SERVICE_INTERVAL, v.serviceIntervalKm.coerceAtLeast(100.0))
        put(V_LAST_SERVICE_ODO, v.lastServiceOdometerKm.coerceAtLeast(0.0))
        put(V_REG_NO, v.registrationNumber.trim().uppercase())
        put(V_SERVICE_DAYS, v.serviceIntervalDays.coerceIn(0, 3650))
        if (v.lastServiceDateMs != null) put(V_LAST_SERVICE_DATE, v.lastServiceDateMs) else putNull(V_LAST_SERVICE_DATE)
        put(V_IS_COMMERCIAL, if (v.isCommercial) 1 else 0)
        put(V_MAINT_RESERVE, v.maintReservePerKm.coerceIn(0.0, 20.0))
    }

    // --- Fuel entries ---
    fun getAllEntries(vehicleId: Long? = null): List<FuelEntry> {
        val result = mutableListOf<FuelEntry>()
        val sel = if (vehicleId != null) "$COL_VEHICLE_ID = ?" else null
        val args = if (vehicleId != null) arrayOf(vehicleId.toString()) else null
        readableDatabase.query(
            TABLE_ENTRIES, null, sel, args, null, null, "$COL_ODOMETER DESC, $COL_TIMESTAMP DESC"
        ).use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(COL_ID)
            val vIdx = cursor.getColumnIndexOrThrow(COL_VEHICLE_ID)
            val odoIdx = cursor.getColumnIndexOrThrow(COL_ODOMETER)
            val litIdx = cursor.getColumnIndexOrThrow(COL_LITERS)
            val costIdx = cursor.getColumnIndexOrThrow(COL_COST)
            val fullIdx = cursor.getColumnIndexOrThrow(COL_FULL_TANK)
            val fuelIdx = cursor.getColumnIndexOrThrow(COL_FUEL_TYPE)
            val timeIdx = cursor.getColumnIndexOrThrow(COL_TIMESTAMP)
            val noteIdx = cursor.getColumnIndexOrThrow(COL_NOTE)

            while (cursor.moveToNext()) {
                result.add(
                    FuelEntry(
                        id = cursor.getLong(idIdx),
                        vehicleId = cursor.getLong(vIdx),
                        odometerKm = cursor.getDouble(odoIdx),
                        liters = cursor.getDouble(litIdx),
                        totalCost = cursor.getDouble(costIdx),
                        isFullTank = cursor.getInt(fullIdx) == 1,
                        fuelType = FuelType.fromId(cursor.getString(fuelIdx)),
                        timestampMs = cursor.getLong(timeIdx),
                        note = cursor.getString(noteIdx) ?: ""
                    )
                )
            }
        }
        return result
    }

    fun insertEntry(entry: FuelEntry): Long = writableDatabase.insert(TABLE_ENTRIES, null, entryValues(entry))

    fun updateEntry(entry: FuelEntry) {
        writableDatabase.update(TABLE_ENTRIES, entryValues(entry), "$COL_ID = ?", arrayOf(entry.id.toString()))
    }

    fun deleteEntry(id: Long) {
        writableDatabase.delete(TABLE_ENTRIES, "$COL_ID = ?", arrayOf(id.toString()))
    }

    private fun entryValues(entry: FuelEntry) = ContentValues().apply {
        put(COL_VEHICLE_ID, entry.vehicleId.coerceAtLeast(1L))
        put(COL_ODOMETER, entry.odometerKm)
        put(COL_LITERS, entry.liters)
        put(COL_COST, entry.totalCost)
        put(COL_FULL_TANK, if (entry.isFullTank) 1 else 0)
        put(COL_FUEL_TYPE, entry.fuelType.id)
        put(COL_TIMESTAMP, entry.timestampMs)
        put(COL_NOTE, entry.note.trim())
    }

    // --- Maintenance ---
    fun getAllMaintenance(vehicleId: Long? = null): List<MaintenanceEntry> {
        val result = mutableListOf<MaintenanceEntry>()
        val sel = if (vehicleId != null) "$M_VEHICLE_ID = ?" else null
        val args = if (vehicleId != null) arrayOf(vehicleId.toString()) else null
        readableDatabase.query(TABLE_MAINTENANCE, null, sel, args, null, null, "$M_TIMESTAMP DESC").use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(M_ID)
            val vIdx = cursor.getColumnIndexOrThrow(M_VEHICLE_ID)
            val titleIdx = cursor.getColumnIndexOrThrow(M_TITLE)
            val catIdx = cursor.getColumnIndexOrThrow(M_CATEGORY)
            val costIdx = cursor.getColumnIndexOrThrow(M_COST)
            val odoIdx = cursor.getColumnIndexOrThrow(M_ODOMETER)
            val timeIdx = cursor.getColumnIndexOrThrow(M_TIMESTAMP)
            val dueKmIdx = cursor.getColumnIndexOrThrow(M_NEXT_DUE_KM)
            val dueDateIdx = cursor.getColumnIndexOrThrow(M_NEXT_DUE_DATE)
            val notesIdx = cursor.getColumnIndexOrThrow(M_NOTES)
            val invNoIdx = cursor.getColumnIndexOrThrow(M_INVOICE_NO)
            val dealerIdx = cursor.getColumnIndexOrThrow(M_DEALER)
            val invPathIdx = cursor.getColumnIndexOrThrow(M_INVOICE_PATH)

            while (cursor.moveToNext()) {
                result.add(
                    MaintenanceEntry(
                        id = cursor.getLong(idIdx),
                        vehicleId = cursor.getLong(vIdx),
                        title = cursor.getString(titleIdx) ?: "",
                        category = MaintenanceCategory.fromId(cursor.getString(catIdx)),
                        cost = cursor.getDouble(costIdx),
                        odometerKm = cursor.getDouble(odoIdx),
                        timestampMs = cursor.getLong(timeIdx),
                        nextDueKm = if (cursor.isNull(dueKmIdx)) null else cursor.getDouble(dueKmIdx),
                        nextDueDateMs = if (cursor.isNull(dueDateIdx)) null else cursor.getLong(dueDateIdx),
                        notes = cursor.getString(notesIdx) ?: "",
                        invoiceNumber = cursor.getString(invNoIdx) ?: "",
                        dealerName = cursor.getString(dealerIdx) ?: "",
                        invoicePath = cursor.getString(invPathIdx) ?: ""
                    )
                )
            }
        }
        return result
    }

    fun insertMaintenance(entry: MaintenanceEntry): Long =
        writableDatabase.insert(TABLE_MAINTENANCE, null, maintenanceContentValues(entry))

    fun updateMaintenance(entry: MaintenanceEntry) {
        writableDatabase.update(TABLE_MAINTENANCE, maintenanceContentValues(entry), "$M_ID = ?", arrayOf(entry.id.toString()))
    }

    fun deleteMaintenance(id: Long) {
        writableDatabase.delete(TABLE_MAINTENANCE, "$M_ID = ?", arrayOf(id.toString()))
    }

    private fun maintenanceContentValues(entry: MaintenanceEntry) = ContentValues().apply {
        put(M_VEHICLE_ID, entry.vehicleId.coerceAtLeast(1L))
        put(M_TITLE, entry.title.trim())
        put(M_CATEGORY, entry.category.id)
        put(M_COST, entry.cost)
        put(M_ODOMETER, entry.odometerKm)
        put(M_TIMESTAMP, entry.timestampMs)
        if (entry.nextDueKm != null) put(M_NEXT_DUE_KM, entry.nextDueKm) else putNull(M_NEXT_DUE_KM)
        if (entry.nextDueDateMs != null) put(M_NEXT_DUE_DATE, entry.nextDueDateMs) else putNull(M_NEXT_DUE_DATE)
        put(M_NOTES, entry.notes.trim())
        put(M_INVOICE_NO, entry.invoiceNumber.trim())
        put(M_DEALER, entry.dealerName.trim())
        put(M_INVOICE_PATH, entry.invoicePath.trim())
    }

    // --- Documents ---
    fun getDocuments(vehicleId: Long? = null): List<VehicleDocument> {
        val result = mutableListOf<VehicleDocument>()
        val sel = if (vehicleId != null) "$D_VEHICLE_ID = ? OR $D_IS_SHARED = 1" else null
        val args = if (vehicleId != null) arrayOf(vehicleId.toString()) else null
        readableDatabase.query(TABLE_DOCUMENTS, null, sel, args, null, null, "$D_UPDATED_AT DESC").use { c ->
            val idIdx = c.getColumnIndexOrThrow(D_ID)
            val vIdx = c.getColumnIndexOrThrow(D_VEHICLE_ID)
            val sharedIdx = c.getColumnIndexOrThrow(D_IS_SHARED)
            val typeIdx = c.getColumnIndexOrThrow(D_TYPE)
            val titleIdx = c.getColumnIndexOrThrow(D_TITLE)
            val numIdx = c.getColumnIndexOrThrow(D_NUMBER)
            val expIdx = c.getColumnIndexOrThrow(D_EXPIRY)
            val fileIdx = c.getColumnIndexOrThrow(D_FILE_PATH)
            val notesIdx = c.getColumnIndexOrThrow(D_NOTES)
            val updIdx = c.getColumnIndexOrThrow(D_UPDATED_AT)

            while (c.moveToNext()) {
                result.add(
                    VehicleDocument(
                        id = c.getLong(idIdx),
                        vehicleId = c.getLong(vIdx),
                        isShared = c.getInt(sharedIdx) == 1,
                        type = DocumentType.fromId(c.getString(typeIdx)),
                        title = c.getString(titleIdx) ?: "",
                        docNumber = c.getString(numIdx) ?: "",
                        expiryDateMs = if (c.isNull(expIdx)) null else c.getLong(expIdx),
                        filePath = c.getString(fileIdx) ?: "",
                        notes = c.getString(notesIdx) ?: "",
                        updatedAtMs = c.getLong(updIdx)
                    )
                )
            }
        }
        return result
    }

    fun insertDocument(doc: VehicleDocument): Long = writableDatabase.insert(TABLE_DOCUMENTS, null, documentValues(doc))

    fun updateDocument(doc: VehicleDocument) {
        writableDatabase.update(TABLE_DOCUMENTS, documentValues(doc), "$D_ID = ?", arrayOf(doc.id.toString()))
    }

    fun deleteDocument(id: Long) {
        writableDatabase.delete(TABLE_DOCUMENTS, "$D_ID = ?", arrayOf(id.toString()))
    }

    private fun documentValues(doc: VehicleDocument) = ContentValues().apply {
        put(D_VEHICLE_ID, doc.vehicleId.coerceAtLeast(1L))
        put(D_IS_SHARED, if (doc.isShared) 1 else 0)
        put(D_TYPE, doc.type.id)
        put(D_TITLE, doc.title.trim().ifBlank { doc.type.label })
        put(D_NUMBER, doc.docNumber.trim())
        if (doc.expiryDateMs != null) put(D_EXPIRY, doc.expiryDateMs) else putNull(D_EXPIRY)
        put(D_FILE_PATH, doc.filePath.trim())
        put(D_NOTES, doc.notes.trim())
        put(D_UPDATED_AT, doc.updatedAtMs)
    }

    // --- Earnings (Gig / Commercial mode) ---
    fun getAllEarnings(vehicleId: Long? = null): List<EarningsEntry> {
        val result = mutableListOf<EarningsEntry>()
        val sel = if (vehicleId != null) "$E_VEHICLE_ID = ?" else null
        val args = if (vehicleId != null) arrayOf(vehicleId.toString()) else null
        readableDatabase.query(TABLE_EARNINGS, null, sel, args, null, null, "$E_TIMESTAMP DESC").use { c ->
            val idIdx = c.getColumnIndexOrThrow(E_ID)
            val vIdx = c.getColumnIndexOrThrow(E_VEHICLE_ID)
            val amtIdx = c.getColumnIndexOrThrow(E_AMOUNT)
            val distIdx = c.getColumnIndexOrThrow(E_DISTANCE)
            val platIdx = c.getColumnIndexOrThrow(E_PLATFORM)
            val timeIdx = c.getColumnIndexOrThrow(E_TIMESTAMP)
            val noteIdx = c.getColumnIndexOrThrow(E_NOTE)

            while (c.moveToNext()) {
                result.add(
                    EarningsEntry(
                        id = c.getLong(idIdx),
                        vehicleId = c.getLong(vIdx),
                        amountInr = c.getDouble(amtIdx),
                        distanceKm = c.getDouble(distIdx),
                        platform = c.getString(platIdx).orEmpty(),
                        timestampMs = c.getLong(timeIdx),
                        note = c.getString(noteIdx).orEmpty()
                    )
                )
            }
        }
        return result
    }

    fun insertEarnings(e: EarningsEntry): Long = writableDatabase.insert(TABLE_EARNINGS, null, earningsValues(e))

    fun updateEarnings(e: EarningsEntry) {
        writableDatabase.update(TABLE_EARNINGS, earningsValues(e), "$E_ID = ?", arrayOf(e.id.toString()))
    }

    fun deleteEarnings(id: Long) {
        writableDatabase.delete(TABLE_EARNINGS, "$E_ID = ?", arrayOf(id.toString()))
    }

    private fun earningsValues(e: EarningsEntry) = ContentValues().apply {
        put(E_VEHICLE_ID, e.vehicleId.coerceAtLeast(1L))
        put(E_AMOUNT, e.amountInr.coerceAtLeast(0.0))
        put(E_DISTANCE, e.distanceKm.coerceAtLeast(0.0))
        put(E_PLATFORM, e.platform.trim())
        put(E_TIMESTAMP, e.timestampMs)
        put(E_NOTE, e.note.trim())
    }

    fun replaceAll(
        vehicles: List<Vehicle>,
        fuelEntries: List<FuelEntry>,
        maintenanceEntries: List<MaintenanceEntry>,
        documents: List<VehicleDocument> = emptyList(),
        earningsEntries: List<EarningsEntry> = emptyList()
    ) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_ENTRIES, null, null)
            db.delete(TABLE_MAINTENANCE, null, null)
            db.delete(TABLE_DOCUMENTS, null, null)
            db.delete(TABLE_EARNINGS, null, null)
            db.delete(TABLE_VEHICLES, null, null)

            vehicles.forEach { v ->
                val cv = vehicleValues(v).apply { if (v.id > 0L) put(V_ID, v.id) }
                db.insert(TABLE_VEHICLES, null, cv)
            }
            fuelEntries.forEach { entry ->
                db.insert(TABLE_ENTRIES, null, entryValues(entry))
            }
            maintenanceEntries.forEach { entry ->
                db.insert(TABLE_MAINTENANCE, null, maintenanceContentValues(entry))
            }
            documents.forEach { doc ->
                db.insert(TABLE_DOCUMENTS, null, documentValues(doc))
            }
            earningsEntries.forEach { e ->
                db.insert(TABLE_EARNINGS, null, earningsValues(e))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clearVehicleData(vehicleId: Long) {
        writableDatabase.delete(TABLE_ENTRIES, "$COL_VEHICLE_ID = ?", arrayOf(vehicleId.toString()))
        writableDatabase.delete(TABLE_MAINTENANCE, "$M_VEHICLE_ID = ?", arrayOf(vehicleId.toString()))
    }

    fun isInvoicePathUsed(path: String): Boolean {
        if (path.isBlank()) return false
        readableDatabase.rawQuery(
            "SELECT 1 FROM $TABLE_MAINTENANCE WHERE $M_INVOICE_PATH = ? LIMIT 1",
            arrayOf(path)
        ).use { c -> return c.moveToFirst() }
    }

    fun isDocumentPathUsed(path: String): Boolean {
        if (path.isBlank()) return false
        readableDatabase.rawQuery(
            "SELECT 1 FROM $TABLE_DOCUMENTS WHERE $D_FILE_PATH = ? LIMIT 1",
            arrayOf(path)
        ).use { c -> return c.moveToFirst() }
    }

    companion object {
        private const val DB_NAME = "motofuel.db"
        private const val DB_VERSION = 7

        private const val TABLE_VEHICLES = "vehicles"
        private const val V_ID = "id"
        private const val V_NAME = "name"
        private const val V_TYPE = "type"
        private const val V_DEFAULT_FUEL = "default_fuel"
        private const val V_TANK_CAP = "tank_cap_l"
        private const val V_LOW_FUEL_KM = "low_fuel_km"
        private const val V_CURRENT_ODO = "current_odo_km"
        private const val V_SERVICE_INTERVAL = "service_interval_km"
        private const val V_LAST_SERVICE_ODO = "last_service_odo_km"
        private const val V_REG_NO = "registration_number"
        private const val V_SERVICE_DAYS = "service_interval_days"
        private const val V_LAST_SERVICE_DATE = "last_service_date_ms"
        private const val V_IS_COMMERCIAL = "is_commercial"
        private const val V_MAINT_RESERVE = "maint_reserve_per_km"

        private const val TABLE_ENTRIES = "fuel_entries"
        private const val COL_ID = "id"
        private const val COL_VEHICLE_ID = "vehicle_id"
        private const val COL_ODOMETER = "odometer_km"
        private const val COL_LITERS = "liters"
        private const val COL_COST = "total_cost"
        private const val COL_FULL_TANK = "is_full_tank"
        private const val COL_FUEL_TYPE = "fuel_type"
        private const val COL_TIMESTAMP = "timestamp_ms"
        private const val COL_NOTE = "note"

        private const val TABLE_MAINTENANCE = "maintenance_logs"
        private const val M_ID = "id"
        private const val M_VEHICLE_ID = "vehicle_id"
        private const val M_TITLE = "title"
        private const val M_CATEGORY = "category"
        private const val M_COST = "cost"
        private const val M_ODOMETER = "odometer_km"
        private const val M_TIMESTAMP = "timestamp_ms"
        private const val M_NEXT_DUE_KM = "next_due_km"
        private const val M_NEXT_DUE_DATE = "next_due_date_ms"
        private const val M_NOTES = "notes"
        private const val M_INVOICE_NO = "invoice_number"
        private const val M_DEALER = "dealer_name"
        private const val M_INVOICE_PATH = "invoice_path"

        private const val TABLE_DOCUMENTS = "vehicle_documents"
        private const val D_ID = "id"
        private const val D_VEHICLE_ID = "vehicle_id"
        private const val D_IS_SHARED = "is_shared"
        private const val D_TYPE = "doc_type"
        private const val D_TITLE = "title"
        private const val D_NUMBER = "doc_number"
        private const val D_EXPIRY = "expiry_date_ms"
        private const val D_FILE_PATH = "file_path"
        private const val D_NOTES = "notes"
        private const val D_UPDATED_AT = "updated_at_ms"

        private const val TABLE_EARNINGS = "earnings_entries"
        private const val E_ID = "id"
        private const val E_VEHICLE_ID = "vehicle_id"
        private const val E_AMOUNT = "amount_inr"
        private const val E_DISTANCE = "distance_km"
        private const val E_PLATFORM = "platform"
        private const val E_TIMESTAMP = "timestamp_ms"
        private const val E_NOTE = "note"
    }
}
