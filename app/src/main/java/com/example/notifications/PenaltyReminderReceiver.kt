package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.AppDatabase
import com.example.data.local.LocalDayClock
import com.example.data.repository.ChallengeRepository
import com.example.data.security.SecurityVault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Separate daily notification receiver reminding the user of their exact pending
 * missed-day penalty balance and next escalating miss amount. Never reveals savings totals.
 */
class PenaltyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val settings = ReminderPreferences(appContext).load()
        if (!settings.penaltyEnabled) return

        // Re-schedule tomorrow's penalty alert immediately
        ReminderScheduler.schedulePenaltyReminder(
            appContext,
            settings.penaltyHour,
            settings.penaltyMinute
        )

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val database = AppDatabase.getInstance(appContext)
                val dao = database.challengeDao()
                val meta = dao.getMeta() ?: return@launch
                val today = LocalDayClock.todayEpochDay()
                val repository = ChallengeRepository(dao, SecurityVault(appContext))
                repository.syncMissedDays(today)

                val entries = dao.getSavedEntries()
                if (entries.size >= ChallengeRepository.CHALLENGE_TOTAL_DAYS) return@launch

                val missedDays = dao.getMissedDays()
                val unsettled = missedDays.filter { !it.isSettled }
                val pendingAmount = unsettled.sumOf { it.penaltyAmount }
                if (pendingAmount <= 0) return@launch

                val savedDays = entries.mapTo(HashSet()) { it.depositEpochDay }
                var consecutiveMissBeforeToday = 0
                var cursor = today - 1L
                while (cursor >= meta.startDateEpochDay && cursor !in savedDays) {
                    consecutiveMissBeforeToday += 1
                    cursor -= 1L
                }
                val nextPenalty = (consecutiveMissBeforeToday + 1) * ChallengeRepository.PENALTY_STEP_RUPEES

                val localizedContext = com.example.data.local.LanguagePreferences.wrapContext(appContext)
                ReminderScheduler.showPenaltyReminderNotification(
                    context = localizedContext,
                    unsettledCount = unsettled.size,
                    pendingPenaltyAmount = pendingAmount,
                    nextPenaltyAmount = nextPenalty
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
