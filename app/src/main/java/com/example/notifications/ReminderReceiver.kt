package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.AppDatabase
import com.example.data.local.LocalDayClock
import com.example.data.repository.ChallengeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Fires daily at the user's chosen time. Re-schedules tomorrow's alarm immediately,
 * then checks local Room storage so it never notifies if the user already deposited today
 * or completed all 365 days. Never displays total savings or deposit history.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val prefs = ReminderPreferences(appContext)
        val settings = prefs.load()
        if (!settings.enabled) return

        // Re-schedule tomorrow right away so the daily cadence never breaks
        ReminderScheduler.scheduleDailyReminder(appContext, settings.hour, settings.minute)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.getInstance(appContext).challengeDao()
                val meta = dao.getMeta() ?: return@launch
                val today = LocalDayClock.todayEpochDay()
                val entries = dao.getSavedEntries()
                if (entries.size >= ChallengeRepository.CHALLENGE_TOTAL_DAYS) return@launch
                if (entries.any { it.depositEpochDay == today }) return@launch

                // Calculate escalating next missed-day penalty if today gets skipped
                val savedDays = entries.mapTo(HashSet()) { it.depositEpochDay }
                var consecutiveMissBeforeToday = 0
                var cursor = today - 1L
                while (cursor >= meta.startDateEpochDay && cursor !in savedDays) {
                    consecutiveMissBeforeToday += 1
                    cursor -= 1L
                }
                val nextPenalty = (consecutiveMissBeforeToday + 1) * ChallengeRepository.PENALTY_STEP_RUPEES
                val dayNumber = (entries.size + 1).coerceIn(1, ChallengeRepository.CHALLENGE_TOTAL_DAYS)

                val localizedContext = com.example.data.local.LanguagePreferences.wrapContext(appContext)
                ReminderScheduler.showDailyReminderNotification(
                    context = localizedContext,
                    dayNumber = dayNumber,
                    nextPenaltyAmount = nextPenalty
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
