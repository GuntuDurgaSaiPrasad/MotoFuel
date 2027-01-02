package com.motofuel.tracker.data

import com.motofuel.tracker.model.AlertStatus
import com.motofuel.tracker.model.BikeSettings
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.FuelEntry
import com.motofuel.tracker.model.FuelStats
import com.motofuel.tracker.model.MaintenanceEntry
import com.motofuel.tracker.model.MonthSummary
import com.motofuel.tracker.model.TankSegment
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

object FuelCalculator {

    private const val SERVICE_SOON_KM = 250.0
    private const val DUE_SOON_DAYS = 14L

    fun compute(
        entries: List<FuelEntry>,
        settings: BikeSettings,
        currentMonth: YearMonth = YearMonth.now(),
        maintenance: List<MaintenanceEntry> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): FuelStats {
        val sorted = entries.sortedWith(compareBy<FuelEntry> { it.odometerKm }.thenBy { it.timestampMs })
        val lastFill = sorted.lastOrNull()
        val effectiveCurrentOdo = max(settings.currentOdometerKm, lastFill?.odometerKm ?: 0.0)

        val nextServiceOdo = settings.lastServiceOdometerKm + settings.serviceIntervalKm.coerceAtLeast(100.0)
        val kmToService = nextServiceOdo - effectiveCurrentOdo
        val isServiceOverdueKm = settings.serviceIntervalKm > 0 && kmToService <= 0.0
        val isServiceDueSoonKm = settings.serviceIntervalKm > 0 && kmToService in 0.01..SERVICE_SOON_KM

        val daysToService: Long? = if (settings.serviceIntervalDays > 0 && settings.lastServiceDateMs != null) {
            val dueMs = settings.lastServiceDateMs + settings.serviceIntervalDays.toLong() * 86_400_000L
            Formatters.daysUntil(dueMs, nowMs)
        } else null
        val isServiceOverdueDays = daysToService != null && daysToService < 0L
        val isServiceDueSoonDays = daysToService != null && daysToService in 0L..DUE_SOON_DAYS

        val isServiceOverdue = isServiceOverdueKm || isServiceOverdueDays
        val isServiceDueSoon = !isServiceOverdue && (isServiceDueSoonKm || isServiceDueSoonDays)

        val lifetimeMaintenanceSpend = maintenance.sumOf { it.cost }
        val (dueMaintCount, overdueMaintCount) = countMaintenanceAlerts(maintenance, effectiveCurrentOdo, nowMs)

        if (sorted.isEmpty()) {
            return FuelStats(
                entryCount = 0,
                lastTankMileageKmPerL = null,
                lastTankIsEstimated = false,
                overallAvgMileageKmPerL = null,
                overallIsEstimated = false,
                mileageDeltaVsAvg = null,
                bestTankMileageKmPerL = null,
                worstTankMileageKmPerL = null,
                monthlySpend = 0.0,
                monthlyLiters = 0.0,
                monthlyDistanceKm = 0.0,
                costPerKm = null,
                totalCostPerKm = null,
                avgPricePerLiter = null,
                lastPricePerLiter = null,
                avgKmPerDay = null,
                estimatedDaysLeft = null,
                lifetimeDistanceKm = 0.0,
                lifetimeFuelSpend = 0.0,
                lifetimeMaintenanceSpend = lifetimeMaintenanceSpend,
                currentOdometerKm = effectiveCurrentOdo,
                lastFillOdometerKm = null,
                estimatedFuelRemainingL = null,
                estimatedRangeKm = null,
                rangeFraction = 0f,
                kmToService = kmToService,
                nextServiceOdometerKm = nextServiceOdo,
                daysToService = daysToService,
                isLowFuel = false,
                isServiceDueSoon = isServiceDueSoon,
                isServiceOverdue = isServiceOverdue,
                dueMaintenanceCount = dueMaintCount,
                overdueMaintenanceCount = overdueMaintCount,
                status = when {
                    isServiceOverdue || overdueMaintCount > 0 -> AlertStatus.SERVICE_OVERDUE
                    isServiceDueSoon || dueMaintCount > 0 -> AlertStatus.SERVICE_DUE
                    else -> AlertStatus.NO_DATA
                },
                segments = emptyList(),
                monthlySummaries = emptyList(),
                lastFillTimestampMs = null
            )
        }

        val primaryUnit = sorted.last().fuelType.quantityUnit
        val sameUnitEntries = sorted.filter { it.fuelType.quantityUnit == primaryUnit }

        // Build full-to-full tank segments (attributing fuel type to the tank that was burned, and skipping cross-unit mixes!)
        val exactSegments = mutableListOf<TankSegment>()
        var lastFullOdo: Double? = null
        var lastFullFuelType: com.motofuel.tracker.model.FuelType = sorted.first().fuelType
        var pendingLiters = 0.0
        var pendingCost = 0.0
        var pendingMixedUnit = false

        for (entry in sorted) {
            if (lastFullOdo == null) {
                if (entry.isFullTank) {
                    lastFullOdo = entry.odometerKm
                    lastFullFuelType = entry.fuelType
                    pendingLiters = 0.0
                    pendingCost = 0.0
                    pendingMixedUnit = false
                }
                continue
            }
            if (entry.fuelType.quantityUnit != lastFullFuelType.quantityUnit) {
                pendingMixedUnit = true
            }
            pendingLiters += entry.liters
            pendingCost += entry.totalCost

            if (entry.isFullTank) {
                val distance = entry.odometerKm - lastFullOdo
                if (!pendingMixedUnit && distance > 0.0 && pendingLiters > 0.0) {
                    exactSegments.add(
                        TankSegment(
                            entry = entry,
                            distanceKm = distance,
                            fuelConsumedL = pendingLiters,
                            mileageKmPerL = distance / pendingLiters,
                            costPerKm = pendingCost / distance,
                            isExactFullToFull = true,
                            fuelType = lastFullFuelType
                        )
                    )
                }
                lastFullOdo = entry.odometerKm
                lastFullFuelType = entry.fuelType
                pendingLiters = 0.0
                pendingCost = 0.0
                pendingMixedUnit = false
            }
        }

        // Fallback estimated mileage if no full-to-full pair exists yet
        val fallbackSegments = mutableListOf<TankSegment>()
        if (exactSegments.isEmpty() && sorted.size >= 2) {
            for (i in 1 until sorted.size) {
                val prev = sorted[i - 1]
                val curr = sorted[i]
                val dist = curr.odometerKm - prev.odometerKm
                if (prev.fuelType.quantityUnit == curr.fuelType.quantityUnit && dist > 0.0 && curr.liters > 0.0) {
                    fallbackSegments.add(
                        TankSegment(
                            entry = curr,
                            distanceKm = dist,
                            fuelConsumedL = curr.liters,
                            mileageKmPerL = dist / curr.liters,
                            costPerKm = curr.totalCost / dist,
                            isExactFullToFull = false,
                            fuelType = prev.fuelType
                        )
                    )
                }
            }
        }

        val activeSegments = if (exactSegments.isNotEmpty()) exactSegments else fallbackSegments
        val primarySegments = activeSegments.filter { it.fuelType.quantityUnit == primaryUnit }
        val isEstimated = exactSegments.isEmpty()

        val lastTankMileage = primarySegments.lastOrNull()?.mileageKmPerL
        val bestTankMileage = primarySegments.maxOfOrNull { it.mileageKmPerL }
        val worstTankMileage = primarySegments.minOfOrNull { it.mileageKmPerL }

        val totalSegDistance = primarySegments.sumOf { it.distanceKm }
        val totalSegLiters = primarySegments.sumOf { it.fuelConsumedL }
        val totalSegCost = primarySegments.sumOf { it.costPerKm * it.distanceKm }

        val fuelTypeAverages = activeSegments
            .groupBy { it.fuelType }
            .mapValues { (_, segs) ->
                val d = segs.sumOf { it.distanceKm }
                val l = segs.sumOf { it.fuelConsumedL }
                if (l > 0.0) d / l else 0.0
            }
            .filterValues { it > 0.0 }

        val overallAvgMileage = if (totalSegDistance > 0.0 && totalSegLiters > 0.0) {
            totalSegDistance / totalSegLiters
        } else null

        val mileageDelta = if (lastTankMileage != null && overallAvgMileage != null && primarySegments.size >= 2) {
            lastTankMileage - overallAvgMileage
        } else null

        val overallCostPerKm = if (totalSegDistance > 0.0 && totalSegCost > 0.0) {
            totalSegCost / totalSegDistance
        } else null

        val lifetimeFuelSpend = sorted.sumOf { it.totalCost }
        val lifetimeDistanceKm = max(0.0, effectiveCurrentOdo - sorted.first().odometerKm)
        val totalCostPerKm = if (lifetimeDistanceKm > 0.0 && (lifetimeFuelSpend + lifetimeMaintenanceSpend) > 0.0) {
            (lifetimeFuelSpend + lifetimeMaintenanceSpend) / lifetimeDistanceKm
        } else overallCostPerKm

        val totalPrimaryLiters = sameUnitEntries.sumOf { it.liters }
        val totalPrimarySpend = sameUnitEntries.sumOf { it.totalCost }
        val avgPricePerLiter = if (totalPrimaryLiters > 0.0) totalPrimarySpend / totalPrimaryLiters else null
        val lastPricePerLiter = sameUnitEntries.lastOrNull { it.pricePerLiter > 0.0 }?.pricePerLiter

        // Avg km/day & estimated days left (use min/max timestamps so out-of-order backdated entries stay safe)
        val zone = ZoneId.systemDefault()
        val firstDate = Instant.ofEpochMilli(sorted.minOf { it.timestampMs }).atZone(zone).toLocalDate()
        val lastDate = Instant.ofEpochMilli(sorted.maxOf { it.timestampMs }).atZone(zone).toLocalDate()
        val spanDays = ChronoUnit.DAYS.between(firstDate, lastDate)
        val spanDist = sorted.last().odometerKm - sorted.first().odometerKm
        val avgKmPerDay = if (spanDays >= 1L && spanDist > 0.0) spanDist / spanDays.toDouble() else null

        // Current month metrics
        val monthEntries = sorted.filter {
            YearMonth.from(Instant.ofEpochMilli(it.timestampMs).atZone(zone).toLocalDate()) == currentMonth
        }
        val monthlySpend = monthEntries.sumOf { it.totalCost }
        val monthlyLiters = monthEntries.filter { it.fuelType.quantityUnit == primaryUnit }.sumOf { it.liters }
        val monthlyDistance = computeMonthDistance(sorted, currentMonth, zone)

        // Estimated remaining fuel & range (scoped to primary unit entries!)
        val tankCap = settings.tankCapacityL.coerceAtLeast(1.0)
        val effMileage = overallAvgMileage ?: lastTankMileage

        val estFuelRemainingL: Double?
        val estRangeKm: Double?
        val rangeFraction: Float

        if (lastFill != null) {
            val fuelAfterLastFill = estimateFuelLevelAfterFill(sameUnitEntries, tankCap, effMileage)
            val kmSinceLastFill = max(0.0, effectiveCurrentOdo - lastFill.odometerKm)
            val fuelUsedSince = if (effMileage != null && effMileage > 0.0) {
                kmSinceLastFill / effMileage
            } else 0.0
            val remL = (fuelAfterLastFill - fuelUsedSince).coerceIn(0.0, tankCap)
            estFuelRemainingL = remL
            estRangeKm = if (effMileage != null && effMileage > 0.0) remL * effMileage else null
            rangeFraction = (remL / tankCap).toFloat().coerceIn(0f, 1f)
        } else {
            estFuelRemainingL = null
            estRangeKm = null
            rangeFraction = 0f
        }

        val estimatedDaysLeft = if (estRangeKm != null && avgKmPerDay != null && avgKmPerDay > 0.5) {
            ceil(estRangeKm / avgKmPerDay).toInt().coerceIn(0, 99)
        } else null

        val isLowFuel = estRangeKm != null && estRangeKm <= settings.lowFuelWarningKm

        val status = when {
            isLowFuel -> AlertStatus.LOW_FUEL
            isServiceOverdue || overdueMaintCount > 0 -> AlertStatus.SERVICE_OVERDUE
            isServiceDueSoon || dueMaintCount > 0 -> AlertStatus.SERVICE_DUE
            else -> AlertStatus.GOOD
        }

        val monthlySummaries = sorted
            .groupBy { YearMonth.from(Instant.ofEpochMilli(it.timestampMs).atZone(zone).toLocalDate()) }
            .entries
            .sortedByDescending { it.key }
            .map { (ym, list) ->
                val monthUnit = list.last().fuelType.quantityUnit
                val segsForMonth = activeSegments.filter {
                    it.fuelType.quantityUnit == monthUnit &&
                        YearMonth.from(Instant.ofEpochMilli(it.entry.timestampMs).atZone(zone).toLocalDate()) == ym
                }
                val segDist = segsForMonth.sumOf { it.distanceKm }
                val segLit = segsForMonth.sumOf { it.fuelConsumedL }
                MonthSummary(
                    yearMonth = ym,
                    totalSpend = list.sumOf { it.totalCost },
                    totalLiters = list.filter { it.fuelType.quantityUnit == monthUnit }.sumOf { it.liters },
                    totalDistanceKm = computeMonthDistance(sorted, ym, zone),
                    avgMileageKmPerL = if (segDist > 0.0 && segLit > 0.0) segDist / segLit else null,
                    fillCount = list.size,
                    unit = monthUnit
                )
            }

        return FuelStats(
            entryCount = sorted.size,
            lastTankMileageKmPerL = lastTankMileage,
            lastTankIsEstimated = isEstimated && lastTankMileage != null,
            overallAvgMileageKmPerL = overallAvgMileage,
            overallIsEstimated = isEstimated && overallAvgMileage != null,
            mileageDeltaVsAvg = mileageDelta,
            bestTankMileageKmPerL = bestTankMileage,
            worstTankMileageKmPerL = worstTankMileage,
            monthlySpend = monthlySpend,
            monthlyLiters = monthlyLiters,
            monthlyDistanceKm = monthlyDistance,
            costPerKm = overallCostPerKm,
            totalCostPerKm = totalCostPerKm,
            avgPricePerLiter = avgPricePerLiter,
            lastPricePerLiter = lastPricePerLiter,
            avgKmPerDay = avgKmPerDay,
            estimatedDaysLeft = estimatedDaysLeft,
            lifetimeDistanceKm = lifetimeDistanceKm,
            lifetimeFuelSpend = lifetimeFuelSpend,
            lifetimeMaintenanceSpend = lifetimeMaintenanceSpend,
            currentOdometerKm = effectiveCurrentOdo,
            lastFillOdometerKm = lastFill?.odometerKm,
            estimatedFuelRemainingL = estFuelRemainingL,
            estimatedRangeKm = estRangeKm,
            rangeFraction = rangeFraction,
            kmToService = kmToService,
            nextServiceOdometerKm = nextServiceOdo,
            daysToService = daysToService,
            isLowFuel = isLowFuel,
            isServiceDueSoon = isServiceDueSoon,
            isServiceOverdue = isServiceOverdue,
            dueMaintenanceCount = dueMaintCount,
            overdueMaintenanceCount = overdueMaintCount,
            status = status,
            segments = activeSegments,
            monthlySummaries = monthlySummaries,
            lastFillTimestampMs = lastFill?.timestampMs,
            fuelTypeAverages = fuelTypeAverages
        )
    }

    private fun countMaintenanceAlerts(
        maintenance: List<MaintenanceEntry>,
        currentOdoKm: Double,
        nowMs: Long
    ): Pair<Int, Int> {
        var dueSoon = 0
        var overdue = 0
        for (item in maintenance) {
            val kmLeft = item.nextDueKm?.let { it - currentOdoKm }
            val daysLeft = item.nextDueDateMs?.let { Formatters.daysUntil(it, nowMs) }
            val isOverdue = (kmLeft != null && kmLeft <= 0.0) || (daysLeft != null && daysLeft < 0L)
            val isSoon = !isOverdue && (
                (kmLeft != null && kmLeft in 0.01..SERVICE_SOON_KM) ||
                    (daysLeft != null && daysLeft in 0L..DUE_SOON_DAYS)
                )
            if (isOverdue) overdue++ else if (isSoon) dueSoon++
        }
        return dueSoon to overdue
    }

    private fun estimateFuelLevelAfterFill(
        sorted: List<FuelEntry>,
        tankCapacityL: Double,
        effMileage: Double?
    ): Double {
        var fuelLevel = 0.0
        var prevOdo: Double? = null
        var hasKnownLevel = false

        for (entry in sorted) {
            if (entry.isFullTank) {
                fuelLevel = tankCapacityL
                prevOdo = entry.odometerKm
                hasKnownLevel = true
            } else if (hasKnownLevel && prevOdo != null && effMileage != null && effMileage > 0.0) {
                val dist = max(0.0, entry.odometerKm - prevOdo)
                val burned = dist / effMileage
                fuelLevel = (fuelLevel - burned + entry.liters).coerceIn(0.0, tankCapacityL)
                prevOdo = entry.odometerKm
            } else {
                fuelLevel = min(tankCapacityL, entry.liters)
                prevOdo = entry.odometerKm
            }
        }
        return fuelLevel
    }

    private fun computeMonthDistance(
        sorted: List<FuelEntry>,
        month: YearMonth,
        zone: ZoneId
    ): Double {
        val indices = sorted.indices.filter {
            YearMonth.from(Instant.ofEpochMilli(sorted[it].timestampMs).atZone(zone).toLocalDate()) == month
        }
        if (indices.isEmpty()) return 0.0
        val firstIdx = indices.first()
        val lastIdx = indices.last()
        val baseOdo = if (firstIdx > 0) sorted[firstIdx - 1].odometerKm else sorted[firstIdx].odometerKm
        return max(0.0, sorted[lastIdx].odometerKm - baseOdo)
    }

    fun previewMileage(
        existingEntries: List<FuelEntry>,
        newOdometerKm: Double,
        newLiters: Double,
        isFullTank: Boolean,
        editingId: Long? = null
    ): Double? {
        if (newOdometerKm <= 0.0 || newLiters <= 0.0) return null
        val filtered = existingEntries
            .filter { it.id != editingId && it.odometerKm < newOdometerKm }
            .sortedBy { it.odometerKm }
        if (filtered.isEmpty()) return null

        return if (isFullTank) {
            val lastFullIdx = filtered.indexOfLast { it.isFullTank }
            if (lastFullIdx >= 0) {
                val baseOdo = filtered[lastFullIdx].odometerKm
                val partials = filtered.subList(lastFullIdx + 1, filtered.size).sumOf { it.liters }
                val totalLiters = partials + newLiters
                val dist = newOdometerKm - baseOdo
                if (dist > 0.0 && totalLiters > 0.0) dist / totalLiters else null
            } else {
                val dist = newOdometerKm - filtered.last().odometerKm
                if (dist > 0.0) dist / newLiters else null
            }
        } else {
            val dist = newOdometerKm - filtered.last().odometerKm
            if (dist > 0.0) dist / newLiters else null
        }
    }
}
