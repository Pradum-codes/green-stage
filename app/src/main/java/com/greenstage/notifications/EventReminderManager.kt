package com.greenstage.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.greenstage.app.MainActivity
import com.greenstage.app.R

class EventReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val eventId = intent.getStringExtra(EventReminderManager.EXTRA_EVENT_ID) ?: return
        val eventTitle = intent.getStringExtra(EventReminderManager.EXTRA_EVENT_TITLE) ?: "Upcoming Event"
        val venue = intent.getStringExtra(EventReminderManager.EXTRA_EVENT_VENUE) ?: ""

        EventReminderManager.showNotification(
            context = context,
            eventId = eventId,
            title = "Reminder: $eventTitle",
            message = if (venue.isNotBlank()) "Starting soon at $venue!" else "Starting soon!"
        )
    }
}

object EventReminderManager {
    const val CHANNEL_ID = "event_reminders_channel"
    const val CHANNEL_NAME = "Event Reminders"
    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_EVENT_TITLE = "extra_event_title"
    const val EXTRA_EVENT_VENUE = "extra_event_venue"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications and reminders for upcoming campus events."
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun scheduleReminder(
        context: Context,
        eventId: String,
        eventTitle: String,
        venue: String,
        startAt: Long
    ) {
        createNotificationChannel(context)

        val reminderTime = startAt - (60 * 60 * 1000L) // 1 hour prior to event start
        val now = System.currentTimeMillis()

        if (reminderTime <= now) {
            // Event starts within an hour or now, post notification immediately if in future
            if (startAt > now) {
                showNotification(
                    context = context,
                    eventId = eventId,
                    title = "Upcoming Event: $eventTitle",
                    message = if (venue.isNotBlank()) "Starting soon at $venue!" else "Starting soon!"
                )
            }
            return
        }

        val intent = Intent(context, EventReminderReceiver::class.java).apply {
            putExtra(EXTRA_EVENT_ID, eventId)
            putExtra(EXTRA_EVENT_TITLE, eventTitle)
            putExtra(EXTRA_EVENT_VENUE, venue)
        }

        val requestCode = eventId.hashCode()
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        try {
            alarmManager?.set(
                AlarmManager.RTC_WAKEUP,
                reminderTime,
                pendingIntent
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun cancelReminder(context: Context, eventId: String) {
        val intent = Intent(context, EventReminderReceiver::class.java)
        val requestCode = eventId.hashCode()
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )

        if (pendingIntent != null) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            alarmManager?.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun showNotification(
        context: Context,
        eventId: String,
        title: String,
        message: String
    ) {
        createNotificationChannel(context)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context,
            eventId.hashCode(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.green_stage_icon)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(tapPendingIntent)

        val notificationManager = NotificationManagerCompat.from(context)
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                notificationManager.notify(eventId.hashCode(), builder.build())
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
