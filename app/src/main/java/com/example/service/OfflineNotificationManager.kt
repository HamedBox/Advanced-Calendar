package com.example.service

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
import com.example.HamedNoteApp
import com.example.MainActivity
import com.example.R
import com.example.core.calendar.SolarHijriCalendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object OfflineNotificationManager {

    const val CHANNEL_REMINDERS = "hamed_note_reminders"
    const val CHANNEL_BACKUP = "hamed_note_backup"

    const val EXTRA_ENTITY_TYPE = "entity_type"
    const val EXTRA_ENTITY_ID = "entity_id"
    const val EXTRA_TITLE = "title"
    const val EXTRA_BODY = "body"
    const val EXTRA_NOTIF_ID = "notif_id"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_REMINDERS,
                    context.getString(R.string.channel_reminders_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = context.getString(R.string.channel_reminders_desc) }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_BACKUP,
                    context.getString(R.string.channel_backup_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = context.getString(R.string.channel_backup_desc) }
            )
        }
    }

    fun scheduleReminder(
        context: Context,
        entityType: String,
        entityId: String,
        triggerAtMillis: Long,
        title: String,
        body: String
    ) {
        if (triggerAtMillis <= System.currentTimeMillis()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(EXTRA_ENTITY_TYPE, entityType)
            putExtra(EXTRA_ENTITY_ID, entityId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_NOTIF_ID, entityId.hashCode())
        }
        val pi = PendingIntent.getBroadcast(
            context,
            entityId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
    }

    fun showReminderNotification(
        context: Context,
        notifId: Int,
        entityType: String,
        entityId: String,
        title: String,
        body: String,
        privateMode: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val displayTitle = if (privateMode) "یادآور حامد نوت" else title
        val displayBody = if (privateMode) "یک مورد زمان‌بندی‌شده نیاز به بررسی شما دارد." else body

        val builder = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(displayTitle)
            .setContentText(displayBody)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openPi)
            .setAutoCancel(true)

        if (entityType == "TASK") {
            val completeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_COMPLETE_TASK
                putExtra(EXTRA_ENTITY_ID, entityId)
                putExtra(EXTRA_NOTIF_ID, notifId)
            }
            val completePi = PendingIntent.getBroadcast(
                context,
                notifId + 1,
                completeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "انجام شد", completePi)

            val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_SNOOZE_TASK
                putExtra(EXTRA_ENTITY_ID, entityId)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_BODY, body)
                putExtra(EXTRA_NOTIF_ID, notifId)
            }
            val snoozePi = PendingIntent.getBroadcast(
                context,
                notifId + 2,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "به تعویق ۱ ساعت", snoozePi)
        }

        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }
}

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? HamedNoteApp ?: return
        val entityType = intent.getStringExtra(OfflineNotificationManager.EXTRA_ENTITY_TYPE) ?: "TASK"
        val entityId = intent.getStringExtra(OfflineNotificationManager.EXTRA_ENTITY_ID) ?: return
        val title = intent.getStringExtra(OfflineNotificationManager.EXTRA_TITLE) ?: "یادآور حامد نوت"
        val body = intent.getStringExtra(OfflineNotificationManager.EXTRA_BODY) ?: ""
        val notifId = intent.getIntExtra(OfflineNotificationManager.EXTRA_NOTIF_ID, entityId.hashCode())

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = app.container.settingsDataStore.preferencesFlow.first()
                if (prefs.notificationsEnabled) {
                    OfflineNotificationManager.showReminderNotification(
                        context = context,
                        notifId = notifId,
                        entityType = entityType,
                        entityId = entityId,
                        title = title,
                        body = body,
                        privateMode = prefs.privateNotifications
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_COMPLETE_TASK = "com.example.ACTION_COMPLETE_TASK"
        const val ACTION_SNOOZE_TASK = "com.example.ACTION_SNOOZE_TASK"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? HamedNoteApp ?: return
        val entityId = intent.getStringExtra(OfflineNotificationManager.EXTRA_ENTITY_ID) ?: return
        val notifId = intent.getIntExtra(OfflineNotificationManager.EXTRA_NOTIF_ID, entityId.hashCode())
        NotificationManagerCompat.from(context).cancel(notifId)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_COMPLETE_TASK -> app.container.productivityRepo.toggleTaskCompleted(entityId, true)
                    ACTION_SNOOZE_TASK -> {
                        val nextAt = System.currentTimeMillis() + 3_600_000L
                        val title = intent.getStringExtra(OfflineNotificationManager.EXTRA_TITLE) ?: "یادآور کار"
                        val body = intent.getStringExtra(OfflineNotificationManager.EXTRA_BODY) ?: ""
                        OfflineNotificationManager.scheduleReminder(context, "TASK", entityId, nextAt, title, body)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? HamedNoteApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = app.container.database
                val now = System.currentTimeMillis()
                db.productivityDao().getAllTasksOnce()
                    .filter { !it.isTrashed && it.reminderAt != null && it.reminderAt > now && it.status != "COMPLETED" }
                    .forEach { task ->
                        OfflineNotificationManager.scheduleReminder(
                            context, "TASK", task.id, task.reminderAt!!, task.title,
                            "زمان انجام کار فرا رسیده است"
                        )
                    }
                db.financeDao().getAllDebtsOnce()
                    .filter { it.status != "SETTLED" && it.dueAt != null && it.dueAt > now }
                    .forEach { debt ->
                        OfflineNotificationManager.scheduleReminder(
                            context, "DEBT", debt.id, debt.dueAt!!, "سررسید ${debt.personName}",
                            "یادآور پرداخت یا دریافت بدهی (${SolarHijriCalendar.formatShortDate(debt.dueAt, com.example.core.calendar.CalendarSystem.AFGHAN_SOLAR_HIJRI)})"
                        )
                    }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
