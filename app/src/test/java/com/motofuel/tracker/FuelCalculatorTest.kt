package com.motofuel.tracker

import com.motofuel.tracker.data.FuelCalculator
import com.motofuel.tracker.model.AlertStatus
import com.motofuel.tracker.model.BikeSettings
import com.motofuel.tracker.model.FuelEntry
import com.motofuel.tracker.model.MaintenanceCategory
import com.motofuel.tracker.model.MaintenanceEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class FuelCalculatorTest {

    private fun ts(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun emptyEntries_returnsNoData() {
        val stats = FuelCalculator.compute(emptyList(), BikeSettings())
        assertEquals(AlertStatus.NO_DATA, stats.status)
        assertNull(stats.lastTankMileageKmPerL)
        assertNull(stats.overallAvgMileageKmPerL)
        assertNull(stats.estimatedRangeKm)
        assertEquals(0.0, stats.monthlySpend, 0.001)
    }

    @Test
    fun fullToFullMileage_withPartialBetween() {
        val entries = listOf(
            FuelEntry(id = 1, odometerKm = 1000.0, liters = 10.0, totalCost = 15.0, isFullTank = true, timestampMs = ts(2026, 12, 1)),
            FuelEntry(id = 2, odometerKm = 1200.0, liters = 5.0, totalCost = 7.5, isFullTank = false, timestampMs = ts(2026, 12, 8)),
            FuelEntry(id = 3, odometerKm = 1400.0, liters = 5.0, totalCost = 7.5, isFullTank = true, timestampMs = ts(2026, 12, 15))
        )
        val settings = BikeSettings(tankCapacityL = 12.0, currentOdometerKm = 1400.0, serviceIntervalKm = 3000.0, lastServiceOdometerKm = 0.0)
        val stats = FuelCalculator.compute(entries, settings, YearMonth.of(2026, 12))

        assertEquals(40.0, stats.lastTankMileageKmPerL!!, 0.01)
        assertEquals(40.0, stats.overallAvgMileageKmPerL!!, 0.01)
        assertFalse(stats.lastTankIsEstimated)
        assertEquals(30.0, stats.monthlySpend, 0.01)
        assertEquals(20.0, stats.monthlyLiters, 0.01)
        assertEquals(400.0, stats.monthlyDistanceKm, 0.01)
        assertEquals(0.0375, stats.costPerKm!!, 0.0001)
        assertEquals(480.0, stats.estimatedRangeKm!!, 0.1)
        assertEquals(1.0f, stats.rangeFraction, 0.01f)
    }

    @Test
    fun lowFuelAndServiceAlerts() {
        val entries = listOf(
            FuelEntry(id = 1, odometerKm = 5000.0, liters = 10.0, totalCost = 16.0, isFullTank = true, timestampMs = ts(2026, 12, 1)),
            FuelEntry(id = 2, odometerKm = 5400.0, liters = 10.0, totalCost = 16.0, isFullTank = true, timestampMs = ts(2026, 12, 10))
        )
        val settings = BikeSettings(
            tankCapacityL = 12.0,
            lowFuelWarningKm = 60.0,
            currentOdometerKm = 5830.0,
            serviceIntervalKm = 3000.0,
            lastServiceOdometerKm = 2700.0
        )
        val stats = FuelCalculator.compute(entries, settings, YearMonth.of(2026, 12))
        assertTrue(stats.isLowFuel)
        assertTrue(stats.isServiceOverdue)
        assertEquals(AlertStatus.LOW_FUEL, stats.status)
        assertEquals(50.0, stats.estimatedRangeKm!!, 0.1)
        assertEquals(-130.0, stats.kmToService, 0.1)
    }

    @Test
    fun insightsAndMaintenanceAlerts_computeProperly() {
        val entries = listOf(
            FuelEntry(id = 1, odometerKm = 1000.0, liters = 10.0, totalCost = 15.0, isFullTank = true, timestampMs = ts(2026, 12, 1)),
            FuelEntry(id = 2, odometerKm = 1350.0, liters = 10.0, totalCost = 16.0, isFullTank = true, timestampMs = ts(2026, 12, 11)), // 35 km/L
            FuelEntry(id = 3, odometerKm = 1800.0, liters = 10.0, totalCost = 16.5, isFullTank = true, timestampMs = ts(2026, 12, 21))  // 45 km/L
        )
        val maint = listOf(
            MaintenanceEntry(id = 1, title = "Chain Lube", category = MaintenanceCategory.CHAIN, cost = 5.0, odometerKm = 1400.0, nextDueKm = 1750.0), // overdue
            MaintenanceEntry(id = 2, title = "Insurance", category = MaintenanceCategory.INSURANCE, cost = 50.0, nextDueDateMs = ts(2026, 12, 30))  // due in 5d
        )
        val settings = BikeSettings(tankCapacityL = 12.0, currentOdometerKm = 1800.0, serviceIntervalKm = 5000.0, lastServiceOdometerKm = 0.0)
        val stats = FuelCalculator.compute(
            entries = entries,
            settings = settings,
            currentMonth = YearMonth.of(2026, 12),
            maintenance = maint,
            nowMs = ts(2026, 12, 25)
        )

        assertEquals(45.0, stats.bestTankMileageKmPerL!!, 0.01)
        assertEquals(35.0, stats.worstTankMileageKmPerL!!, 0.01)
        assertEquals(40.0, stats.avgKmPerDay!!, 0.01) // 800 km over 20 days
        assertEquals(55.0, stats.lifetimeMaintenanceSpend, 0.01)
        assertEquals(1, stats.overdueMaintenanceCount)
        assertEquals(1, stats.dueMaintenanceCount)
        assertEquals(1.65, stats.lastPricePerLiter!!, 0.01)
        assertNotNull(stats.estimatedDaysLeft)
    }

    @Test
    fun previewMileage_matchesFullToFull() {
        val entries = listOf(
            FuelEntry(id = 1, odometerKm = 2000.0, liters = 9.0, totalCost = 14.0, isFullTank = true, timestampMs = ts(2026, 12, 1)),
            FuelEntry(id = 2, odometerKm = 2180.0, liters = 4.0, totalCost = 6.0, isFullTank = false, timestampMs = ts(2026, 12, 5))
        )
        val preview = FuelCalculator.previewMileage(entries, newOdometerKm = 2400.0, newLiters = 6.0, isFullTank = true)
        assertNotNull(preview)
        assertEquals(40.0, preview!!, 0.01)
    }

    @Test
    fun parseSharedText_extractsWorkshopInvoiceFields() {
        val sample = "Authorized Service Centre Invoice No: INV-2026-4419 Total Rs. 1,450.50 at 12,350 km"
        val parsed = com.motofuel.tracker.data.InvoiceStore.parseSharedText(sample)
        assertEquals(1450.50, parsed.cost!!, 0.01)
        assertEquals("INV-2026-4419", parsed.invoiceNumber)
        assertEquals(12350.0, parsed.odometerKm!!, 0.1)
        assertEquals("Authorized Service", parsed.dealerHint)
    }

    @Test
    fun parseSharedText_extractsTabularPdfInvoice() {
        val pdfText = """
            MOTORS PVT LTD
            Authorized Service Centre
            Tax Invoice No: 123456-2627
            Invoice Date: 18/11/2026
            Job Card: JC-9981
            Odometer Reading: 9,420
            Sub Total 1,100.00
            Grand Total
            1,298.00
        """.trimIndent()
        val parsed = com.motofuel.tracker.data.InvoiceStore.parseSharedText(pdfText)
        assertEquals("Authorized Service", parsed.dealerHint)
        assertEquals("123456-2627", parsed.invoiceNumber)
        assertEquals(9420.0, parsed.odometerKm!!, 0.1)
        assertEquals(1298.0, parsed.cost!!, 0.01)
        assertNotNull(parsed.dateMs)
    }

    @Test
    fun parseSharedText_handlesOdoKmAndTotalInvoiceValue() {
        val pdfText = """
            CITY MOTORS
            Vehicle Service Invoice
            Inv No. CM/26-27/0881
            Date: 05-12-2026
            ODO(KM): 11840
            Parts Amount 1820.00
            Labour Charges 450.00
            Total Invoice Value
            2,678.60
        """.trimIndent()
        val parsed = com.motofuel.tracker.data.InvoiceStore.parseSharedText(pdfText)
        assertEquals(11840.0, parsed.odometerKm!!, 0.1)
        assertEquals(2678.60, parsed.cost!!, 0.01)
        assertNotNull(parsed.dateMs)
    }

    @Test
    fun parseSharedText_fallbackLargestBottomDecimalWhenNoLabel() {
        val ocrText = """
            Authorized Workshop
            Reg No KA01AB1234
            Kms 6,120
            Item A 450.00
            Item B 1200.00
            CGST 148.50
            SGST 148.50
            Round Off 0.00
            1,947.00
        """.trimIndent()
        val parsed = com.motofuel.tracker.data.InvoiceStore.parseSharedText(ocrText)
        assertEquals(6120.0, parsed.odometerKm!!, 0.1)
        assertEquals(1947.00, parsed.cost!!, 0.01)
    }

    @Test
    fun fuelTypeAverages_andVersionCheck() {
        val entries = listOf(
            FuelEntry(id = 1, odometerKm = 1000.0, liters = 10.0, totalCost = 1000.0, isFullTank = true, fuelType = com.motofuel.tracker.model.FuelType.PETROL, timestampMs = ts(2026, 12, 1)),
            // Burned tank 1 (PETROL) over 400 km / 10 L = 40 km/L, refilled with PREMIUM
            FuelEntry(id = 2, odometerKm = 1400.0, liters = 10.0, totalCost = 1020.0, isFullTank = true, fuelType = com.motofuel.tracker.model.FuelType.PREMIUM, timestampMs = ts(2026, 12, 10)),
            // Burned tank 2 (PREMIUM) over 460 km / 10 L = 46 km/L, refilled with PETROL
            FuelEntry(id = 3, odometerKm = 1860.0, liters = 10.0, totalCost = 1100.0, isFullTank = true, fuelType = com.motofuel.tracker.model.FuelType.PETROL, timestampMs = ts(2026, 12, 20))
        )
        val stats = FuelCalculator.compute(entries, BikeSettings(), YearMonth.of(2026, 12))
        assertEquals(40.0, stats.fuelTypeAverages[com.motofuel.tracker.model.FuelType.PETROL]!!, 0.01)
        assertEquals(46.0, stats.fuelTypeAverages[com.motofuel.tracker.model.FuelType.PREMIUM]!!, 0.01)
        assertTrue(com.motofuel.tracker.data.UpdateChecker.isNewer("1.9.0", "1.8.0"))
        assertFalse(com.motofuel.tracker.data.UpdateChecker.isNewer("1.8.0", "1.8.0"))
        assertFalse(com.motofuel.tracker.data.UpdateChecker.isNewer("1.7.9", "1.8.0"))
    }

    @Test
    fun parseDocumentText_extractsRcPlateAndPucExpiry() {
        val rcText = "Registration Certificate\nReg No: TS09AB1234\nReg Valid Upto: 15/06/2039"
        val rcParsed = com.motofuel.tracker.data.DocumentStore.parseDocumentText(rcText, com.motofuel.tracker.model.DocumentType.RC)
        assertEquals("TS09AB1234", rcParsed.docNumber)
        assertNotNull(rcParsed.expiryDateMs)

        val pucText = "Pollution Under Control Certificate\nCertificate No: PUC-2026-8812\nValid Till: 25-05-2027"
        val pucParsed = com.motofuel.tracker.data.DocumentStore.parseDocumentText(pucText, com.motofuel.tracker.model.DocumentType.PUC)
        assertEquals("PUC-2026-8812", pucParsed.docNumber)
        assertNotNull(pucParsed.expiryDateMs)
    }

    @Test
    fun tripFuelEstimate_calculatesLitersCostAndTankCheck() {
        val entries = listOf(
            FuelEntry(id = 1, odometerKm = 1000.0, liters = 10.0, totalCost = 1000.0, isFullTank = true, timestampMs = ts(2026, 12, 1)),
            FuelEntry(id = 2, odometerKm = 1400.0, liters = 10.0, totalCost = 1000.0, isFullTank = true, timestampMs = ts(2026, 12, 10))
        )
        // avg = 40 km/L, price = ₹100/L, tank = 12 L => 480 km remaining
        val stats = FuelCalculator.compute(entries, BikeSettings(tankCapacityL = 12.0, currentOdometerKm = 1400.0))
        val shortTrip = com.motofuel.tracker.data.MapHelper.estimateTripFuel(120.0, stats)!!
        assertEquals(3.0, shortTrip.litersNeeded, 0.01)
        assertEquals(300.0, shortTrip.costInr, 0.1)
        assertTrue(shortTrip.tankOk!!)

        val longTrip = com.motofuel.tracker.data.MapHelper.estimateTripFuel(600.0, stats)!!
        assertFalse(longTrip.tankOk!!)
        assertEquals(120.0, longTrip.shortfallKm, 0.5)
    }

    @Test
    fun rankAndDedupeSuggestions_sortsNearbyFirstAndDedupes() {
        val user = org.osmdroid.util.GeoPoint(17.3850, 78.4867)
        val raw = listOf(
            com.motofuel.tracker.data.PlaceSuggestion("Metro Station", "Mumbai", org.osmdroid.util.GeoPoint(19.0760, 72.8777)),
            com.motofuel.tracker.data.PlaceSuggestion("Metro Station", "Ameerpet", org.osmdroid.util.GeoPoint(17.4375, 78.4483)),
            com.motofuel.tracker.data.PlaceSuggestion("Metro Station", "Ameerpet dup", org.osmdroid.util.GeoPoint(17.4376, 78.4484)),
            com.motofuel.tracker.data.PlaceSuggestion("Metro Station", "Charminar", org.osmdroid.util.GeoPoint(17.3616, 78.4747))
        )
        val ranked = com.motofuel.tracker.data.MapHelper.rankAndDedupeSuggestions(raw, user)
        assertEquals(3, ranked.size)
        assertEquals("Charminar", ranked[0].subtitle)
        assertEquals("Ameerpet", ranked[1].subtitle)
        assertEquals("Mumbai", ranked[2].subtitle)
        assertTrue(ranked[0].distanceKm!! < ranked[1].distanceKm!!)
        assertEquals("500 m", com.motofuel.tracker.data.MapHelper.formatDistanceShort(0.5))
        assertEquals("2.4 km", com.motofuel.tracker.data.MapHelper.formatDistanceShort(2.44))
        assertEquals("18 km", com.motofuel.tracker.data.MapHelper.formatDistanceShort(18.2))
    }

    @Test
    fun totalCostPerKm_andOutOfOrderDates_andBhPlate() {
        // 1 full fill + 1 full fill + 1 partial fill => totalCostPerKm uses lifetimeFuelSpend + maintenance / lifetimeDist
        val entries = listOf(
            FuelEntry(id = 1, odometerKm = 1000.0, liters = 10.0, totalCost = 1000.0, isFullTank = true, timestampMs = ts(2026, 12, 1)),
            FuelEntry(id = 2, odometerKm = 1400.0, liters = 10.0, totalCost = 1000.0, isFullTank = true, timestampMs = ts(2026, 12, 11)),
            // Higher odo with slightly backdated date shouldn't break avgKmPerDay
            FuelEntry(id = 3, odometerKm = 2000.0, liters = 15.0, totalCost = 1500.0, isFullTank = false, timestampMs = ts(2026, 12, 5))
        )
        val maint = listOf(
            MaintenanceEntry(id = 1, title = "Service", category = MaintenanceCategory.SERVICE, cost = 500.0, odometerKm = 1400.0)
        )
        val stats = FuelCalculator.compute(
            entries = entries,
            settings = BikeSettings(tankCapacityL = 12.0, currentOdometerKm = 2000.0),
            currentMonth = YearMonth.of(2026, 12),
            maintenance = maint
        )
        // (3500 fuel + 500 maint) / (2000 - 1000) = 4.0/km
        assertEquals(4.0, stats.totalCostPerKm!!, 0.01)
        // min date Dec 1, max date Dec 11 => span 10 days, dist 1000 km => 100 km/day
        assertEquals(100.0, stats.avgKmPerDay!!, 0.1)

        // BH-series plate + older pre-2020 expiry date
        val bhText = "Registration Certificate\nReg No: 22 BH 1234 AA\nValid Upto: 10/08/2019"
        val bhParsed = com.motofuel.tracker.data.DocumentStore.parseDocumentText(bhText, com.motofuel.tracker.model.DocumentType.RC)
        assertEquals("22BH1234AA", bhParsed.docNumber)
        assertNotNull(bhParsed.expiryDateMs)

        // Trip fuel split math
        assertEquals(1450.0, com.motofuel.tracker.data.ShareCardExporter.calculateSplitPerPerson(1450.0, 1), 0.01)
        assertEquals(362.5, com.motofuel.tracker.data.ShareCardExporter.calculateSplitPerPerson(1450.0, 4), 0.01)
        assertEquals(333.34, com.motofuel.tracker.data.ShareCardExporter.calculateSplitPerPerson(1000.0, 3), 0.01)
    }

    @Test
    fun storeCatalog_filtersAndContextualSuggestions() {
        val bikeItems = com.motofuel.tracker.data.StoreCatalog.filterProducts(
            com.motofuel.tracker.data.StoreAudience.BIKE,
            com.motofuel.tracker.data.StoreCategory.ALL
        )
        assertTrue(bikeItems.any { it.id == "chain_combo" })
        assertFalse(bikeItems.any { it.id == "car_vacuum" })

        val carOil = com.motofuel.tracker.data.StoreCatalog.filterProducts(
            com.motofuel.tracker.data.StoreAudience.CAR,
            com.motofuel.tracker.data.StoreCategory.OIL
        )
        assertTrue(carOil.any { it.id == "car_oil_5w30" })
        assertFalse(carOil.any { it.id == "bike_oil_10w40" })

        // Chain lube due triggers Chain Care suggestion on Bike
        val bikeStats = FuelCalculator.compute(emptyList(), BikeSettings(currentOdometerKm = 1200.0))
        val chainDue = listOf(
            MaintenanceEntry(id = 1, title = "Chain Lube", category = MaintenanceCategory.CHAIN, nextDueKm = 1300.0)
        )
        val chainPick = com.motofuel.tracker.data.StoreCatalog.contextualSuggestion(
            stats = bikeStats,
            maintenance = chainDue,
            documents = emptyList(),
            vehicleType = com.motofuel.tracker.model.VehicleType.BIKE
        )
        assertNotNull(chainPick)
        assertEquals("chain_combo", chainPick!!.product?.id)

        // Expiring insurance takes priority
        val soonIns = listOf(
            com.motofuel.tracker.model.VehicleDocument(
                id = 9,
                type = com.motofuel.tracker.model.DocumentType.INSURANCE,
                title = "Insurance",
                expiryDateMs = System.currentTimeMillis() + 5L * 86_400_000L
            )
        )
        val insPick = com.motofuel.tracker.data.StoreCatalog.contextualSuggestion(
            stats = bikeStats,
            maintenance = chainDue,
            documents = soonIns,
            vehicleType = com.motofuel.tracker.model.VehicleType.BIKE
        )
        assertNotNull(insPick)
        assertEquals("Insurance Renewal", insPick!!.headline)

        val partnerUrl = com.motofuel.tracker.data.StoreCatalog.buildPartnerUrl(chainPick.product!!)
        assertTrue(partnerUrl.contains("tag=motomechg-21"))

        val helmetItems = com.motofuel.tracker.data.StoreCatalog.filterProducts(
            com.motofuel.tracker.data.StoreAudience.BIKE,
            com.motofuel.tracker.data.StoreCategory.HELMET
        )
        assertTrue(helmetItems.any { it.id == "riding_gloves" })
        val carElec = com.motofuel.tracker.data.StoreCatalog.filterProducts(
            com.motofuel.tracker.data.StoreAudience.CAR,
            com.motofuel.tracker.data.StoreCategory.ELECTRICAL
        )
        assertTrue(carElec.any { it.id == "car_dashcam" })
    }

    @Test
    fun pumpAndOdometerOcr_parseDisplaysAccurately() {
        // 1. Labeled petrol pump display
        val labeledPump = "SALE 1000.00\nVOLUME 9.52\nRATE 105.04"
        val p1 = com.motofuel.tracker.data.PumpOcr.parsePumpDisplay(labeledPump)
        assertEquals(1000.0, p1.totalCost!!, 0.01)
        assertEquals(9.52, p1.liters!!, 0.01)
        assertEquals(105.04, p1.pricePerLiter!!, 0.01)

        // 2. Unlabeled LED stack (resolved by Rate * Liters ~= Amount cross-check!)
        val ledStack = "500.00\n4.76\n105.04"
        val p2 = com.motofuel.tracker.data.PumpOcr.parsePumpDisplay(ledStack)
        assertEquals(500.0, p2.totalCost!!, 0.01)
        assertEquals(4.76, p2.liters!!, 0.01)
        assertEquals(105.04, p2.pricePerLiter!!, 0.01)

        // 3. Bike/Car ODO vs TRIP LCD display
        val odoText = "ODO 12345 km"
        val o1 = com.motofuel.tracker.data.PumpOcr.parseOdometerDisplay(odoText, preferTrip = false)
        assertEquals(12345.0, o1.readingKm!!, 0.1)
        assertFalse(o1.detectedTrip)

        val tripText = "TRIP A 245.6"
        val t1 = com.motofuel.tracker.data.PumpOcr.parseOdometerDisplay(tripText, preferTrip = true)
        assertEquals(245.6, t1.readingKm!!, 0.1)
        assertTrue(t1.detectedTrip)

        // 4. Real-world noisy LED with DENSITY line & S/O character swaps + dropped dot on rate
        val noisyPump = "DENSITY 745.2\nS00.00\n4.76\n1O504"
        val p3 = com.motofuel.tracker.data.PumpOcr.parsePumpDisplay(noisyPump)
        assertTrue(p3.mathVerified)
        assertEquals(500.0, p3.totalCost!!, 0.01)
        assertEquals(4.76, p3.liters!!, 0.01)
        assertEquals(105.04, p3.pricePerLiter!!, 0.01)

        // 5. Real Tokheim-style pump layout (labels below values + Density Kg/m³)
        val realPump = "Amount (₹)\n1450.10\n12.53\nVolume (L)\n756.2 115.73\nDensity (Kg/m³) Rate (₹/L)"
        val p4 = com.motofuel.tracker.data.PumpOcr.parsePumpDisplay(realPump)
        assertTrue(p4.mathVerified)
        assertEquals(1450.10, p4.totalCost!!, 0.01)
        assertEquals(12.53, p4.liters!!, 0.01)
        assertEquals(115.73, p4.pricePerLiter!!, 0.01)

        // 6. Real bike cluster extracting BOTH ODO & Trip while ignoring Avg km/h & Time
        val realCluster = "Trip 1\n194.1km\nAvg\n21km/h\nTime\n9h 3m\n30 Dec\nGEAR 0\n2141\nODO 39326km"
        val c1 = com.motofuel.tracker.data.PumpOcr.parseOdometerDisplay(realCluster, preferTrip = false)
        assertEquals(39326.0, c1.odoKm!!, 0.1)
        assertEquals(194.1, c1.tripKm!!, 0.1)
        assertEquals(39326.0, c1.readingKm!!, 0.1)
        assertFalse(c1.detectedTrip)

        val c2 = com.motofuel.tracker.data.PumpOcr.parseOdometerDisplay(realCluster, preferTrip = true)
        assertEquals(194.1, c2.readingKm!!, 0.1)
        assertTrue(c2.detectedTrip)

        // 7. All 3 decimals dropped by 7-segment OCR (145010, 1253, 11573)
        val droppedDots = "Amount\n145010\n1253\nVolume\n11573\nRate"
        val p5 = com.motofuel.tracker.data.PumpOcr.parsePumpDisplay(droppedDots)
        assertTrue(p5.mathVerified)
        assertEquals(1450.10, p5.totalCost!!, 0.01)
        assertEquals(12.53, p5.liters!!, 0.01)
        assertEquals(115.73, p5.pricePerLiter!!, 0.01)
    }

    @Test
    fun vehiclePowertrains_scooterEvAndHybridUnits() {
        assertEquals(
            listOf(com.motofuel.tracker.model.FuelType.PETROL, com.motofuel.tracker.model.FuelType.EV),
            com.motofuel.tracker.model.VehicleType.SCOOTER.allowedPowertrains
        )
        assertTrue(com.motofuel.tracker.model.VehicleType.CAR.allowedPowertrains.contains(com.motofuel.tracker.model.FuelType.DIESEL))
        assertTrue(com.motofuel.tracker.model.VehicleType.CAR.allowedPowertrains.contains(com.motofuel.tracker.model.FuelType.HYBRID))
        assertTrue(com.motofuel.tracker.model.VehicleType.CAR.allowedPowertrains.contains(com.motofuel.tracker.model.FuelType.EV))

        assertEquals("kWh", com.motofuel.tracker.model.FuelType.EV.quantityUnit)
        assertEquals("km/kWh", com.motofuel.tracker.model.FuelType.EV.efficiencyUnit)
        assertEquals("Battery (kWh)", com.motofuel.tracker.model.FuelType.EV.capacityLabel)
        assertEquals("+ Charge", com.motofuel.tracker.model.FuelType.EV.actionLabel)
        assertEquals("kg", com.motofuel.tracker.model.FuelType.CNG.quantityUnit)
        assertEquals("km/L", com.motofuel.tracker.model.FuelType.HYBRID.efficiencyUnit)
    }

    @Test
    fun mixedUnits_doNotCorruptMileageOrMonthlyTotals() {
        val now = 1_760_000_000_000L
        val testMonth = java.time.YearMonth.from(
            java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        )
        val entries = listOf(
            FuelEntry(id = 1, odometerKm = 1000.0, liters = 10.0, totalCost = 1050.0, isFullTank = true, fuelType = com.motofuel.tracker.model.FuelType.PETROL, timestampMs = now - 30 * 86_400_000L),
            FuelEntry(id = 2, odometerKm = 1200.0, liters = 10.0, totalCost = 1050.0, isFullTank = true, fuelType = com.motofuel.tracker.model.FuelType.PETROL, timestampMs = now - 20 * 86_400_000L),
            FuelEntry(id = 3, odometerKm = 1300.0, liters = 5.0, totalCost = 440.0, isFullTank = true, fuelType = com.motofuel.tracker.model.FuelType.CNG, timestampMs = now - 3 * 86_400_000L),
            FuelEntry(id = 4, odometerKm = 1425.0, liters = 5.0, totalCost = 440.0, isFullTank = true, fuelType = com.motofuel.tracker.model.FuelType.CNG, timestampMs = now - 1 * 86_400_000L)
        )
        val settings = BikeSettings(tankCapacityL = 12.0, serviceIntervalKm = 6000.0)
        val stats = FuelCalculator.compute(entries, settings, currentMonth = testMonth, nowMs = now)
        // Primary unit follows latest entry (CNG): 125 km / 5 kg = 25.0 km/kg (must NOT mix with Petrol!)
        assertEquals(25.0, stats.overallAvgMileageKmPerL!!, 0.01)
        assertEquals(20.0, stats.fuelTypeAverages[com.motofuel.tracker.model.FuelType.PETROL]!!, 0.01)
        assertEquals(25.0, stats.fuelTypeAverages[com.motofuel.tracker.model.FuelType.CNG]!!, 0.01)
        assertEquals(88.0, stats.avgPricePerLiter!!, 0.01)
        assertEquals(10.0, stats.monthlyLiters, 0.01)
    }

    @Test
    fun timeBasedServiceReminder_marksDueAndOverdueByDays() {
        val now = 1_760_000_000_000L
        val overdueSettings = BikeSettings(
            currentOdometerKm = 5000.0,
            lastServiceOdometerKm = 4500.0,
            serviceIntervalKm = 6000.0,
            serviceIntervalDays = 180,
            lastServiceDateMs = now - 200L * 86_400_000L
        )
        val overdueStats = FuelCalculator.compute(emptyList(), overdueSettings, nowMs = now)
        assertTrue(overdueStats.isServiceOverdue)
        assertEquals(-20L, overdueStats.daysToService)

        val soonSettings = overdueSettings.copy(lastServiceDateMs = now - 170L * 86_400_000L)
        val soonStats = FuelCalculator.compute(emptyList(), soonSettings, nowMs = now)
        assertFalse(soonStats.isServiceOverdue)
        assertTrue(soonStats.isServiceDueSoon)
        assertEquals(10L, soonStats.daysToService)
    }

    @Test
    fun commercialModeAndRenewalUrls_defaultsAndProfitMath() {
        val v = com.motofuel.tracker.model.Vehicle(
            id = 2L,
            name = "Gig Scooter",
            type = com.motofuel.tracker.model.VehicleType.SCOOTER,
            defaultFuelType = com.motofuel.tracker.model.FuelType.EV,
            isCommercial = true,
            maintReservePerKm = 0.65
        )
        val earn = com.motofuel.tracker.model.EarningsEntry(
            id = 1L,
            vehicleId = 2L,
            amountInr = 1450.0,
            distanceKm = 100.0,
            platform = "Swiggy"
        )
        val fuelCostPerKm = 2.0
        val net = earn.amountInr - earn.distanceKm * (fuelCostPerKm + v.maintReservePerKm)
        assertEquals(1185.0, net, 0.01)
        assertTrue(v.isCommercial)
        assertEquals(0.40, com.motofuel.tracker.model.Vehicle().maintReservePerKm, 0.001)
        assertFalse(com.motofuel.tracker.model.Vehicle().isCommercial)
        assertTrue(com.motofuel.tracker.data.StoreCatalog.insuranceUrlFor(com.motofuel.tracker.model.VehicleType.SCOOTER).contains("scooter"))
        assertTrue(com.motofuel.tracker.data.StoreCatalog.insuranceUrlFor(com.motofuel.tracker.model.VehicleType.CAR).contains("car"))
    }
}
