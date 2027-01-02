package com.motofuel.tracker.data

import android.content.Context
import com.motofuel.tracker.model.AppTheme
import com.motofuel.tracker.model.BikeSettings

class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): BikeSettings = BikeSettings(
        bikeName = prefs.getString(KEY_BIKE_NAME, "My Vehicle")?.ifBlank { "My Vehicle" } ?: "My Vehicle",
        currencySymbol = "₹",
        tankCapacityL = prefs.getFloat(KEY_TANK_CAP, 14f).toDouble(),
        lowFuelWarningKm = prefs.getFloat(KEY_LOW_FUEL_KM, 60f).toDouble(),
        currentOdometerKm = prefs.getFloat(KEY_CURRENT_ODO, 0f).toDouble(),
        serviceIntervalKm = prefs.getFloat(KEY_SERVICE_INTERVAL, 6000f).toDouble(),
        lastServiceOdometerKm = prefs.getFloat(KEY_LAST_SERVICE_ODO, 0f).toDouble(),
        theme = AppTheme.fromId(prefs.getString(KEY_THEME, AppTheme.TITANIUM.id)),
        widgetOpacityPercent = prefs.getInt(KEY_WIDGET_OPACITY, 100).coerceIn(25, 100),
        notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS, true),
        activeVehicleId = prefs.getLong(KEY_ACTIVE_VEHICLE_ID, 1L).coerceAtLeast(1L),
        docsLockEnabled = prefs.getBoolean(KEY_DOCS_LOCK, false),
        docsGridView = prefs.getBoolean(KEY_DOCS_GRID, false),
        onboardingDone = prefs.getBoolean(KEY_ONBOARDING_DONE, false),
        lastBackupMs = prefs.getLong(KEY_LAST_BACKUP_MS, 0L).takeIf { it > 0L }
    )

    fun save(settings: BikeSettings) {
        prefs.edit()
            .putString(KEY_BIKE_NAME, settings.bikeName.trim().ifBlank { "My Vehicle" })
            .putString(KEY_CURRENCY, "₹")
            .putFloat(KEY_TANK_CAP, settings.tankCapacityL.coerceAtLeast(1.0).toFloat())
            .putFloat(KEY_LOW_FUEL_KM, settings.lowFuelWarningKm.coerceAtLeast(10.0).toFloat())
            .putFloat(KEY_CURRENT_ODO, settings.currentOdometerKm.coerceAtLeast(0.0).toFloat())
            .putFloat(KEY_SERVICE_INTERVAL, settings.serviceIntervalKm.coerceAtLeast(100.0).toFloat())
            .putFloat(KEY_LAST_SERVICE_ODO, settings.lastServiceOdometerKm.coerceAtLeast(0.0).toFloat())
            .putString(KEY_THEME, settings.theme.id)
            .putInt(KEY_WIDGET_OPACITY, settings.widgetOpacityPercent.coerceIn(25, 100))
            .putBoolean(KEY_NOTIFICATIONS, settings.notificationsEnabled)
            .putLong(KEY_ACTIVE_VEHICLE_ID, settings.activeVehicleId.coerceAtLeast(1L))
            .putBoolean(KEY_DOCS_LOCK, settings.docsLockEnabled)
            .putBoolean(KEY_DOCS_GRID, settings.docsGridView)
            .putBoolean(KEY_ONBOARDING_DONE, settings.onboardingDone)
            .putLong(KEY_LAST_BACKUP_MS, settings.lastBackupMs ?: 0L)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "motofuel_settings"
        private const val KEY_BIKE_NAME = "bike_name"
        private const val KEY_CURRENCY = "currency_symbol"
        private const val KEY_TANK_CAP = "tank_capacity_l"
        private const val KEY_LOW_FUEL_KM = "low_fuel_warning_km"
        private const val KEY_CURRENT_ODO = "current_odometer_km"
        private const val KEY_SERVICE_INTERVAL = "service_interval_km"
        private const val KEY_LAST_SERVICE_ODO = "last_service_odometer_km"
        private const val KEY_THEME = "app_theme"
        private const val KEY_WIDGET_OPACITY = "widget_opacity_pct"
        private const val KEY_NOTIFICATIONS = "notifications_enabled"
        private const val KEY_ACTIVE_VEHICLE_ID = "active_vehicle_id"
        private const val KEY_DOCS_LOCK = "docs_lock_enabled"
        private const val KEY_DOCS_GRID = "docs_grid_view"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_LAST_BACKUP_MS = "last_backup_ms"
    }
}
