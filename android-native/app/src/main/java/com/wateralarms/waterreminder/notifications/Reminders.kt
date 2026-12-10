package com.wateralarms.waterreminder.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.wateralarms.waterreminder.HydroApplication
import com.wateralarms.waterreminder.MainActivity
import com.wateralarms.waterreminder.R
import com.wateralarms.waterreminder.data.NotificationSettings
import java.util.Calendar

/**
 * Hydration reminders, scheduled with AlarmManager.
 *
 * Only the *next* reminder is ever armed; when it fires, [ReminderReceiver]
 * posts the notification and arms the one after it. That keeps a single source
 * of truth (the saved settings) and lets each reminder pick a fresh message.
 */
object Reminders {
    const val CHANNEL_ID = "hydration"
    const val EXTRA_OPEN_HOME = "open_home"
    private const val NOTIFICATION_ID = 1001
    private const val REQUEST_CODE = 42

    private val MESSAGES = listOf(
        "💧 Time to drink water!",
        "💧 Your body needs hydration.",
        "💧 One glass now, thank yourself later.",
        "💧 Stay on track with your daily goal!",
        "💧 You're one sip closer to your goal.",
        "💧 Hydration check! How much today?",
    )

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Hydration reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Reminders to drink water"
            },
        )
    }

    /** Whether the user currently allows this app to post notifications. */
    fun notificationsAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Android 12+ may withhold exact alarms ("Alarms & reminders"); without it a
     * reminder can drift by up to an hour.
     */
    fun canScheduleExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    /** Reminder hours for the given settings, e.g. 8, 10, … 20 for 8–22 every 2h. */
    fun reminderHours(settings: NotificationSettings): List<Int> {
        val step = maxOf(1, settings.intervalHours) // a 0 step would loop forever
        return (settings.startHour until settings.endHour step step).toList()
    }

    /** The next reminder hour after the current hour, wrapping to tomorrow's first. */
    fun nextReminderHour(settings: NotificationSettings): Int {
        val now = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val hours = reminderHours(settings)
        return hours.firstOrNull { it > now } ?: settings.startHour
    }

    /** Cancel and re-arm according to [settings]. */
    fun schedule(context: Context, settings: NotificationSettings) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent(context)
        am.cancel(pi)
        if (!settings.enabled) return
        val hours = reminderHours(settings)
        if (hours.isEmpty()) return

        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayHour = hours.firstOrNull { h ->
            next.set(Calendar.HOUR_OF_DAY, h)
            next.after(now)
        }
        if (todayHour != null) {
            next.set(Calendar.HOUR_OF_DAY, todayHour)
        } else {
            next.add(Calendar.DAY_OF_YEAR, 1)
            next.set(Calendar.HOUR_OF_DAY, hours.first())
        }

        val at = next.timeInMillis
        if (canScheduleExact(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun showReminder(context: Context) {
        if (!notificationsAllowed(context)) return
        ensureChannel(context)
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_HOME, true)
        }
        val contentIntent = PendingIntent.getActivity(
            context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF1E88FF.toInt())
            .setContentTitle("Hydro")
            .setContentText(MESSAGES.random())
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // permission revoked between the check and the post
        }
    }

    private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/** Fires at each reminder hour: show the notification, then arm the next one. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val settings = HydroApplication.store(context).state.value.settings.notifications
        if (settings.enabled) Reminders.showReminder(context)
        Reminders.schedule(context, settings)
    }
}

/** Alarms are dropped on reboot and go stale on clock/timezone changes — re-arm. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val settings = HydroApplication.store(context).state.value.settings.notifications
        Reminders.schedule(context, settings)
    }
}
