package com.motofuel.tracker.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.motofuel.tracker.data.FuelCalculator
import com.motofuel.tracker.data.FuelDatabase
import com.motofuel.tracker.data.SettingsStore
import com.motofuel.tracker.widget.WidgetUpdater

class DailyCheckReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            AlertNotifier.scheduleDailyCheck(context)
        }
        val baseSettings = SettingsStore(context).load()
        val db = FuelDatabase(context)
        val vehicles = db.getAllVehicles()
        if (vehicles.isEmpty()) {
            val entries = db.getAllEntries(baseSettings.activeVehicleId)
            val maintenance = db.getAllMaintenance(baseSettings.activeVehicleId)
            val documents = db.getDocuments(baseSettings.activeVehicleId)
            val stats = FuelCalculator.compute(entries, baseSettings, maintenance = maintenance)
            AlertNotifier.checkAndNotify(context, baseSettings, stats, maintenance, documents, forceDaily = true)
        } else {
            val alertedSharedDocIds = mutableSetOf<Long>()
            vehicles.forEach { v ->
                val vSettings = baseSettings.copy(
                    bikeName = v.name,
                    currencySymbol = "₹",
                    tankCapacityL = v.tankCapacityL,
                    lowFuelWarningKm = v.lowFuelWarningKm,
                    currentOdometerKm = v.currentOdometerKm,
                    serviceIntervalKm = v.serviceIntervalKm,
                    lastServiceOdometerKm = v.lastServiceOdometerKm,
                    activeVehicleId = v.id
                )
                val entries = db.getAllEntries(v.id)
                val maintenance = db.getAllMaintenance(v.id)
                val docs = db.getDocuments(v.id).filter { doc ->
                    if (!doc.isShared) true
                    else alertedSharedDocIds.add(doc.id)
                }
                val stats = FuelCalculator.compute(entries, vSettings, maintenance = maintenance)
                AlertNotifier.checkAndNotify(context, vSettings, stats, maintenance, docs, forceDaily = true)
            }
        }
        WidgetUpdater.updateAll(context)
    }
}
