package com.motofuel.tracker.model

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class VehicleType(val id: String, val label: String, val defaultIntervalKm: Double, val defaultTankL: Double) {
    BIKE("bike", "Bike", 6000.0, 12.0),
    SCOOTER("scooter", "Scooter", 4000.0, 5.5),
    CAR("car", "Car", 10000.0, 40.0);

    val allowedPowertrains: List<FuelType>
        get() = when (this) {
            BIKE, SCOOTER -> listOf(FuelType.PETROL, FuelType.EV)
            CAR -> listOf(FuelType.PETROL, FuelType.DIESEL, FuelType.HYBRID, FuelType.EV, FuelType.CNG)
        }

    companion object {
        fun fromId(id: String?): VehicleType = entries.firstOrNull { it.id == id } ?: BIKE
    }
}

enum class FuelType(val id: String, val label: String) {
    PETROL("petrol", "Petrol"),
    PREMIUM("premium", "XP95 / Prem"),
    DIESEL("diesel", "Diesel"),
    HYBRID("hybrid", "Hybrid"),
    EV("ev", "EV"),
    CNG("cng", "CNG"),
    E20("e20", "E20");

    val isElectric: Boolean get() = this == EV
    val quantityUnit: String
        get() = when (this) {
            EV -> "kWh"
            CNG -> "kg"
            else -> "L"
        }
    val efficiencyUnit: String
        get() = when (this) {
            EV -> "km/kWh"
            CNG -> "km/kg"
            else -> "km/L"
        }
    val capacityLabel: String
        get() = when (this) {
            EV -> "Battery (kWh)"
            CNG -> "Tank Size (kg)"
            else -> "Tank Size (L)"
        }
    val priceLabel: String
        get() = when (this) {
            EV -> "Rate (₹/kWh)"
            CNG -> "Rate (₹/kg)"
            else -> "Price per Liter (₹/L)"
        }
    val actionLabel: String get() = if (this == EV) "+ Charge" else "+ Fill"

    companion object {
        fun fromId(id: String?): FuelType = entries.firstOrNull { it.id == id } ?: PETROL
    }
}

data class Vehicle(
    val id: Long = 0L,
    val name: String = "My Vehicle",
    val type: VehicleType = VehicleType.BIKE,
    val defaultFuelType: FuelType = FuelType.PETROL,
    val tankCapacityL: Double = 14.0,
    val lowFuelWarningKm: Double = 60.0,
    val currentOdometerKm: Double = 0.0,
    val serviceIntervalKm: Double = 6000.0,
    val lastServiceOdometerKm: Double = 0.0,
    val registrationNumber: String = "",
    val serviceIntervalDays: Int = 180,
    val lastServiceDateMs: Long? = null,
    val isCommercial: Boolean = false,
    val maintReservePerKm: Double = 0.40
)

data class EarningsEntry(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val amountInr: Double,
    val distanceKm: Double = 0.0,
    val platform: String = "",
    val timestampMs: Long = System.currentTimeMillis(),
    val note: String = ""
)

data class FuelEntry(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val odometerKm: Double,
    val liters: Double,
    val totalCost: Double,
    val isFullTank: Boolean = true,
    val fuelType: FuelType = FuelType.PETROL,
    val timestampMs: Long = System.currentTimeMillis(),
    val note: String = ""
) {
    val pricePerLiter: Double
        get() = if (liters > 0.0) totalCost / liters else 0.0

    val localDate: LocalDate
        get() = Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).toLocalDate()

    val yearMonth: YearMonth
        get() = YearMonth.from(localDate)
}

enum class MaintenanceCategory(val id: String, val label: String, val defaultIntervalKm: Double? = null, val defaultIntervalDays: Long? = null) {
    OIL("oil", "Oil Change", 6000.0, 180L),
    CHAIN("chain", "Chain Lube", 500.0, 30L),
    BRAKES("brakes", "Brake Pads", 8000.0, null),
    FILTER("filter", "Air Filter", 6000.0, 365L),
    TIRES("tires", "Tires", 15000.0, null),
    SERVICE("service", "General Service", 6000.0, 180L),
    INSURANCE("insurance", "Insurance", null, 365L),
    PUC("puc", "PUC / Reg", null, 180L),
    OTHER("other", "Other", null, null);

    companion object {
        fun fromId(id: String?): MaintenanceCategory = entries.firstOrNull { it.id == id } ?: OTHER
    }
}

data class MaintenanceEntry(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val title: String,
    val category: MaintenanceCategory = MaintenanceCategory.SERVICE,
    val cost: Double = 0.0,
    val odometerKm: Double = 0.0,
    val timestampMs: Long = System.currentTimeMillis(),
    val nextDueKm: Double? = null,
    val nextDueDateMs: Long? = null,
    val notes: String = "",
    val invoiceNumber: String = "",
    val dealerName: String = "",
    val invoicePath: String = ""
)

enum class DocumentType(val id: String, val label: String, val defaultShared: Boolean = false) {
    RC("rc", "RC", false),
    DL("dl", "DL", true),
    INSURANCE("insurance", "Insurance", false),
    PUC("puc", "PUC", false),
    WARRANTY("warranty", "Warranty", false),
    INVOICE("invoice", "Purchase Invoice", false),
    OTHER("other", "Other", false);

    companion object {
        fun fromId(id: String?): DocumentType = entries.firstOrNull { it.id == id } ?: OTHER
    }
}

data class VehicleDocument(
    val id: Long = 0L,
    val vehicleId: Long = 1L,
    val isShared: Boolean = false,
    val type: DocumentType = DocumentType.RC,
    val title: String = "RC",
    val docNumber: String = "",
    val expiryDateMs: Long? = null,
    val filePath: String = "",
    val notes: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

enum class AppTheme(val id: String, val label: String) {
    TITANIUM("titanium", "Titanium Frost"),
    RALLY("rally", "Rally Dakar"),
    CYBER("cyber", "Cyber Neon"),
    STEALTH("stealth", "Stealth Matte");

    companion object {
        fun fromId(id: String?): AppTheme = entries.firstOrNull { it.id == id } ?: TITANIUM
    }
}

data class BikeSettings(
    val bikeName: String = "My Vehicle",
    val currencySymbol: String = "₹",
    val tankCapacityL: Double = 14.0,
    val lowFuelWarningKm: Double = 60.0,
    val currentOdometerKm: Double = 0.0,
    val serviceIntervalKm: Double = 6000.0,
    val lastServiceOdometerKm: Double = 0.0,
    val theme: AppTheme = AppTheme.TITANIUM,
    val widgetOpacityPercent: Int = 100,
    val notificationsEnabled: Boolean = true,
    val activeVehicleId: Long = 1L,
    val docsLockEnabled: Boolean = false,
    val docsGridView: Boolean = false,
    val onboardingDone: Boolean = false,
    val lastBackupMs: Long? = null,
    val serviceIntervalDays: Int = 0,
    val lastServiceDateMs: Long? = null
)

data class TankSegment(
    val entry: FuelEntry,
    val distanceKm: Double,
    val fuelConsumedL: Double,
    val mileageKmPerL: Double,
    val costPerKm: Double,
    val isExactFullToFull: Boolean,
    val fuelType: FuelType = entry.fuelType
)

data class MonthSummary(
    val yearMonth: YearMonth,
    val totalSpend: Double,
    val totalLiters: Double,
    val totalDistanceKm: Double,
    val avgMileageKmPerL: Double?,
    val fillCount: Int,
    val unit: String = "L"
)

enum class AlertStatus {
    GOOD,
    LOW_FUEL,
    SERVICE_DUE,
    SERVICE_OVERDUE,
    NO_DATA
}

data class FuelStats(
    val entryCount: Int,
    val lastTankMileageKmPerL: Double?,
    val lastTankIsEstimated: Boolean,
    val overallAvgMileageKmPerL: Double?,
    val overallIsEstimated: Boolean,
    val mileageDeltaVsAvg: Double?,
    val bestTankMileageKmPerL: Double?,
    val worstTankMileageKmPerL: Double?,
    val monthlySpend: Double,
    val monthlyLiters: Double,
    val monthlyDistanceKm: Double,
    val costPerKm: Double?,
    val totalCostPerKm: Double?,
    val avgPricePerLiter: Double?,
    val lastPricePerLiter: Double?,
    val avgKmPerDay: Double?,
    val estimatedDaysLeft: Int?,
    val lifetimeDistanceKm: Double,
    val lifetimeFuelSpend: Double,
    val lifetimeMaintenanceSpend: Double,
    val currentOdometerKm: Double,
    val lastFillOdometerKm: Double?,
    val estimatedFuelRemainingL: Double?,
    val estimatedRangeKm: Double?,
    val rangeFraction: Float,
    val kmToService: Double,
    val nextServiceOdometerKm: Double,
    val daysToService: Long? = null,
    val isLowFuel: Boolean,
    val isServiceDueSoon: Boolean,
    val isServiceOverdue: Boolean,
    val dueMaintenanceCount: Int,
    val overdueMaintenanceCount: Int,
    val status: AlertStatus,
    val segments: List<TankSegment>,
    val monthlySummaries: List<MonthSummary>,
    val lastFillTimestampMs: Long?,
    val fuelTypeAverages: Map<FuelType, Double> = emptyMap()
)

object Formatters {
    private val symbols = DecimalFormatSymbols(Locale.US)
    private val oneDec = DecimalFormat("0.0", symbols)
    private val twoDec = DecimalFormat("0.00", symbols)
    private val threeDec = DecimalFormat("0.000", symbols)
    private val intFmt = DecimalFormat("#,##0", symbols)
    private val dateFmt = DateTimeFormatter.ofPattern("dd MMM", Locale.US)
    private val dateYearFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US)
    private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
    private val shortMonthFmt = DateTimeFormatter.ofPattern("MMM", Locale.US)

    fun mileage(value: Double?): String = if (value == null || value <= 0.0 || value.isNaN()) "—" else oneDec.format(value)

    fun mileageWithUnit(value: Double?): String =
        if (value == null || value <= 0.0 || value.isNaN()) "— km/L" else "${oneDec.format(value)} km/L"

    fun signedDelta(value: Double?): String {
        if (value == null || value.isNaN()) return ""
        val sign = if (value >= 0.0) "+" else ""
        return "$sign${oneDec.format(value)}"
    }

    fun money(amount: Double, symbol: String): String = "$symbol${twoDec.format(amount)}"

    fun moneyCompact(amount: Double, symbol: String): String =
        if (amount >= 100.0) "$symbol${intFmt.format(amount)}" else "$symbol${oneDec.format(amount)}"

    fun costPerKm(value: Double?, symbol: String): String {
        if (value == null || value < 0.0 || value.isNaN()) return "—"
        return if (value < 1.0) "$symbol${threeDec.format(value)}/km" else "$symbol${twoDec.format(value)}/km"
    }

    fun costPerKmCompact(value: Double?, symbol: String): String {
        if (value == null || value < 0.0 || value.isNaN()) return "—"
        return "$symbol${twoDec.format(value)}"
    }

    fun liters(value: Double): String = "${twoDec.format(value)} L"

    fun quantity(value: Double, unit: String): String = "${twoDec.format(value)} $unit"

    fun km(value: Double): String = "${intFmt.format(value.coerceAtLeast(0.0))} km"

    fun dateShort(timestampMs: Long): String =
        Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFmt)

    fun dateFull(timestampMs: Long): String =
        Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).toLocalDate().format(dateYearFmt)

    fun monthName(ym: YearMonth): String = ym.format(monthFmt)

    fun shortMonth(ym: YearMonth): String = ym.format(shortMonthFmt)

    fun cleanNumberInput(value: Double): String {
        return if (value == 0.0) "" else if (value == value.toLong().toDouble()) {
            value.toLong().toString()
        } else {
            twoDec.format(value)
        }
    }

    fun daysUntil(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): Long {
        val zone = ZoneId.systemDefault()
        val target = Instant.ofEpochMilli(timestampMs).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        return java.time.temporal.ChronoUnit.DAYS.between(today, target)
    }
}
