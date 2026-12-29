package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.local.LanguagePreferences
import com.example.ui.components.ConfettiCelebrationOverlay
import com.example.ui.components.DepositConfirmSheet
import com.example.ui.components.PinFlowMode
import com.example.ui.components.PinLockScreen
import com.example.ui.components.ReminderDialog
import com.example.ui.components.RulesDialog
import com.example.ui.screens.BoardScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.state.AppDestination
import com.example.ui.state.ChallengeUiState
import com.example.ui.state.UiEvent
import com.example.ui.viewmodel.ChallengeViewModel

@Composable
fun Save365App(
    viewModel: ChallengeViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val baseContext = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val activeLanguage = (uiState as? ChallengeUiState.Ready)?.languageCode
        ?: remember { LanguagePreferences.loadLanguage(baseContext) }
    val localizedContext = remember(baseContext, activeLanguage) {
        LanguagePreferences.wrapContext(baseContext, activeLanguage)
    }

    // Re-sync date & missed-day penalties on resume; lock on background if PIN enabled
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.refreshDateAndMissedDays()
                Lifecycle.Event.ON_STOP -> viewModel.lockAppIfPinEnabled()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(activeLanguage) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.DepositLocked -> {
                    val msg = if (event.completedChallenge) {
                        localizedContext.getString(R.string.board_challenge_complete_title)
                    } else {
                        localizedContext.getString(R.string.board_locked_snackbar, event.amount)
                    }
                    snackbarHostState.showSnackbar(msg)
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration,
        LocalResources provides localizedContext.resources
    ) {
        when (val state = uiState) {
            ChallengeUiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            is ChallengeUiState.Ready -> {
                when {
                    // 4-Digit PIN Unlock Gate (blocks everything until unlocked!)
                    state.isAppLocked -> {
                        PinLockScreen(
                            mode = PinFlowMode.UNLOCK,
                            onVerifyPin = viewModel::verifyPinForUnlock,
                            onSetNewPin = {},
                            onDisablePin = { false },
                            onCancel = null
                        )
                    }

                    // PIN Setup / Change / Disable overlay
                    state.pinFlowMode != PinFlowMode.NONE -> {
                        PinLockScreen(
                            mode = state.pinFlowMode,
                            onVerifyPin = { false },
                            onSetNewPin = viewModel::saveNewPin,
                            onDisablePin = viewModel::verifyAndDisablePin,
                            onCancel = viewModel::dismissPinFlow
                        )
                    }

                    !state.snapshot.isStarted -> {
                        WelcomeScreen(onStartChallenge = viewModel::startChallenge)
                    }

                    else -> {
                        BackHandler(enabled = state.activeDestination != AppDestination.BOARD) {
                            viewModel.selectDestination(AppDestination.BOARD)
                        }

                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val useNavRail = maxWidth >= 600.dp

                            Scaffold(
                                containerColor = MaterialTheme.colorScheme.background,
                                contentWindowInsets = WindowInsets.safeDrawing,
                                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                                bottomBar = {
                                    if (!useNavRail) {
                                        Save365BottomBar(
                                            activeDestination = state.activeDestination,
                                            isComplete = state.snapshot.isComplete,
                                            onSelect = viewModel::selectDestination
                                        )
                                    }
                                }
                            ) { innerPadding ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    if (useNavRail) {
                                        Save365NavRail(
                                            activeDestination = state.activeDestination,
                                            isComplete = state.snapshot.isComplete,
                                            onSelect = viewModel::selectDestination
                                        )
                                    }

                                    Crossfade(
                                        targetState = state.activeDestination,
                                        label = "destination_crossfade",
                                        modifier = Modifier.weight(1f)
                                    ) { destination ->
                                        when (destination) {
                                            AppDestination.BOARD -> BoardScreen(
                                                state = state,
                                                onNumberClick = viewModel::onNumberTapped,
                                                onQuickPick = viewModel::quickPickAvailableNumber,
                                                onFilterSelected = viewModel::selectFilter,
                                                onSearchQueryChange = viewModel::updateSearchQuery,
                                                onOpenRules = { viewModel.setRulesDialogVisible(true) },
                                                onOpenReminders = { viewModel.setReminderDialogVisible(true) },
                                                onToggleLanguage = viewModel::toggleLanguage,
                                                onOpenDiscipline = { viewModel.selectDestination(AppDestination.DISCIPLINE) },
                                                onOpenVault = { viewModel.selectDestination(AppDestination.VAULT) }
                                            )
                                            AppDestination.DISCIPLINE -> ProgressScreen(
                                                state = state,
                                                onSettlePenalties = viewModel::markPenaltiesSettled
                                            )
                                            AppDestination.VAULT -> VaultScreen(
                                                state = state,
                                                onOpenReminders = { viewModel.setReminderDialogVisible(true) },
                                                onSelectLanguage = viewModel::setLanguage,
                                                onOpenPinFlow = viewModel::openPinFlow,
                                                onRequestReset = { viewModel.setResetDialogVisible(true) },
                                                onConfirmReset = viewModel::resetChallenge,
                                                onDismissReset = { viewModel.setResetDialogVisible(false) }
                                            )
                                        }
                                    }
                                }
                            }

                            // Manual Deposit Confirmation Sheet
                            state.pendingSelectionAmount?.let { amount ->
                                DepositConfirmSheet(
                                    amount = amount,
                                    pendingPenaltyAmount = state.snapshot.pendingPenaltyAmount,
                                    errorMessage = state.depositErrorMessage,
                                    onConfirm = viewModel::confirmDeposit,
                                    onDismiss = viewModel::dismissDepositSheet
                                )
                            }

                            // Challenge Rules Dialog
                            if (state.showRulesDialog) {
                                RulesDialog(onDismiss = { viewModel.setRulesDialogVisible(false) })
                            }

                            // Daily & Penalty Reminder Notification Dialog
                            if (state.showReminderDialog) {
                                ReminderDialog(
                                    initialSettings = state.reminderSettings,
                                    onSave = viewModel::saveReminderSettings,
                                    onSendTestNotification = viewModel::sendTestReminderNotification,
                                    onSendTestPenaltyNotification = viewModel::sendTestPenaltyNotification,
                                    onDismiss = { viewModel.setReminderDialogVisible(false) }
                                )
                            }

                            // Milestone Confetti Celebration Overlay
                            ConfettiCelebrationOverlay(
                                milestoneDay = state.activeCelebrationMilestone,
                                onDismiss = viewModel::dismissMilestoneCelebration
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Save365BottomBar(
    activeDestination: AppDestination,
    isComplete: Boolean,
    onSelect: (AppDestination) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 2.dp
    ) {
        val itemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        )

        NavigationBarItem(
            selected = activeDestination == AppDestination.BOARD,
            onClick = { onSelect(AppDestination.BOARD) },
            icon = {
                Icon(
                    imageVector = if (activeDestination == AppDestination.BOARD) {
                        Icons.Rounded.GridView
                    } else {
                        Icons.Outlined.GridView
                    },
                    contentDescription = null
                )
            },
            label = { Text(text = stringResource(R.string.nav_board)) },
            colors = itemColors,
            modifier = Modifier.testTag("nav_board")
        )
        NavigationBarItem(
            selected = activeDestination == AppDestination.DISCIPLINE,
            onClick = { onSelect(AppDestination.DISCIPLINE) },
            icon = {
                Icon(
                    imageVector = if (activeDestination == AppDestination.DISCIPLINE) {
                        Icons.Rounded.Insights
                    } else {
                        Icons.Outlined.Insights
                    },
                    contentDescription = null
                )
            },
            label = { Text(text = stringResource(R.string.nav_discipline)) },
            colors = itemColors,
            modifier = Modifier.testTag("nav_discipline")
        )
        NavigationBarItem(
            selected = activeDestination == AppDestination.VAULT,
            onClick = { onSelect(AppDestination.VAULT) },
            icon = {
                Icon(
                    imageVector = when {
                        isComplete -> Icons.Rounded.LockOpen
                        activeDestination == AppDestination.VAULT -> Icons.Rounded.Lock
                        else -> Icons.Outlined.Lock
                    },
                    contentDescription = null
                )
            },
            label = { Text(text = stringResource(R.string.nav_vault)) },
            colors = itemColors,
            modifier = Modifier.testTag("nav_vault")
        )
    }
}

@Composable
private fun Save365NavRail(
    activeDestination: AppDestination,
    isComplete: Boolean,
    onSelect: (AppDestination) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.windowInsetsPadding(WindowInsets(top = 0))
    ) {
        val railColors = NavigationRailItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        NavigationRailItem(
            selected = activeDestination == AppDestination.BOARD,
            onClick = { onSelect(AppDestination.BOARD) },
            icon = {
                Icon(
                    imageVector = if (activeDestination == AppDestination.BOARD) {
                        Icons.Rounded.GridView
                    } else {
                        Icons.Outlined.GridView
                    },
                    contentDescription = null
                )
            },
            label = { Text(text = stringResource(R.string.nav_board)) },
            colors = railColors,
            modifier = Modifier.testTag("rail_board")
        )
        NavigationRailItem(
            selected = activeDestination == AppDestination.DISCIPLINE,
            onClick = { onSelect(AppDestination.DISCIPLINE) },
            icon = {
                Icon(
                    imageVector = if (activeDestination == AppDestination.DISCIPLINE) {
                        Icons.Rounded.Insights
                    } else {
                        Icons.Outlined.Insights
                    },
                    contentDescription = null
                )
            },
            label = { Text(text = stringResource(R.string.nav_discipline)) },
            colors = railColors,
            modifier = Modifier.testTag("rail_discipline")
        )
        NavigationRailItem(
            selected = activeDestination == AppDestination.VAULT,
            onClick = { onSelect(AppDestination.VAULT) },
            icon = {
                Icon(
                    imageVector = when {
                        isComplete -> Icons.Rounded.LockOpen
                        activeDestination == AppDestination.VAULT -> Icons.Rounded.Lock
                        else -> Icons.Outlined.Lock
                    },
                    contentDescription = null
                )
            },
            label = { Text(text = stringResource(R.string.nav_vault)) },
            colors = railColors,
            modifier = Modifier.testTag("rail_vault")
        )
        Spacer(Modifier.weight(1f))
    }
}
