package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Restores both the daily save reminder and the separate penalty reminder alarms
 * after device reboot, clock change, or timezone change.
 */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val appContext = context.applicationContext
            val settings = ReminderPreferences(appContext).load()
            if (settings.enabled) {
                ReminderScheduler.scheduleDailyReminder(
                    appContext,
                    settings.hour,
                    settings.minute
                )
            }
            if (settings.penaltyEnabled) {
                ReminderScheduler.schedulePenaltyReminder(
                    appContext,
                    settings.penaltyHour,
                    settings.penaltyMinute
                )
            }
        }
    }
}
