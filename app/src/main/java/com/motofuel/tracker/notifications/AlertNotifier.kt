package com.motofuel.tracker.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.motofuel.tracker.MainActivity
import com.motofuel.tracker.R
import com.motofuel.tracker.model.BikeSettings
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.FuelStats
import com.motofuel.tracker.model.MaintenanceEntry
import com.motofuel.tracker.model.VehicleDocument
import java.time.LocalDate
import java.time.ZoneId

object AlertNotifier {

    const val CHANNEL_ID = "motofuel_alerts"
    private const val PREFS_NAME = "motofuel_alert_state"
    private const val KEY_LOW_FUEL_SIG = "last_low_fuel_sig"
    private const val KEY_SERVICE_SIG = "last_service_sig"
    private const val KEY_MAINT_DATE = "last_maint_alert_day"
    private const val KEY_DOC_DATE = "last_doc_alert_day"

    private const val NOTIF_LOW_FUEL = 2001
    private const val NOTIF_SERVICE = 2002
    private const val NOTIF_MAINT = 2003
    private const val NOTIF_DOC = 2004
    private const val NOTIF_TEST = 2099
    private const val REQ_DAILY_ALARM = 3001

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Fuel & Service Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts for low estimated range, service intervals, and maintenance due dates"
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun scheduleDailyCheck(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, DailyCheckReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            REQ_DAILY_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAt = System.currentTimeMillis() + AlarmManager.INTERVAL_HALF_DAY
        alarm.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            AlarmManager.INTERVAL_DAY,
            pending
        )
    }

    private fun notifId(vehicleId: Long, kind: Int): Int =
        2000 + ((vehicleId.coerceAtLeast(1L).toInt() % 80) * 10) + kind

    fun clearVehicleAlertState(context: Context, vehicleId: Long) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove("${KEY_LOW_FUEL_SIG}_$vehicleId")
            .remove("${KEY_SERVICE_SIG}_$vehicleId")
            .remove("${KEY_MAINT_DATE}_$vehicleId")
            .remove("${KEY_DOC_DATE}_$vehicleId")
            .apply()
    }

    fun checkAndNotify(
        context: Context,
        settings: BikeSettings,
        stats: FuelStats,
        maintenance: List<MaintenanceEntry>,
        documents: List<VehicleDocument> = emptyList(),
        forceDaily: Boolean = false
    ) {
        if (!settings.notificationsEnabled || !hasNotificationPermission(context)) return
        ensureChannel(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val vId = settings.activeVehicleId.coerceAtLeast(1L)
        val lowFuelKey = "${KEY_LOW_FUEL_SIG}_$vId"
        val serviceKey = "${KEY_SERVICE_SIG}_$vId"
        val maintKey = "${KEY_MAINT_DATE}_$vId"
        val docKey = "${KEY_DOC_DATE}_$vId"

        // 1. Low fuel alert (deduplicated per vehicle + fill-up)
        if (stats.isLowFuel && stats.estimatedRangeKm != null) {
            val sig = "${stats.lastFillTimestampMs ?: 0L}_${stats.isLowFuel}"
            if (prefs.getString(lowFuelKey, null) != sig) {
                post(
                    context = context,
                    id = notifId(vId, 1),
                    title = "Low range on ${settings.bikeName}",
                    body = "Estimated ~${Formatters.km(stats.estimatedRangeKm)} left. Plan a refuel or charge soon!"
                )
                prefs.edit().putString(lowFuelKey, sig).apply()
            }
        } else {
            // Re-arm once refueled
            prefs.edit().remove(lowFuelKey).apply()
        }

        // 2. General service interval alert (per vehicle)
        if (stats.isServiceOverdue || stats.isServiceDueSoon) {
            val kind = if (stats.isServiceOverdue) "OVERDUE" else "SOON"
            val sig = "${settings.lastServiceOdometerKm.toInt()}_${settings.lastServiceDateMs ?: 0L}_$kind"
            if (prefs.getString(serviceKey, null) != sig) {
                val msg = when {
                    stats.kmToService <= 0.0 -> "Service overdue by ${Formatters.km(-stats.kmToService)} (at ${Formatters.km(stats.nextServiceOdometerKm)})."
                    stats.daysToService != null && stats.daysToService < 0L -> "Service overdue by ${-stats.daysToService} day(s)."
                    stats.daysToService != null && stats.daysToService <= 14L -> "Service due in ${stats.daysToService} day(s)."
                    else -> "Service due in ${Formatters.km(stats.kmToService)} (at ${Formatters.km(stats.nextServiceOdometerKm)})."
                }
                post(
                    context = context,
                    id = notifId(vId, 2),
                    title = "${settings.bikeName} service reminder",
                    body = msg
                )
                prefs.edit().putString(serviceKey, sig).apply()
            }
        } else {
            prefs.edit().remove(serviceKey).apply()
        }

        // 3. Maintenance item due-soon / overdue check (per vehicle, at most once per day)
        val todayKey = LocalDate.now(ZoneId.systemDefault()).toString()
        val totalDue = stats.dueMaintenanceCount + stats.overdueMaintenanceCount
        if (totalDue > 0 && (forceDaily || prefs.getString(maintKey, null) != todayKey)) {
            val topItem = maintenance.firstOrNull { item ->
                val kmLeft = item.nextDueKm?.let { it - stats.currentOdometerKm }
                val daysLeft = item.nextDueDateMs?.let { Formatters.daysUntil(it) }
                (kmLeft != null && kmLeft <= 250.0) || (daysLeft != null && daysLeft <= 14L)
            }
            val body = if (topItem != null) {
                if (totalDue == 1) "${topItem.title} is due soon or overdue."
                else "${topItem.title} and ${totalDue - 1} more item(s) need attention."
            } else {
                "$totalDue maintenance reminder(s) need attention."
            }
            post(
                context = context,
                id = notifId(vId, 3),
                title = "${settings.bikeName} maintenance alert",
                body = body
            )
            prefs.edit().putString(maintKey, todayKey).apply()
        }

        // 4. Document expiry alert (RC, DL, Insurance, PUC, Warranty — within 30 days or expired, per vehicle, once per day)
        val expiringDocs = documents.filter { doc ->
            val exp = doc.expiryDateMs ?: return@filter false
            Formatters.daysUntil(exp) <= 30L
        }
        if (expiringDocs.isNotEmpty() && (forceDaily || prefs.getString(docKey, null) != todayKey)) {
            val top = expiringDocs.minByOrNull { it.expiryDateMs!! }!!
            val days = Formatters.daysUntil(top.expiryDateMs!!)
            val statusTxt = if (days < 0) "expired ${-days}d ago" else if (days == 0L) "expires today" else "expires in ${days}d"
            val labelPrefix = if (top.isShared) top.title else "${settings.bikeName} ${top.title}"
            val body = if (expiringDocs.size == 1) {
                "$labelPrefix $statusTxt."
            } else {
                "$labelPrefix $statusTxt (+${expiringDocs.size - 1} more)."
            }
            post(
                context = context,
                id = notifId(vId, 4),
                title = "Document expiry reminder",
                body = body
            )
            prefs.edit().putString(docKey, todayKey).apply()
        }
    }

    fun sendTestNotification(context: Context, bikeName: String): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)
        post(
            context = context,
            id = NOTIF_TEST,
            title = "MotoFuel alerts are active",
            body = "You'll get smart reminders for low fuel, service & maintenance on $bikeName."
        )
        return true
    }

    private fun post(context: Context, id: Int, title: String, body: String) {
        if (!hasNotificationPermission(context)) return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_fuel_pump)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(id, notif)
        } catch (_: SecurityException) {
            // Permission revoked mid-flight
        }
    }
}
