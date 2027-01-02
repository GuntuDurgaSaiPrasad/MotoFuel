package com.motofuel.tracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.motofuel.tracker.MainActivity
import com.motofuel.tracker.QuickLogActivity
import com.motofuel.tracker.QuickOdoActivity
import com.motofuel.tracker.R
import com.motofuel.tracker.data.FuelCalculator
import com.motofuel.tracker.data.FuelDatabase
import com.motofuel.tracker.data.SettingsStore
import com.motofuel.tracker.model.AlertStatus
import com.motofuel.tracker.model.AppTheme
import com.motofuel.tracker.model.BikeSettings
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.FuelStats

object WidgetUpdater {

    private const val REQ_OPEN_APP = 1001
    private const val REQ_QUICK_FILL = 1002
    private const val REQ_COMPACT_OPEN = 1003
    private const val REQ_COMPACT_FILL = 1004
    private const val REQ_QUICK_ODO = 1005

    private data class WidgetStyle(
        val bgRes: Int,
        val tileBgRes: Int,
        val fillBtnBgRes: Int,
        val fillBtnTextColor: Int,
        val titleColor: Int,
        val valueColor: Int,
        val labelColor: Int,
        val mutedColor: Int,
        val accentColor: Int,
        val secondaryColor: Int,
        val goodText: Int,
        val goodPillRes: Int,
        val warnText: Int,
        val warnPillRes: Int,
        val alertText: Int,
        val alertPillRes: Int,
        val neutralText: Int,
        val neutralPillRes: Int
    )

    private fun styleFor(context: Context, theme: AppTheme): WidgetStyle {
        return when (theme) {
            AppTheme.TITANIUM -> WidgetStyle(
                bgRes = R.drawable.widget_bg_titanium,
                tileBgRes = R.drawable.widget_tile_titanium,
                fillBtnBgRes = R.drawable.widget_btn_titanium,
                fillBtnTextColor = Color.parseColor("#FFFFFF"),
                titleColor = Color.parseColor("#0F172A"),
                valueColor = Color.parseColor("#0F172A"),
                labelColor = Color.parseColor("#64748B"),
                mutedColor = Color.parseColor("#475569"),
                accentColor = Color.parseColor("#2563EB"),
                secondaryColor = Color.parseColor("#0F766E"),
                goodText = Color.parseColor("#15803D"),
                goodPillRes = R.drawable.widget_pill_good_light,
                warnText = Color.parseColor("#B45309"),
                warnPillRes = R.drawable.widget_pill_warn_light,
                alertText = Color.parseColor("#DC2626"),
                alertPillRes = R.drawable.widget_pill_alert_light,
                neutralText = Color.parseColor("#0F172A"),
                neutralPillRes = R.drawable.widget_pill_neutral_light
            )
            AppTheme.RALLY -> WidgetStyle(
                bgRes = R.drawable.widget_bg_rally,
                tileBgRes = R.drawable.widget_tile_rally,
                fillBtnBgRes = R.drawable.widget_btn_rally,
                fillBtnTextColor = Color.parseColor("#0E0A07"),
                titleColor = Color.parseColor("#FAF5EE"),
                valueColor = Color.parseColor("#FFFFFF"),
                labelColor = Color.parseColor("#9C8A77"),
                mutedColor = Color.parseColor("#B8A896"),
                accentColor = Color.parseColor("#FF6B1A"),
                secondaryColor = Color.parseColor("#F5C451"),
                goodText = Color.parseColor("#4ADE80"),
                goodPillRes = R.drawable.widget_pill_good,
                warnText = Color.parseColor("#F5C451"),
                warnPillRes = R.drawable.widget_pill_warn,
                alertText = Color.parseColor("#FB7185"),
                alertPillRes = R.drawable.widget_pill_alert,
                neutralText = Color.parseColor("#FAF5EE"),
                neutralPillRes = R.drawable.widget_pill_neutral
            )
            AppTheme.CYBER -> WidgetStyle(
                bgRes = R.drawable.widget_bg_cyber,
                tileBgRes = R.drawable.widget_tile_cyber,
                fillBtnBgRes = R.drawable.widget_btn_cyber,
                fillBtnTextColor = Color.parseColor("#060314"),
                titleColor = Color.parseColor("#F4F3FF"),
                valueColor = Color.parseColor("#FFFFFF"),
                labelColor = Color.parseColor("#7E78B3"),
                mutedColor = Color.parseColor("#9C96C9"),
                accentColor = Color.parseColor("#00F0FF"),
                secondaryColor = Color.parseColor("#FF2E93"),
                goodText = Color.parseColor("#34D399"),
                goodPillRes = R.drawable.widget_pill_good,
                warnText = Color.parseColor("#FBBF24"),
                warnPillRes = R.drawable.widget_pill_warn,
                alertText = Color.parseColor("#FF4D6D"),
                alertPillRes = R.drawable.widget_pill_alert,
                neutralText = Color.parseColor("#F4F3FF"),
                neutralPillRes = R.drawable.widget_pill_neutral
            )
            AppTheme.STEALTH -> WidgetStyle(
                bgRes = R.drawable.widget_bg_stealth,
                tileBgRes = R.drawable.widget_tile_stealth,
                fillBtnBgRes = R.drawable.widget_btn_stealth,
                fillBtnTextColor = Color.parseColor("#050800"),
                titleColor = Color.parseColor("#FFFFFF"),
                valueColor = Color.parseColor("#FFFFFF"),
                labelColor = Color.parseColor("#6B7280"),
                mutedColor = Color.parseColor("#9CA3AF"),
                accentColor = Color.parseColor("#A3E635"),
                secondaryColor = Color.parseColor("#E5E7EB"),
                goodText = Color.parseColor("#A3E635"),
                goodPillRes = R.drawable.widget_pill_good,
                warnText = Color.parseColor("#FBBF24"),
                warnPillRes = R.drawable.widget_pill_warn,
                alertText = Color.parseColor("#F87171"),
                alertPillRes = R.drawable.widget_pill_alert,
                neutralText = Color.parseColor("#E5E7EB"),
                neutralPillRes = R.drawable.widget_pill_neutral
            )
        }
    }

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val settings = SettingsStore(context).load()
        val db = FuelDatabase(context)
        val activeV = db.getAllVehicles().firstOrNull { it.id == settings.activeVehicleId }
        val fuelType = activeV?.defaultFuelType ?: com.motofuel.tracker.model.FuelType.PETROL
        val merged = if (activeV != null) settings.copy(serviceIntervalDays = activeV.serviceIntervalDays, lastServiceDateMs = activeV.lastServiceDateMs) else settings
        val entries = db.getAllEntries(merged.activeVehicleId)
        val maintenance = db.getAllMaintenance(merged.activeVehicleId)
        val stats = FuelCalculator.compute(entries, merged, maintenance = maintenance)

        val dashboardIds = manager.getAppWidgetIds(
            ComponentName(context, MotoFuelWidgetProvider::class.java)
        )
        for (id in dashboardIds) {
            manager.updateAppWidget(id, buildDashboardViews(context, merged, stats, fuelType))
        }

        val compactIds = manager.getAppWidgetIds(
            ComponentName(context, MotoFuelCompactWidgetProvider::class.java)
        )
        for (id in compactIds) {
            manager.updateAppWidget(id, buildCompactViews(context, merged, stats, fuelType))
        }
    }

    fun updateDashboard(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val settings = SettingsStore(context).load()
        val db = FuelDatabase(context)
        val activeV = db.getAllVehicles().firstOrNull { it.id == settings.activeVehicleId }
        val fuelType = activeV?.defaultFuelType ?: com.motofuel.tracker.model.FuelType.PETROL
        val merged = if (activeV != null) settings.copy(serviceIntervalDays = activeV.serviceIntervalDays, lastServiceDateMs = activeV.lastServiceDateMs) else settings
        val stats = FuelCalculator.compute(
            db.getAllEntries(merged.activeVehicleId),
            merged,
            maintenance = db.getAllMaintenance(merged.activeVehicleId)
        )
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildDashboardViews(context, merged, stats, fuelType))
        }
    }

    fun updateCompact(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val settings = SettingsStore(context).load()
        val db = FuelDatabase(context)
        val activeV = db.getAllVehicles().firstOrNull { it.id == settings.activeVehicleId }
        val fuelType = activeV?.defaultFuelType ?: com.motofuel.tracker.model.FuelType.PETROL
        val merged = if (activeV != null) settings.copy(serviceIntervalDays = activeV.serviceIntervalDays, lastServiceDateMs = activeV.lastServiceDateMs) else settings
        val stats = FuelCalculator.compute(
            db.getAllEntries(merged.activeVehicleId),
            merged,
            maintenance = db.getAllMaintenance(merged.activeVehicleId)
        )
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildCompactViews(context, merged, stats, fuelType))
        }
    }

    fun requestPinWidget(context: Context, compact: Boolean): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(
            context,
            if (compact) MotoFuelCompactWidgetProvider::class.java else MotoFuelWidgetProvider::class.java
        )
        return manager.requestPinAppWidget(provider, null, null)
    }

    private fun buildDashboardViews(
        context: Context,
        settings: BikeSettings,
        stats: FuelStats,
        fuelType: com.motofuel.tracker.model.FuelType = com.motofuel.tracker.model.FuelType.PETROL
    ): RemoteViews {
        val s = styleFor(context, settings.theme)
        val bgAlpha = ((settings.widgetOpacityPercent.coerceIn(25, 100) / 100f) * 255f).toInt()
        val views = RemoteViews(context.packageName, R.layout.widget_motofuel)

        // Glass / opacity background layer
        views.setImageViewResource(R.id.widget_bg_image, s.bgRes)
        views.setInt(R.id.widget_bg_image, "setImageAlpha", bgAlpha)

        views.setInt(R.id.widget_tile_avg, "setBackgroundResource", s.tileBgRes)
        views.setInt(R.id.widget_tile_month, "setBackgroundResource", s.tileBgRes)
        views.setInt(R.id.widget_tile_cost, "setBackgroundResource", s.tileBgRes)
        views.setInt(R.id.widget_btn_odo, "setBackgroundResource", s.neutralPillRes)
        views.setTextColor(R.id.widget_btn_odo, s.neutralText)
        views.setInt(R.id.widget_btn_fill, "setBackgroundResource", s.fillBtnBgRes)
        views.setTextColor(R.id.widget_btn_fill, s.fillBtnTextColor)
        views.setTextViewText(R.id.widget_btn_fill, fuelType.actionLabel)

        views.setTextColor(R.id.widget_bike_name, s.titleColor)
        views.setTextColor(R.id.widget_last_mileage, s.valueColor)
        views.setTextColor(R.id.widget_mileage_unit, s.mutedColor)
        views.setTextViewText(R.id.widget_mileage_unit, fuelType.efficiencyUnit)
        views.setTextColor(R.id.widget_label_avg, s.labelColor)
        views.setTextViewText(R.id.widget_label_avg, "AVG ${fuelType.efficiencyUnit.uppercase()}")
        views.setTextColor(R.id.widget_label_month, s.labelColor)
        views.setTextColor(R.id.widget_label_cost, s.labelColor)
        views.setTextColor(R.id.widget_avg_mileage, s.valueColor)
        views.setTextColor(R.id.widget_monthly_spend, s.accentColor)
        views.setTextColor(R.id.widget_cost_per_km, s.secondaryColor)
        views.setTextColor(R.id.widget_range_label, s.titleColor)

        views.setTextViewText(R.id.widget_bike_name, settings.bikeName)
        views.setTextViewText(R.id.widget_last_mileage, Formatters.mileage(stats.lastTankMileageKmPerL))
        views.setTextViewText(R.id.widget_avg_mileage, Formatters.mileage(stats.overallAvgMileageKmPerL))
        views.setTextViewText(R.id.widget_monthly_spend, Formatters.money(stats.monthlySpend, settings.currencySymbol))
        views.setTextViewText(R.id.widget_cost_per_km, Formatters.costPerKmCompact(stats.costPerKm, settings.currencySymbol))

        val delta = stats.mileageDeltaVsAvg
        if (delta != null) {
            views.setTextViewText(R.id.widget_delta, Formatters.signedDelta(delta))
            views.setTextColor(R.id.widget_delta, if (delta >= 0.0) s.goodText else s.alertText)
            views.setViewVisibility(R.id.widget_delta, View.VISIBLE)
        } else if (stats.lastTankIsEstimated) {
            views.setTextViewText(R.id.widget_delta, "est.")
            views.setTextColor(R.id.widget_delta, s.warnText)
            views.setViewVisibility(R.id.widget_delta, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.widget_delta, View.GONE)
        }

        when (stats.status) {
            AlertStatus.LOW_FUEL -> {
                views.setTextViewText(R.id.widget_status_pill, if (fuelType.isElectric) "LOW CHG" else "LOW FUEL")
                views.setTextColor(R.id.widget_status_pill, s.alertText)
                views.setInt(R.id.widget_status_pill, "setBackgroundResource", s.alertPillRes)
            }
            AlertStatus.SERVICE_OVERDUE -> {
                views.setTextViewText(R.id.widget_status_pill, "SERVICE!")
                views.setTextColor(R.id.widget_status_pill, s.alertText)
                views.setInt(R.id.widget_status_pill, "setBackgroundResource", s.alertPillRes)
            }
            AlertStatus.SERVICE_DUE -> {
                views.setTextViewText(R.id.widget_status_pill, "SVC SOON")
                views.setTextColor(R.id.widget_status_pill, s.warnText)
                views.setInt(R.id.widget_status_pill, "setBackgroundResource", s.warnPillRes)
            }
            AlertStatus.NO_DATA -> {
                views.setTextViewText(R.id.widget_status_pill, "START")
                views.setTextColor(R.id.widget_status_pill, s.neutralText)
                views.setInt(R.id.widget_status_pill, "setBackgroundResource", s.neutralPillRes)
            }
            AlertStatus.GOOD -> {
                views.setTextViewText(R.id.widget_status_pill, "GOOD")
                views.setTextColor(R.id.widget_status_pill, s.goodText)
                views.setInt(R.id.widget_status_pill, "setBackgroundResource", s.goodPillRes)
            }
        }

        val rangeText = if (stats.estimatedRangeKm != null) {
            val daysPart = stats.estimatedDaysLeft?.let { " (~${it}d)" } ?: ""
            "Range ~${Formatters.km(stats.estimatedRangeKm)}$daysPart"
        } else if (stats.entryCount == 1) {
            "Log 1 more fill for range"
        } else {
            "Est. range: —"
        }
        views.setTextViewText(R.id.widget_range_label, rangeText)

        val reminderText: String
        val reminderColor: Int
        when {
            stats.entryCount == 0 -> {
                reminderText = "Tap ${fuelType.actionLabel} to start"
                reminderColor = s.mutedColor
            }
            stats.isLowFuel -> {
                reminderText = if (fuelType.isElectric) "Charge soon!" else "Fill up soon!"
                reminderColor = s.alertText
            }
            stats.overdueMaintenanceCount > 0 -> {
                reminderText = "${stats.overdueMaintenanceCount} maint overdue"
                reminderColor = s.alertText
            }
            stats.isServiceOverdue -> {
                reminderText = "Svc overdue ${Formatters.km(-stats.kmToService)}"
                reminderColor = s.alertText
            }
            stats.dueMaintenanceCount > 0 -> {
                reminderText = "${stats.dueMaintenanceCount} maint soon"
                reminderColor = s.warnText
            }
            stats.isServiceDueSoon -> {
                reminderText = "Svc in ${Formatters.km(stats.kmToService)}"
                reminderColor = s.warnText
            }
            else -> {
                reminderText = "Svc in ${Formatters.km(stats.kmToService)}"
                reminderColor = s.mutedColor
            }
        }
        views.setTextViewText(R.id.widget_reminder, reminderText)
        views.setTextColor(R.id.widget_reminder, reminderColor)

        val pct = (stats.rangeFraction * 100f).toInt().coerceIn(0, 100)
        applyProgress(
            views,
            pct,
            stats.isLowFuel || (stats.estimatedRangeKm != null && pct <= 20),
            pct in 21..40,
            R.id.widget_progress_good,
            R.id.widget_progress_warn,
            R.id.widget_progress_low
        )

        views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context, REQ_OPEN_APP))
        views.setOnClickPendingIntent(R.id.widget_btn_odo, quickOdoPendingIntent(context, REQ_QUICK_ODO))
        views.setOnClickPendingIntent(R.id.widget_btn_fill, quickFillPendingIntent(context, REQ_QUICK_FILL))

        return views
    }

    private fun buildCompactViews(
        context: Context,
        settings: BikeSettings,
        stats: FuelStats,
        fuelType: com.motofuel.tracker.model.FuelType = com.motofuel.tracker.model.FuelType.PETROL
    ): RemoteViews {
        val s = styleFor(context, settings.theme)
        val bgAlpha = ((settings.widgetOpacityPercent.coerceIn(25, 100) / 100f) * 255f).toInt()
        val views = RemoteViews(context.packageName, R.layout.widget_motofuel_compact)

        views.setImageViewResource(R.id.compact_bg_image, s.bgRes)
        views.setInt(R.id.compact_bg_image, "setImageAlpha", bgAlpha)
        views.setInt(R.id.compact_btn_fill, "setBackgroundResource", s.fillBtnBgRes)
        views.setTextColor(R.id.compact_btn_fill, s.fillBtnTextColor)
        views.setTextColor(R.id.compact_bike_name, s.titleColor)
        views.setTextColor(R.id.compact_mileage, s.valueColor)
        views.setTextColor(R.id.compact_unit, s.mutedColor)
        views.setTextViewText(R.id.compact_unit, fuelType.efficiencyUnit)
        views.setTextColor(R.id.compact_spend, s.accentColor)

        views.setTextViewText(R.id.compact_bike_name, settings.bikeName)
        views.setTextViewText(R.id.compact_mileage, Formatters.mileage(stats.lastTankMileageKmPerL))
        views.setTextViewText(R.id.compact_spend, "Month: ${Formatters.money(stats.monthlySpend, settings.currencySymbol)}")

        val rangeStr = if (stats.estimatedRangeKm != null) {
            "~${Formatters.km(stats.estimatedRangeKm)} left"
        } else {
            if (fuelType.isElectric) "Tap + to log charge" else "Tap + to log fill"
        }
        views.setTextViewText(R.id.compact_range, rangeStr)
        views.setTextColor(R.id.compact_range, if (stats.isLowFuel) s.alertText else s.mutedColor)

        val pct = (stats.rangeFraction * 100f).toInt().coerceIn(0, 100)
        applyProgress(
            views,
            pct,
            stats.isLowFuel || (stats.estimatedRangeKm != null && pct <= 20),
            pct in 21..40,
            R.id.compact_progress_good,
            R.id.compact_progress_warn,
            R.id.compact_progress_low
        )

        views.setOnClickPendingIntent(R.id.compact_root, openAppPendingIntent(context, REQ_COMPACT_OPEN))
        views.setOnClickPendingIntent(R.id.compact_btn_fill, quickFillPendingIntent(context, REQ_COMPACT_FILL))

        return views
    }

    private fun applyProgress(
        views: RemoteViews,
        pct: Int,
        isLow: Boolean,
        isWarn: Boolean,
        goodId: Int,
        warnId: Int,
        lowId: Int
    ) {
        when {
            isLow -> {
                views.setViewVisibility(goodId, View.GONE)
                views.setViewVisibility(warnId, View.GONE)
                views.setViewVisibility(lowId, View.VISIBLE)
                views.setProgressBar(lowId, 100, pct, false)
            }
            isWarn -> {
                views.setViewVisibility(goodId, View.GONE)
                views.setViewVisibility(warnId, View.VISIBLE)
                views.setViewVisibility(lowId, View.GONE)
                views.setProgressBar(warnId, 100, pct, false)
            }
            else -> {
                views.setViewVisibility(goodId, View.VISIBLE)
                views.setViewVisibility(warnId, View.GONE)
                views.setViewVisibility(lowId, View.GONE)
                views.setProgressBar(goodId, 100, pct, false)
            }
        }
    }

    private fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun quickFillPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, QuickLogActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun quickOdoPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, QuickOdoActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
