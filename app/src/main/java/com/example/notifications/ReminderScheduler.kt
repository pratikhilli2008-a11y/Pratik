package com.example.notifications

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
import com.example.MainActivity
import com.example.R
import java.util.Calendar

object ReminderScheduler {
    const val CHANNEL_ID = "daily_save_reminder"
    const val PENALTY_CHANNEL_ID = "penalty_balance_reminder"

    private const val DAILY_ALARM_REQUEST_CODE = 3650
    private const val CONTENT_REQUEST_CODE = 3651
    private const val DAILY_NOTIFICATION_ID = 3652
    private const val TEST_NOTIFICATION_ID = 3653
    private const val PENALTY_ALARM_REQUEST_CODE = 3654
    private const val PENALTY_NOTIFICATION_ID = 3655
    private const val PENALTY_TEST_NOTIFICATION_ID = 3656

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return

            val dailyChannel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.reminder_channel_desc)
                enableVibration(true)
            }

            val penaltyChannel = NotificationChannel(
                PENALTY_CHANNEL_ID,
                context.getString(R.string.penalty_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.penalty_channel_desc)
                enableVibration(true)
            }

            manager.createNotificationChannels(listOf(dailyChannel, penaltyChannel))
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val next = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (next.timeInMillis <= nowMillis + 1_000L) {
            next.add(Calendar.DAY_OF_YEAR, 1)
        }
        return next.timeInMillis
    }

    fun scheduleDailyReminder(context: Context, hour: Int, minute: Int) {
        val appContext = context.applicationContext
        ensureChannels(appContext)
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val triggerAt = computeNextTriggerMillis(hour, minute)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            buildDailyAlarmPendingIntent(appContext)
        )
    }

    fun cancelReminder(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(buildDailyAlarmPendingIntent(appContext))
    }

    fun schedulePenaltyReminder(context: Context, hour: Int, minute: Int) {
        val appContext = context.applicationContext
        ensureChannels(appContext)
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val triggerAt = computeNextTriggerMillis(hour, minute)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            buildPenaltyAlarmPendingIntent(appContext)
        )
    }

    fun cancelPenaltyReminder(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(buildPenaltyAlarmPendingIntent(appContext))
    }

    fun cancelAllReminders(context: Context) {
        cancelReminder(context)
        cancelPenaltyReminder(context)
    }

    fun showDailyReminderNotification(
        context: Context,
        dayNumber: Int,
        nextPenaltyAmount: Int
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val title = context.getString(R.string.reminder_notif_title, dayNumber)
        val body = context.getString(R.string.reminder_notif_body, nextPenaltyAmount)
        postNotification(
            context = context,
            channelId = CHANNEL_ID,
            notificationId = DAILY_NOTIFICATION_ID,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun showPenaltyReminderNotification(
        context: Context,
        unsettledCount: Int,
        pendingPenaltyAmount: Int,
        nextPenaltyAmount: Int
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val dayWord = if (unsettledCount == 1) "day" else "days"
        val title = context.getString(R.string.penalty_notif_title, pendingPenaltyAmount)
        val body = context.getString(
            R.string.penalty_notif_body,
            unsettledCount,
            dayWord,
            pendingPenaltyAmount,
            nextPenaltyAmount
        )
        postNotification(
            context = context,
            channelId = PENALTY_CHANNEL_ID,
            notificationId = PENALTY_NOTIFICATION_ID,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_HIGH
        )
    }

    fun showTestNotification(context: Context, formattedTime: String): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)
        val title = context.getString(R.string.reminder_notif_test_title)
        val body = context.getString(R.string.reminder_notif_test_body, formattedTime)
        postNotification(
            context = context,
            channelId = CHANNEL_ID,
            notificationId = TEST_NOTIFICATION_ID,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_DEFAULT
        )
        return true
    }

    fun showTestPenaltyNotification(
        context: Context,
        pendingPenaltyAmount: Int,
        nextPenaltyAmount: Int
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)
        val title = context.getString(R.string.penalty_notif_test_title, pendingPenaltyAmount)
        val body = context.getString(
            R.string.penalty_notif_test_body,
            pendingPenaltyAmount,
            nextPenaltyAmount
        )
        postNotification(
            context = context,
            channelId = PENALTY_CHANNEL_ID,
            notificationId = PENALTY_TEST_NOTIFICATION_ID,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_HIGH
        )
        return true
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        priority: Int
    ) {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            CONTENT_REQUEST_CODE,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_vault)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    private fun buildDailyAlarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            DAILY_ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildPenaltyAlarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, PenaltyReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            PENALTY_ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
