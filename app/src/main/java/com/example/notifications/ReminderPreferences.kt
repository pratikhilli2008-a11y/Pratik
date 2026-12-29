package com.example.notifications

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class ReminderSettings(
    val enabled: Boolean = false,
    val hour: Int = DEFAULT_HOUR,
    val minute: Int = DEFAULT_MINUTE,
    val penaltyEnabled: Boolean = false,
    val penaltyHour: Int = DEFAULT_PENALTY_HOUR,
    val penaltyMinute: Int = DEFAULT_PENALTY_MINUTE
) {
    fun formatTime(): String = formatClock(hour, minute)

    fun formatPenaltyTime(): String = formatClock(penaltyHour, penaltyMinute)

    private fun formatClock(h: Int, m: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h.coerceIn(0, 23))
            set(Calendar.MINUTE, m.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(cal.time)
    }

    companion object {
        const val DEFAULT_HOUR = 20 // 8:00 PM
        const val DEFAULT_MINUTE = 0
        const val DEFAULT_PENALTY_HOUR = 10 // 10:00 AM
        const val DEFAULT_PENALTY_MINUTE = 0
    }
}

class ReminderPreferences(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ReminderSettings {
        return ReminderSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            hour = prefs.getInt(KEY_HOUR, ReminderSettings.DEFAULT_HOUR).coerceIn(0, 23),
            minute = prefs.getInt(KEY_MINUTE, ReminderSettings.DEFAULT_MINUTE).coerceIn(0, 59),
            penaltyEnabled = prefs.getBoolean(KEY_PENALTY_ENABLED, false),
            penaltyHour = prefs.getInt(KEY_PENALTY_HOUR, ReminderSettings.DEFAULT_PENALTY_HOUR).coerceIn(0, 23),
            penaltyMinute = prefs.getInt(KEY_PENALTY_MINUTE, ReminderSettings.DEFAULT_PENALTY_MINUTE).coerceIn(0, 59)
        )
    }

    fun save(settings: ReminderSettings) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, settings.enabled)
            .putInt(KEY_HOUR, settings.hour.coerceIn(0, 23))
            .putInt(KEY_MINUTE, settings.minute.coerceIn(0, 59))
            .putBoolean(KEY_PENALTY_ENABLED, settings.penaltyEnabled)
            .putInt(KEY_PENALTY_HOUR, settings.penaltyHour.coerceIn(0, 23))
            .putInt(KEY_PENALTY_MINUTE, settings.penaltyMinute.coerceIn(0, 59))
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "save365_reminder_prefs"
        private const val KEY_ENABLED = "reminder_enabled"
        private const val KEY_HOUR = "reminder_hour"
        private const val KEY_MINUTE = "reminder_minute"
        private const val KEY_PENALTY_ENABLED = "penalty_reminder_enabled"
        private const val KEY_PENALTY_HOUR = "penalty_reminder_hour"
        private const val KEY_PENALTY_MINUTE = "penalty_reminder_minute"
    }
}
