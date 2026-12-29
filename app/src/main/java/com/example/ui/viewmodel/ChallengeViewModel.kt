package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.LanguagePreferences
import com.example.data.local.LocalDayClock
import com.example.data.repository.ChallengeRepository
import com.example.data.repository.DepositResult
import com.example.data.security.SecurityVault
import com.example.notifications.ReminderPreferences
import com.example.notifications.ReminderScheduler
import com.example.notifications.ReminderSettings
import com.example.security.AppLockManager
import com.example.ui.components.PinFlowMode
import com.example.ui.components.milestoneSpecForDay
import com.example.ui.state.AppDestination
import com.example.ui.state.ChallengeUiState
import com.example.ui.state.NumberRangeFilter
import com.example.ui.state.UiEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

private data class LocalControlsState(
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
)

class ChallengeViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val securityVault = SecurityVault(application)
    private val repository = ChallengeRepository(database.challengeDao(), securityVault)
    private val reminderPreferences = ReminderPreferences(application)
    private val appLockManager = AppLockManager(application)

    private val todayEpochDay = MutableStateFlow(LocalDayClock.todayEpochDay())
    private val controls = MutableStateFlow(
        run {
            val pinOn = appLockManager.isPinEnabled()
            LocalControlsState(
                reminderSettings = reminderPreferences.load(),
                languageCode = LanguagePreferences.loadLanguage(application),
                isPinEnabled = pinOn,
                isAppLocked = pinOn
            )
        }
    )

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<ChallengeUiState> = combine(
        repository.observeSnapshot { todayEpochDay.value },
        controls
    ) { snapshot, ctrl ->
        ChallengeUiState.Ready(
            snapshot = snapshot,
            activeDestination = ctrl.activeDestination,
            selectedFilter = ctrl.selectedFilter,
            searchQuery = ctrl.searchQuery,
            pendingSelectionAmount = ctrl.pendingSelectionAmount,
            showRulesDialog = ctrl.showRulesDialog,
            showResetDialog = ctrl.showResetDialog,
            showReminderDialog = ctrl.showReminderDialog,
            reminderSettings = ctrl.reminderSettings,
            languageCode = ctrl.languageCode,
            isPinEnabled = ctrl.isPinEnabled,
            isAppLocked = ctrl.isAppLocked,
            pinFlowMode = ctrl.pinFlowMode,
            activeCelebrationMilestone = ctrl.activeCelebrationMilestone,
            depositErrorMessage = ctrl.depositErrorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChallengeUiState.Loading
    )

    private fun localizedApp() =
        LanguagePreferences.wrapContext(getApplication(), controls.value.languageCode)

    init {
        refreshDateAndMissedDays()
    }

    fun refreshDateAndMissedDays() {
        val currentToday = LocalDayClock.todayEpochDay()
        todayEpochDay.value = currentToday
        viewModelScope.launch {
            repository.syncMissedDays(currentToday)
        }
    }

    fun startChallenge() {
        val currentToday = LocalDayClock.todayEpochDay()
        todayEpochDay.value = currentToday
        viewModelScope.launch {
            repository.startChallenge(currentToday)
            repository.syncMissedDays(currentToday)
        }
    }

    fun selectDestination(destination: AppDestination) {
        controls.update { it.copy(activeDestination = destination) }
    }

    fun selectFilter(filter: NumberRangeFilter) {
        controls.update { it.copy(selectedFilter = filter) }
    }

    fun updateSearchQuery(query: String) {
        val sanitized = query.filter { it.isDigit() }.take(3)
        controls.update { it.copy(searchQuery = sanitized) }
    }

    fun onNumberTapped(amount: Int) {
        val ready = uiState.value as? ChallengeUiState.Ready ?: return
        if (ready.snapshot.isComplete) {
            controls.update { it.copy(activeDestination = AppDestination.VAULT) }
            return
        }
        if (ready.snapshot.hasDepositedToday) {
            _events.tryEmit(
                UiEvent.ShowMessage(getApplication<Application>().getString(R.string.board_already_saved_snackbar))
            )
            return
        }
        if (amount !in ready.snapshot.availableNumbers) {
            _events.tryEmit(
                UiEvent.ShowMessage(getApplication<Application>().getString(R.string.sheet_deposit_error_duplicate))
            )
            return
        }
        controls.update { it.copy(pendingSelectionAmount = amount, depositErrorMessage = null) }
    }

    fun quickPickAvailableNumber() {
        val ready = uiState.value as? ChallengeUiState.Ready ?: return
        if (ready.snapshot.isComplete) {
            controls.update { it.copy(activeDestination = AppDestination.VAULT) }
            return
        }
        if (ready.snapshot.hasDepositedToday) {
            _events.tryEmit(
                UiEvent.ShowMessage(getApplication<Application>().getString(R.string.board_already_saved_snackbar))
            )
            return
        }
        val pool = ready.filteredAvailableNumbers.ifEmpty { ready.snapshot.availableNumbers }
        if (pool.isNotEmpty()) {
            val pick = pool[Random.nextInt(pool.size)]
            controls.update { it.copy(pendingSelectionAmount = pick, depositErrorMessage = null) }
        }
    }

    fun dismissDepositSheet() {
        controls.update { it.copy(pendingSelectionAmount = null, depositErrorMessage = null) }
    }

    fun confirmDeposit(amount: Int) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val currentToday = LocalDayClock.todayEpochDay()
            todayEpochDay.value = currentToday
            when (val result = repository.recordDeposit(amount, currentToday)) {
                is DepositResult.Success -> {
                    if (result.completedChallenge) {
                        ReminderScheduler.cancelAllReminders(app)
                        reminderPreferences.save(
                            controls.value.reminderSettings.copy(enabled = false, penaltyEnabled = false)
                        )
                    }
                    val unlockedMilestone = milestoneSpecForDay(result.dayNumber)?.targetDays
                    controls.update {
                        it.copy(
                            pendingSelectionAmount = null,
                            depositErrorMessage = null,
                            searchQuery = "",
                            reminderSettings = if (result.completedChallenge) {
                                it.reminderSettings.copy(enabled = false, penaltyEnabled = false)
                            } else {
                                it.reminderSettings
                            },
                            activeCelebrationMilestone = unlockedMilestone,
                            activeDestination = if (result.completedChallenge) AppDestination.VAULT else it.activeDestination
                        )
                    }
                    _events.tryEmit(UiEvent.DepositLocked(result.amount, result.completedChallenge))
                }
                DepositResult.AlreadyDepositedToday -> {
                    controls.update {
                        it.copy(depositErrorMessage = app.getString(R.string.sheet_deposit_error_daily))
                    }
                }
                DepositResult.DuplicateNumber -> {
                    controls.update {
                        it.copy(depositErrorMessage = app.getString(R.string.sheet_deposit_error_duplicate))
                    }
                }
                DepositResult.ChallengeAlreadyComplete -> {
                    controls.update {
                        it.copy(pendingSelectionAmount = null, activeDestination = AppDestination.VAULT)
                    }
                }
                DepositResult.InvalidAmount -> {
                    controls.update { it.copy(depositErrorMessage = "Select a valid amount from ₹1 to ₹365.") }
                }
                is DepositResult.Error -> {
                    controls.update { it.copy(depositErrorMessage = result.message) }
                }
            }
        }
    }

    fun markPenaltiesSettled() {
        viewModelScope.launch {
            repository.settlePendingPenalties()
            _events.tryEmit(
                UiEvent.ShowMessage(getApplication<Application>().getString(R.string.penalty_settled_snackbar))
            )
        }
    }

    fun setRulesDialogVisible(visible: Boolean) {
        controls.update { it.copy(showRulesDialog = visible) }
    }

    fun setResetDialogVisible(visible: Boolean) {
        controls.update { it.copy(showResetDialog = visible) }
    }

    fun setReminderDialogVisible(visible: Boolean) {
        controls.update { it.copy(showReminderDialog = visible) }
    }

    fun saveReminderSettings(settings: ReminderSettings) {
        val app = getApplication<Application>()
        reminderPreferences.save(settings)

        if (settings.enabled) {
            ReminderScheduler.scheduleDailyReminder(app, settings.hour, settings.minute)
        } else {
            ReminderScheduler.cancelReminder(app)
        }

        if (settings.penaltyEnabled) {
            ReminderScheduler.schedulePenaltyReminder(app, settings.penaltyHour, settings.penaltyMinute)
        } else {
            ReminderScheduler.cancelPenaltyReminder(app)
        }

        val message = when {
            settings.enabled && settings.penaltyEnabled -> {
                app.getString(
                    R.string.penalty_reminder_saved_snackbar,
                    settings.formatTime(),
                    settings.formatPenaltyTime()
                )
            }
            settings.enabled -> app.getString(R.string.reminder_saved_snackbar, settings.formatTime())
            settings.penaltyEnabled -> app.getString(R.string.penalty_reminder_status_only, settings.formatPenaltyTime())
            else -> app.getString(R.string.reminder_disabled_snackbar)
        }
        _events.tryEmit(UiEvent.ShowMessage(message))

        controls.update {
            it.copy(
                reminderSettings = settings,
                showReminderDialog = false
            )
        }
    }

    fun sendTestReminderNotification(settings: ReminderSettings) {
        val ctx = localizedApp()
        val sent = ReminderScheduler.showTestNotification(ctx, settings.formatTime())
        val message = if (sent) {
            ctx.getString(R.string.reminder_test_sent_snackbar)
        } else {
            ctx.getString(R.string.reminder_permission_denied)
        }
        _events.tryEmit(UiEvent.ShowMessage(message))
    }

    fun sendTestPenaltyNotification() {
        val ctx = localizedApp()
        val snapshot = (uiState.value as? ChallengeUiState.Ready)?.snapshot
        val pending = snapshot?.pendingPenaltyAmount ?: 0
        val next = snapshot?.nextMissedPenaltyAmount ?: ChallengeRepository.PENALTY_STEP_RUPEES
        val sent = ReminderScheduler.showTestPenaltyNotification(ctx, pending, next)
        val message = if (sent) {
            ctx.getString(R.string.reminder_test_sent_snackbar)
        } else {
            ctx.getString(R.string.reminder_permission_denied)
        }
        _events.tryEmit(UiEvent.ShowMessage(message))
    }

    fun toggleLanguage() {
        val next = if (controls.value.languageCode == LanguagePreferences.LANG_HINDI) {
            LanguagePreferences.LANG_ENGLISH
        } else {
            LanguagePreferences.LANG_HINDI
        }
        setLanguage(next)
    }

    fun setLanguage(languageCode: String) {
        val normalized = if (languageCode == LanguagePreferences.LANG_HINDI) {
            LanguagePreferences.LANG_HINDI
        } else {
            LanguagePreferences.LANG_ENGLISH
        }
        LanguagePreferences.saveLanguage(getApplication(), normalized)
        controls.update { it.copy(languageCode = normalized) }
    }

    fun openPinFlow(mode: PinFlowMode) {
        controls.update { it.copy(pinFlowMode = mode) }
    }

    fun dismissPinFlow() {
        controls.update { it.copy(pinFlowMode = PinFlowMode.NONE) }
    }

    fun lockAppIfPinEnabled() {
        if (controls.value.isPinEnabled && controls.value.pinFlowMode == PinFlowMode.NONE) {
            controls.update { it.copy(isAppLocked = true) }
        }
    }

    fun verifyPinForUnlock(pin: String): Boolean {
        val valid = appLockManager.verifyPin(pin)
        if (valid) {
            controls.update { it.copy(isAppLocked = false) }
        }
        return valid
    }

    fun saveNewPin(pin: String) {
        val wasChange = controls.value.pinFlowMode == PinFlowMode.CHANGE
        appLockManager.setPin(pin)
        controls.update {
            it.copy(
                isPinEnabled = true,
                isAppLocked = false,
                pinFlowMode = PinFlowMode.NONE
            )
        }
        val ctx = localizedApp()
        _events.tryEmit(
            UiEvent.ShowMessage(
                ctx.getString(if (wasChange) R.string.pin_changed_snackbar else R.string.pin_enabled_snackbar)
            )
        )
    }

    fun verifyAndDisablePin(pin: String): Boolean {
        val valid = appLockManager.verifyPin(pin)
        if (valid) {
            appLockManager.disablePin()
            controls.update {
                it.copy(
                    isPinEnabled = false,
                    isAppLocked = false,
                    pinFlowMode = PinFlowMode.NONE
                )
            }
            _events.tryEmit(
                UiEvent.ShowMessage(localizedApp().getString(R.string.pin_disabled_snackbar))
            )
        }
        return valid
    }

    fun dismissMilestoneCelebration() {
        controls.update { it.copy(activeCelebrationMilestone = null) }
    }

    fun resetChallenge() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val keepLang = controls.value.languageCode
            ReminderScheduler.cancelAllReminders(app)
            reminderPreferences.clear()
            appLockManager.clearForReset()
            repository.resetChallenge()
            controls.value = LocalControlsState(languageCode = keepLang)
            todayEpochDay.value = LocalDayClock.todayEpochDay()
        }
    }
}
