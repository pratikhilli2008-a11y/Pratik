package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.LocalDayClock
import com.example.data.repository.ChallengeRepository
import com.example.data.repository.DepositResult
import com.example.data.security.SecurityVault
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
    val depositErrorMessage: String? = null
)

class ChallengeViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val securityVault = SecurityVault(application)
    private val repository = ChallengeRepository(database.challengeDao(), securityVault)

    private val todayEpochDay = MutableStateFlow(LocalDayClock.todayEpochDay())
    private val controls = MutableStateFlow(LocalControlsState())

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
            depositErrorMessage = ctrl.depositErrorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChallengeUiState.Loading
    )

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
                    controls.update {
                        it.copy(
                            pendingSelectionAmount = null,
                            depositErrorMessage = null,
                            searchQuery = "",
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

    fun resetChallenge() {
        viewModelScope.launch {
            repository.resetChallenge()
            controls.value = LocalControlsState()
            todayEpochDay.value = LocalDayClock.todayEpochDay()
        }
    }
}
