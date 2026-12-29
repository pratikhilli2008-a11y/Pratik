package com.example.ui.state

import com.example.data.local.LanguagePreferences
import com.example.data.repository.ChallengeSnapshot
import com.example.notifications.ReminderSettings
import com.example.ui.components.PinFlowMode

enum class AppDestination {
    BOARD,
    DISCIPLINE,
    VAULT
}

enum class NumberRangeFilter(val min: Int, val max: Int) {
    ALL(1, 365),
    TIER_1(1, 100),
    TIER_2(101, 200),
    TIER_3(201, 300),
    TIER_4(301, 365)
}

sealed interface ChallengeUiState {
    data object Loading : ChallengeUiState
    data class Ready(
        val snapshot: ChallengeSnapshot,
        val activeDestination: AppDestination = AppDestination.BOARD,
        val selectedFilter: NumberRangeFilter = NumberRangeFilter.ALL,
        val searchQuery: String = "",
        val pendingSelectionAmount: Int? = null,
        val showRulesDialog: Boolean = false,
        val showResetDialog: Boolean = false,
        val showReminderDialog: Boolean = false,
        val reminderSettings: ReminderSettings = ReminderSettings(),
        val languageCode: String = LanguagePreferences.LANG_ENGLISH,
        val isPinEnabled: Boolean = false,
        val isAppLocked: Boolean = false,
        val pinFlowMode: PinFlowMode = PinFlowMode.NONE,
        val activeCelebrationMilestone: Int? = null,
        val depositErrorMessage: String? = null
    ) : ChallengeUiState {
        val filteredAvailableNumbers: List<Int>
            get() {
                val query = searchQuery.trim()
                return snapshot.availableNumbers.filter { amount ->
                    val inRange = amount in selectedFilter.min..selectedFilter.max
                    val matchesQuery = query.isEmpty() || amount.toString().contains(query)
                    inRange && matchesQuery
                }
            }
    }
}

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data class DepositLocked(val amount: Int, val completedChallenge: Boolean) : UiEvent
}
